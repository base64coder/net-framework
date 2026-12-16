package com.dtc.net.cluster.loadbalance;

import com.dtc.core.cluster.registry.ServiceInstance;
import com.dtc.net.cluster.rpc.proto.RpcRequest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * 虚拟节点一致性哈希负载均衡策略（Ketama MD5 虚拟节点环）
 * 适用于按 {@code uid} / {@code roomId} 等亲和路由键将有状态请求稳定路由至同一节点。
 */
public class ConsistentHashLoadBalancer implements LoadBalancer {

    public static final int DEFAULT_VIRTUAL_NODES = 160;

    private final int virtualNodes;
    private volatile RingSnapshot cachedRing;

    public ConsistentHashLoadBalancer() {
        this(DEFAULT_VIRTUAL_NODES);
    }

    public ConsistentHashLoadBalancer(int virtualNodes) {
        if (virtualNodes <= 0) {
            throw new IllegalArgumentException("virtualNodes must be positive");
        }
        this.virtualNodes = virtualNodes;
    }

    @Override
    public ServiceInstance select(List<ServiceInstance> instances, RpcRequest request) {
        String routingKey = extractRoutingKey(request);
        return select(instances, routingKey);
    }

    @Override
    public ServiceInstance select(List<ServiceInstance> instances, String routingKey) {
        if (instances == null || instances.isEmpty()) {
            return null;
        }
        if (instances.size() == 1) {
            return instances.get(0);
        }

        String effectiveKey = (routingKey == null) ? "" : routingKey;
        NavigableMap<Long, ServiceInstance> ring = getOrBuildRing(instances);
        byte[] digest = md5(effectiveKey);
        long hash = ketamaHash(digest, 0);

        Map.Entry<Long, ServiceInstance> entry = ring.ceilingEntry(hash);
        if (entry == null) {
            entry = ring.firstEntry();
        }
        return entry != null ? entry.getValue() : instances.get(0);
    }

    private NavigableMap<Long, ServiceInstance> getOrBuildRing(List<ServiceInstance> instances) {
        int identityHash = computeInstancesSignature(instances);
        RingSnapshot snapshot = this.cachedRing;
        if (snapshot != null && snapshot.signature == identityHash) {
            return snapshot.ring;
        }

        TreeMap<Long, ServiceInstance> newRing = new TreeMap<>();
        int digestsPerNode = Math.max(1, virtualNodes / 4);
        for (ServiceInstance instance : instances) {
            String nodeKey = instanceKey(instance);
            for (int i = 0; i < digestsPerNode; i++) {
                byte[] digest = md5(nodeKey + "#" + i);
                for (int h = 0; h < 4; h++) {
                    long hash = ketamaHash(digest, h);
                    newRing.put(hash, instance);
                }
            }
        }
        this.cachedRing = new RingSnapshot(identityHash, newRing);
        return newRing;
    }

    private static String extractRoutingKey(RpcRequest request) {
        if (request == null) {
            return "";
        }
        Map<String, String> attachments = request.getAttachmentsMap();
        if (attachments != null && !attachments.isEmpty()) {
            String key = attachments.get("routingKey");
            if (key != null && !key.isEmpty()) {
                return key;
            }
            key = attachments.get("roomId");
            if (key != null && !key.isEmpty()) {
                return key;
            }
            key = attachments.get("uid");
            if (key != null && !key.isEmpty()) {
                return key;
            }
            key = attachments.get("userId");
            if (key != null && !key.isEmpty()) {
                return key;
            }
        }
        return request.getRequestId() != null ? request.getRequestId() : "";
    }

    private static int computeInstancesSignature(List<ServiceInstance> instances) {
        int result = 1;
        for (ServiceInstance instance : instances) {
            result = 31 * result + instanceKey(instance).hashCode();
        }
        return result;
    }

    private static String instanceKey(ServiceInstance instance) {
        if (instance.getServiceId() != null && !instance.getServiceId().isEmpty()) {
            return instance.getServiceId() + "@" + instance.getHost() + ":" + instance.getPort();
        }
        return instance.getHost() + ":" + instance.getPort();
    }

    private static byte[] md5(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            return md.digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 algorithm not available", e);
        }
    }

    private static long ketamaHash(byte[] digest, int number) {
        return (((long) (digest[3 + number * 4] & 0xFF) << 24)
                | ((long) (digest[2 + number * 4] & 0xFF) << 16)
                | ((long) (digest[1 + number * 4] & 0xFF) << 8)
                | (digest[number * 4] & 0xFF))
                & 0xFFFFFFFFL;
    }

    private record RingSnapshot(int signature, NavigableMap<Long, ServiceInstance> ring) {
    }
}
