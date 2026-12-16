package com.dtc.net.cluster.discovery;

import com.alibaba.nacos.api.PropertyKeyConst;
import com.alibaba.nacos.api.exception.NacosException;
import com.alibaba.nacos.api.naming.NamingFactory;
import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.listener.EventListener;
import com.alibaba.nacos.api.naming.listener.NamingEvent;
import com.alibaba.nacos.api.naming.pojo.Instance;
import com.alibaba.nacos.api.naming.pojo.ListView;
import com.dtc.core.cluster.registry.RegistryConfig;
import com.dtc.core.cluster.registry.ServiceDiscovery;
import com.dtc.core.cluster.registry.ServiceInstance;
import com.dtc.core.cluster.registry.ServiceListener;
import com.dtc.core.cluster.registry.ServiceRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 基于 Nacos NamingService 的服务注册与发现实现（含本地实例缓存与实时订阅回调）
 */
public class NacosServiceRegistry implements ServiceRegistry, ServiceDiscovery, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(NacosServiceRegistry.class);
    public static final String TYPE = "nacos";
    public static final String DEFAULT_GROUP = "DEFAULT_GROUP";

    private final NamingService namingService;
    private final String groupName;
    private final Map<String, List<ServiceInstance>> localCache = new ConcurrentHashMap<>();
    private final Map<String, CopyOnWriteArrayList<ServiceListener>> serviceListeners = new ConcurrentHashMap<>();
    private final Map<String, EventListener> nacosEventListeners = new ConcurrentHashMap<>();

    public NacosServiceRegistry(RegistryConfig config) {
        Objects.requireNonNull(config, "RegistryConfig must not be null");
        this.groupName = (config.getGroup() == null || config.getGroup().isBlank())
                ? DEFAULT_GROUP
                : config.getGroup().trim();
        Properties properties = buildNacosProperties(config);
        try {
            this.namingService = NamingFactory.createNamingService(properties);
        } catch (NacosException e) {
            throw new IllegalStateException("Failed to initialize Nacos NamingService for address=" + config.getAddress(), e);
        }
    }

    public NacosServiceRegistry(NamingService namingService, String groupName) {
        this.namingService = Objects.requireNonNull(namingService, "namingService must not be null");
        this.groupName = (groupName == null || groupName.isBlank()) ? DEFAULT_GROUP : groupName.trim();
    }

    @Override
    public CompletableFuture<Void> register(ServiceInstance instance) {
        Objects.requireNonNull(instance, "instance must not be null");
        return CompletableFuture.runAsync(() -> {
            try {
                Instance nacosInstance = toNacosInstance(instance);
                namingService.registerInstance(instance.getServiceName(), groupName, nacosInstance);
                localCache.remove(instance.getServiceName());
                log.info("Registered instance to Nacos: service={}, group={}, {}:{}",
                        instance.getServiceName(), groupName, instance.getHost(), instance.getPort());
            } catch (NacosException e) {
                throw new IllegalStateException("Failed to register service instance to Nacos: " + instance.getServiceName(), e);
            }
        });
    }

    @Override
    public CompletableFuture<Void> deregister(ServiceInstance instance) {
        Objects.requireNonNull(instance, "instance must not be null");
        return CompletableFuture.runAsync(() -> {
            try {
                namingService.deregisterInstance(
                        instance.getServiceName(),
                        groupName,
                        instance.getHost(),
                        instance.getPort()
                );
                localCache.remove(instance.getServiceName());
                log.info("Deregistered instance from Nacos: service={}, group={}, {}:{}",
                        instance.getServiceName(), groupName, instance.getHost(), instance.getPort());
            } catch (NacosException e) {
                throw new IllegalStateException("Failed to deregister service instance from Nacos: " + instance.getServiceName(), e);
            }
        });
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
        if (serviceName.startsWith(InMemoryServiceRegistry.MODULE_QUERY_PREFIX)) {
            String moduleId = serviceName.substring(InMemoryServiceRegistry.MODULE_QUERY_PREFIX.length()).trim();
            return getInstancesByModuleId(moduleId);
        }
        List<ServiceInstance> cached = localCache.get(serviceName);
        if (cached != null && nacosEventListeners.containsKey(serviceName)) {
            return CompletableFuture.completedFuture(cached);
        }
        return CompletableFuture.supplyAsync(() -> fetchAndCacheInstances(serviceName));
    }

    public CompletableFuture<List<ServiceInstance>> getInstancesByModuleId(int moduleId) {
        return getInstancesByModuleId(String.valueOf(moduleId));
    }

    public CompletableFuture<List<ServiceInstance>> getInstancesByModuleId(String moduleId) {
        return getServices().thenCompose(services -> {
            List<CompletableFuture<List<ServiceInstance>>> futures = new ArrayList<>(services.size());
            for (String svc : services) {
                futures.add(getInstances(svc));
            }
            return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .thenApply(v -> {
                        List<ServiceInstance> matched = new ArrayList<>();
                        for (CompletableFuture<List<ServiceInstance>> f : futures) {
                            for (ServiceInstance inst : f.join()) {
                                if (InMemoryServiceRegistry.isActive(inst)
                                        && InMemoryServiceRegistry.matchesModuleId(inst, moduleId)) {
                                    matched.add(inst);
                                }
                            }
                        }
                        return List.copyOf(matched);
                    });
        });
    }

    @Override
    public CompletableFuture<List<String>> getServices() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                ListView<String> view = namingService.getServicesOfServer(1, Integer.MAX_VALUE, groupName);
                if (view == null || view.getData() == null) {
                    return List.of();
                }
                return List.copyOf(view.getData());
            } catch (NacosException e) {
                log.error("Failed to query services from Nacos (group={})", groupName, e);
                return List.of();
            }
        });
    }

    @Override
    public void subscribe(String serviceName, ServiceListener listener) {
        if (serviceName == null || serviceName.isBlank() || listener == null) {
            return;
        }
        serviceListeners.computeIfAbsent(serviceName, k -> new CopyOnWriteArrayList<>())
                .addIfAbsent(listener);

        nacosEventListeners.computeIfAbsent(serviceName, svc -> {
            EventListener nacosListener = event -> {
                if (event instanceof NamingEvent namingEvent) {
                    List<ServiceInstance> converted = toServiceInstances(svc, namingEvent.getInstances());
                    localCache.put(svc, converted);
                    notifyServiceListeners(svc, converted);
                }
            };
            try {
                namingService.subscribe(svc, groupName, nacosListener);
            } catch (NacosException e) {
                throw new IllegalStateException("Failed to subscribe Nacos service: " + svc, e);
            }
            return nacosListener;
        });
    }

    @Override
    public void unsubscribe(String serviceName, ServiceListener listener) {
        if (serviceName == null || listener == null) {
            return;
        }
        CopyOnWriteArrayList<ServiceListener> listeners = serviceListeners.get(serviceName);
        if (listeners != null) {
            listeners.remove(listener);
            if (listeners.isEmpty()) {
                EventListener nacosListener = nacosEventListeners.remove(serviceName);
                if (nacosListener != null) {
                    try {
                        namingService.unsubscribe(serviceName, groupName, nacosListener);
                    } catch (NacosException e) {
                        log.warn("Failed to unsubscribe Nacos service: {}", serviceName, e);
                    }
                }
            }
        }
    }

    @Override
    public void close() {
        try {
            namingService.shutDown();
        } catch (NacosException e) {
            log.warn("Error shutting down Nacos NamingService", e);
        }
    }

    private List<ServiceInstance> fetchAndCacheInstances(String serviceName) {
        try {
            List<Instance> instances = namingService.selectInstances(serviceName, groupName, true);
            List<ServiceInstance> converted = toServiceInstances(serviceName, instances);
            localCache.put(serviceName, converted);
            return converted;
        } catch (NacosException e) {
            log.error("Failed to select instances from Nacos for service={}", serviceName, e);
            return localCache.getOrDefault(serviceName, List.of());
        }
    }

    private void notifyServiceListeners(String serviceName, List<ServiceInstance> instances) {
        CopyOnWriteArrayList<ServiceListener> listeners = serviceListeners.get(serviceName);
        if (listeners == null || listeners.isEmpty()) {
            return;
        }
        for (ServiceListener listener : listeners) {
            try {
                listener.onUpdate(serviceName, instances);
            } catch (Exception e) {
                log.error("Error notifying ServiceListener for Nacos service={}", serviceName, e);
            }
        }
    }

    static Properties buildNacosProperties(RegistryConfig config) {
        Properties props = new Properties();
        String serverAddr = (config.getAddress() == null || config.getAddress().isBlank())
                ? "127.0.0.1:8848"
                : config.getAddress().trim();
        props.setProperty(PropertyKeyConst.SERVER_ADDR, serverAddr);
        if (config.getNamespace() != null && !config.getNamespace().isBlank()) {
            props.setProperty(PropertyKeyConst.NAMESPACE, config.getNamespace().trim());
        }
        if (config.getProperties() != null) {
            config.getProperties().forEach((k, v) -> {
                if (k != null && v != null) {
                    props.setProperty(k, v);
                }
            });
        }
        return props;
    }

    private static Instance toNacosInstance(ServiceInstance instance) {
        Instance nacos = new Instance();
        if (instance.getServiceId() != null && !instance.getServiceId().isBlank()) {
            nacos.setInstanceId(instance.getServiceId());
        }
        nacos.setServiceName(instance.getServiceName());
        nacos.setIp(instance.getHost());
        nacos.setPort(instance.getPort());
        boolean up = instance.getStatus() == null || instance.getStatus() == ServiceInstance.InstanceStatus.UP;
        nacos.setHealthy(up);
        nacos.setEnabled(up);

        Map<String, String> meta = instance.getMetadata() != null
                ? new HashMap<>(instance.getMetadata())
                : new HashMap<>();
        if (instance.getServiceId() != null && !instance.getServiceId().isBlank()) {
            meta.putIfAbsent("serviceId", instance.getServiceId());
        }
        nacos.setMetadata(meta);

        String weightStr = meta.get("weight");
        if (weightStr != null && !weightStr.isBlank()) {
            try {
                nacos.setWeight(Double.parseDouble(weightStr.trim()));
            } catch (NumberFormatException ignored) {
                nacos.setWeight(1.0D);
            }
        }
        return nacos;
    }

    private static List<ServiceInstance> toServiceInstances(String serviceName, List<Instance> nacosInstances) {
        if (nacosInstances == null || nacosInstances.isEmpty()) {
            return List.of();
        }
        List<ServiceInstance> result = new ArrayList<>(nacosInstances.size());
        for (Instance inst : nacosInstances) {
            if (!inst.isEnabled() || !inst.isHealthy()) {
                continue;
            }
            Map<String, String> meta = inst.getMetadata() != null
                    ? new HashMap<>(inst.getMetadata())
                    : new HashMap<>();
            if (inst.getWeight() > 0 && !meta.containsKey("weight")) {
                meta.put("weight", String.valueOf((int) Math.round(inst.getWeight())));
            }
            String serviceId = inst.getInstanceId();
            if (serviceId == null || serviceId.isBlank()) {
                serviceId = meta.getOrDefault("serviceId", serviceName + "#" + inst.getIp() + ":" + inst.getPort());
            }
            ServiceInstance converted = new ServiceInstance(serviceId, serviceName, inst.getIp(), inst.getPort());
            converted.setMetadata(Map.copyOf(meta));
            converted.setStatus(ServiceInstance.InstanceStatus.UP);
            converted.setLastHeartbeat(System.currentTimeMillis());
            result.add(converted);
        }
        return List.copyOf(result);
    }
}
