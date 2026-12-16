package com.dtc.net.cluster.discovery;

import com.dtc.core.cluster.registry.ServiceDiscovery;
import com.dtc.core.cluster.registry.ServiceInstance;
import com.dtc.core.cluster.registry.ServiceListener;
import com.dtc.core.cluster.registry.ServiceRegistry;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 内存级服务注册与发现中心（零外部中间件开箱即用，支持单测与本地联调）
 */
@Singleton
public class InMemoryServiceRegistry implements ServiceRegistry, ServiceDiscovery {

    private static final Logger log = LoggerFactory.getLogger(InMemoryServiceRegistry.class);
    public static final String TYPE = "memory";
    public static final String MODULE_ID_METADATA_KEY = "moduleId";
    public static final String MODULE_QUERY_PREFIX = "module:";

    private final Map<String, Map<String, ServiceInstance>> registry = new ConcurrentHashMap<>();
    private final Map<String, CopyOnWriteArrayList<ServiceListener>> listeners = new ConcurrentHashMap<>();

    @Override
    public CompletableFuture<Void> register(ServiceInstance instance) {
        Objects.requireNonNull(instance, "instance must not be null");
        String serviceName = requireServiceName(instance);
        String instanceId = resolveInstanceId(instance);
        if (instance.getServiceId() == null || instance.getServiceId().isEmpty()) {
            instance.setServiceId(instanceId);
        }
        if (instance.getStatus() == null) {
            instance.setStatus(ServiceInstance.InstanceStatus.UP);
        }
        instance.setLastHeartbeat(System.currentTimeMillis());

        registry.computeIfAbsent(serviceName, k -> new ConcurrentHashMap<>())
                .put(instanceId, instance);
        log.debug("Registered service instance in memory: service={}, id={} ({}:{})",
                serviceName, instanceId, instance.getHost(), instance.getPort());
        notifyListeners(serviceName);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> deregister(ServiceInstance instance) {
        Objects.requireNonNull(instance, "instance must not be null");
        String serviceName = instance.getServiceName();
        if (serviceName == null || serviceName.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        Map<String, ServiceInstance> serviceMap = registry.get(serviceName);
        if (serviceMap != null) {
            String instanceId = resolveInstanceId(instance);
            ServiceInstance removed = serviceMap.remove(instanceId);
            if (removed == null) {
                serviceMap.values().removeIf(existing ->
                        Objects.equals(existing.getHost(), instance.getHost())
                                && existing.getPort() == instance.getPort());
            }
            if (serviceMap.isEmpty()) {
                registry.remove(serviceName, Collections.emptyMap());
            }
            log.debug("Deregistered service instance in memory: service={}, id={}", serviceName, instanceId);
            notifyListeners(serviceName);
        }
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public CompletableFuture<List<ServiceInstance>> getInstances(String serviceName) {
        if (serviceName == null || serviceName.isBlank()) {
            return CompletableFuture.completedFuture(List.of());
        }
        if (serviceName.startsWith(MODULE_QUERY_PREFIX)) {
            String moduleId = serviceName.substring(MODULE_QUERY_PREFIX.length()).trim();
            return CompletableFuture.completedFuture(findInstancesByModuleId(moduleId));
        }
        List<ServiceInstance> direct = getActiveInstancesSnapshot(serviceName);
        if (!direct.isEmpty()) {
            return CompletableFuture.completedFuture(direct);
        }
        // 若传入的本身是模块号且无同名服务，则回退按 metadata("moduleId") 匹配
        if (!registry.containsKey(serviceName)) {
            List<ServiceInstance> byModule = findInstancesByModuleId(serviceName.trim());
            if (!byModule.isEmpty()) {
                return CompletableFuture.completedFuture(byModule);
            }
        }
        return CompletableFuture.completedFuture(List.of());
    }

    /**
     * 按业务模块号（{@code metadata.get("moduleId")}）查询所有活跃服务实例
     */
    public CompletableFuture<List<ServiceInstance>> getInstancesByModuleId(int moduleId) {
        return CompletableFuture.completedFuture(findInstancesByModuleId(String.valueOf(moduleId)));
    }

    /**
     * 同步按业务模块号查询活跃实例（支持单模块号或逗号分隔的多模块号配置）
     */
    public List<ServiceInstance> findInstancesByModuleId(String moduleId) {
        if (moduleId == null || moduleId.isBlank()) {
            return List.of();
        }
        String target = moduleId.trim();
        List<ServiceInstance> matched = new ArrayList<>();
        for (Map<String, ServiceInstance> serviceMap : registry.values()) {
            for (ServiceInstance instance : serviceMap.values()) {
                if (isActive(instance) && matchesModuleId(instance, target)) {
                    matched.add(instance);
                }
            }
        }
        return List.copyOf(matched);
    }

    /**
     * 按节点 ID（{@code serviceId}）精确查找活跃实例（供有状态房间粘性路由定位）
     */
    public ServiceInstance findInstanceByNodeId(String nodeId) {
        if (nodeId == null || nodeId.isBlank()) {
            return null;
        }
        for (Map<String, ServiceInstance> serviceMap : registry.values()) {
            ServiceInstance direct = serviceMap.get(nodeId);
            if (direct != null && isActive(direct)) {
                return direct;
            }
            for (ServiceInstance instance : serviceMap.values()) {
                if (isActive(instance) && nodeId.equals(instance.getServiceId())) {
                    return instance;
                }
            }
        }
        return null;
    }

    @Override
    public CompletableFuture<List<String>> getServices() {
        List<String> activeServices = new ArrayList<>();
        for (Map.Entry<String, Map<String, ServiceInstance>> entry : registry.entrySet()) {
            boolean hasActive = entry.getValue().values().stream().anyMatch(InMemoryServiceRegistry::isActive);
            if (hasActive) {
                activeServices.add(entry.getKey());
            }
        }
        return CompletableFuture.completedFuture(List.copyOf(activeServices));
    }

    @Override
    public void subscribe(String serviceName, ServiceListener listener) {
        if (serviceName == null || serviceName.isBlank() || listener == null) {
            return;
        }
        listeners.computeIfAbsent(serviceName, k -> new CopyOnWriteArrayList<>())
                .addIfAbsent(listener);
    }

    @Override
    public void unsubscribe(String serviceName, ServiceListener listener) {
        if (serviceName == null || listener == null) {
            return;
        }
        CopyOnWriteArrayList<ServiceListener> serviceListeners = listeners.get(serviceName);
        if (serviceListeners != null) {
            serviceListeners.remove(listener);
        }
    }

    public void clear() {
        registry.clear();
        listeners.clear();
    }

    private List<ServiceInstance> getActiveInstancesSnapshot(String serviceName) {
        Map<String, ServiceInstance> serviceMap = registry.get(serviceName);
        if (serviceMap == null || serviceMap.isEmpty()) {
            return List.of();
        }
        List<ServiceInstance> active = new ArrayList<>(serviceMap.size());
        for (ServiceInstance instance : serviceMap.values()) {
            if (isActive(instance)) {
                active.add(instance);
            }
        }
        return List.copyOf(active);
    }

    private void notifyListeners(String serviceName) {
        CopyOnWriteArrayList<ServiceListener> serviceListeners = listeners.get(serviceName);
        if (serviceListeners == null || serviceListeners.isEmpty()) {
            return;
        }
        List<ServiceInstance> snapshot = getActiveInstancesSnapshot(serviceName);
        for (ServiceListener listener : serviceListeners) {
            try {
                listener.onUpdate(serviceName, snapshot);
            } catch (Exception e) {
                log.error("Error notifying ServiceListener for service {}", serviceName, e);
            }
        }
    }

    static boolean isActive(ServiceInstance instance) {
        return instance != null
                && (instance.getStatus() == null || instance.getStatus() == ServiceInstance.InstanceStatus.UP);
    }

    static boolean matchesModuleId(ServiceInstance instance, String targetModuleId) {
        Map<String, String> meta = instance.getMetadata();
        if (meta == null || meta.isEmpty()) {
            return false;
        }
        String raw = meta.get(MODULE_ID_METADATA_KEY);
        if (raw == null || raw.isBlank()) {
            raw = meta.get("modules");
        }
        if (raw == null || raw.isBlank()) {
            return false;
        }
        if (raw.trim().equals(targetModuleId)) {
            return true;
        }
        for (String token : raw.split(",")) {
            if (token.trim().equals(targetModuleId)) {
                return true;
            }
        }
        return false;
    }

    private static String requireServiceName(ServiceInstance instance) {
        String name = instance.getServiceName();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("ServiceInstance.serviceName must not be blank");
        }
        return name;
    }

    private static String resolveInstanceId(ServiceInstance instance) {
        if (instance.getServiceId() != null && !instance.getServiceId().isBlank()) {
            return instance.getServiceId();
        }
        return instance.getServiceName() + "#" + instance.getHost() + ":" + instance.getPort();
    }
}
