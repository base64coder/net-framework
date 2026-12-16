package com.dtc.net.cluster.loadbalance;

import com.dtc.core.cluster.registry.ServiceInstance;
import com.dtc.net.cluster.rpc.proto.RpcRequest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 平滑加权轮询负载均衡策略（Smooth Weighted Round-Robin）
 * 读取 {@code ServiceInstance.getMetadata().get("weight")}，默认权重为 1。
 */
public class WeightedRoundRobinLoadBalancer implements LoadBalancer {

    public static final String WEIGHT_METADATA_KEY = "weight";
    public static final int DEFAULT_WEIGHT = 1;

    private final Map<String, Integer> currentWeights = new HashMap<>();
    private final Object lock = new Object();

    @Override
    public ServiceInstance select(List<ServiceInstance> instances, RpcRequest request) {
        if (instances == null || instances.isEmpty()) {
            return null;
        }
        if (instances.size() == 1) {
            return instances.get(0);
        }

        synchronized (lock) {
            int totalWeight = 0;
            ServiceInstance selected = null;
            String selectedKey = null;
            int maxCurrentWeight = Integer.MIN_VALUE;

            for (ServiceInstance instance : instances) {
                int weight = resolveWeight(instance);
                totalWeight += weight;

                String key = instanceKey(instance);
                int current = currentWeights.getOrDefault(key, 0) + weight;
                currentWeights.put(key, current);

                if (selected == null || current > maxCurrentWeight) {
                    maxCurrentWeight = current;
                    selected = instance;
                    selectedKey = key;
                }
            }

            if (selectedKey != null) {
                currentWeights.put(selectedKey, maxCurrentWeight - totalWeight);
            }

            if (currentWeights.size() > instances.size() * 4) {
                Set<String> activeKeys = new HashSet<>(instances.size());
                for (ServiceInstance instance : instances) {
                    activeKeys.add(instanceKey(instance));
                }
                currentWeights.keySet().retainAll(activeKeys);
            }

            return selected;
        }
    }

    public static int resolveWeight(ServiceInstance instance) {
        if (instance == null || instance.getMetadata() == null) {
            return DEFAULT_WEIGHT;
        }
        String raw = instance.getMetadata().get(WEIGHT_METADATA_KEY);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_WEIGHT;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            return Math.max(parsed, DEFAULT_WEIGHT);
        } catch (NumberFormatException ignored) {
            return DEFAULT_WEIGHT;
        }
    }

    private static String instanceKey(ServiceInstance instance) {
        if (instance.getServiceId() != null && !instance.getServiceId().isEmpty()) {
            return instance.getServiceId();
        }
        return instance.getHost() + ":" + instance.getPort();
    }
}
