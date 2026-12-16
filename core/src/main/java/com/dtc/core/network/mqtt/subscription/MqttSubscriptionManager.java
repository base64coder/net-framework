package com.dtc.core.network.mqtt.subscription;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.auth.MqttAuthorizer;
import com.dtc.core.network.mqtt.message.MqttQoS;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MQTT 订阅管理器
 * 
 * 管理客户端的主题订阅，支持主题匹配和消息路由
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Singleton
public class MqttSubscriptionManager {
    
    private static final Logger log = LoggerFactory.getLogger(MqttSubscriptionManager.class);

    private final MqttAuthorizer authorizer;

    // 客户端ID -> 订阅列表
    private final Map<String, Set<MqttSubscription>> clientSubscriptions = new ConcurrentHashMap<>();

    @Inject
    public MqttSubscriptionManager(@NotNull MqttAuthorizer authorizer) {
        this.authorizer = authorizer;
    }
    
    // 主题过滤器 -> 订阅列表（用于快速查找）
    private final Map<String, Set<MqttSubscription>> topicSubscriptions = new ConcurrentHashMap<>();
    
    /**
     * 添加订阅
     * 
     * @param clientId 客户端ID
     * @param topicFilter 主题过滤器
     * @param qos 请求的 QoS 等级
     * @return 实际授予的 QoS 等级（可能低于请求的等级）
     */
    @NotNull
    public MqttQoS subscribe(@NotNull String clientId, @NotNull String topicFilter, @NotNull MqttQoS qos) {
        if (!TopicMatcher.isClientSubscriptionAllowed(topicFilter)) {
            log.warn("Rejected subscription to reserved or invalid filter: {}", topicFilter);
            return MqttQoS.FAILURE;
        }
        if (!authorizer.authorizeSubscribe(clientId, topicFilter)) {
            log.warn("ACL denied subscribe client={} filter={}", clientId, topicFilter);
            return MqttQoS.FAILURE;
        }

        // 验证主题过滤器
        if (!TopicMatcher.isValidTopicFilter(topicFilter)) {
            log.warn("Invalid topic filter: {}", topicFilter);
            return MqttQoS.FAILURE;
        }
        
        MqttSubscription subscription = new MqttSubscription(clientId, topicFilter, qos);
        
        // 添加到客户端订阅列表
        clientSubscriptions.computeIfAbsent(clientId, k -> ConcurrentHashMap.newKeySet()).add(subscription);
        
        // 添加到主题订阅列表
        topicSubscriptions.computeIfAbsent(topicFilter, k -> ConcurrentHashMap.newKeySet()).add(subscription);
        
        log.debug("Client {} subscribed to topic {} with QoS {}", clientId, topicFilter, qos);
        
        return qos; // 简化实现，直接返回请求的 QoS
    }
    
    /**
     * 取消订阅
     * 
     * @param clientId 客户端ID
     * @param topicFilter 主题过滤器
     * @return 如果成功取消订阅返回 true，否则返回 false
     */
    public boolean unsubscribe(@NotNull String clientId, @NotNull String topicFilter) {
        Set<MqttSubscription> clientSubs = clientSubscriptions.get(clientId);
        if (clientSubs == null) {
            return false;
        }
        
        // 从客户端订阅列表中移除
        boolean removed = clientSubs.removeIf(sub -> sub.getTopicFilter().equals(topicFilter));
        
        // 从主题订阅列表中移除
        Set<MqttSubscription> topicSubs = topicSubscriptions.get(topicFilter);
        if (topicSubs != null) {
            topicSubs.removeIf(sub -> sub.getClientId().equals(clientId) && sub.getTopicFilter().equals(topicFilter));
            
            // 如果主题没有订阅者了，移除主题
            if (topicSubs.isEmpty()) {
                topicSubscriptions.remove(topicFilter);
            }
        }
        
        // 如果客户端没有订阅了，移除客户端
        if (clientSubs.isEmpty()) {
            clientSubscriptions.remove(clientId);
        }
        
        if (removed) {
            log.debug("Client {} unsubscribed from topic {}", clientId, topicFilter);
        }
        
        return removed;
    }
    
    /**
     * 恢复持久会话订阅（Clean Session=false 重连）。
     */
    public void restoreClientSubscriptions(@NotNull String clientId, @NotNull List<MqttSubscription> subscriptions) {
        for (MqttSubscription subscription : subscriptions) {
            subscribe(clientId, subscription.getTopicFilter(), subscription.getRequestedQos());
        }
        log.debug("Restored {} subscriptions for client {}", subscriptions.size(), clientId);
    }

    /**
     * 取消客户端的所有订阅
     * 
     * @param clientId 客户端ID
     */
    public void unsubscribeAll(@NotNull String clientId) {
        Set<MqttSubscription> clientSubs = clientSubscriptions.remove(clientId);
        if (clientSubs == null) {
            return;
        }
        
        // 从所有主题订阅列表中移除
        for (MqttSubscription subscription : clientSubs) {
            String topicFilter = subscription.getTopicFilter();
            Set<MqttSubscription> topicSubs = topicSubscriptions.get(topicFilter);
            if (topicSubs != null) {
                topicSubs.remove(subscription);
                if (topicSubs.isEmpty()) {
                    topicSubscriptions.remove(topicFilter);
                }
            }
        }
        
        log.debug("Client {} unsubscribed from all topics", clientId);
    }
    
    /**
     * 查找匹配主题的所有订阅
     * 
     * @param topicName 主题名称
     * @return 匹配的订阅列表
     */
    @NotNull
    public List<MqttSubscription> findSubscriptions(@NotNull String topicName) {
        List<MqttSubscription> matches = new ArrayList<>();
        
        // 遍历所有主题过滤器，查找匹配的订阅
        for (Map.Entry<String, Set<MqttSubscription>> entry : topicSubscriptions.entrySet()) {
            String topicFilter = entry.getKey();
            if (TopicMatcher.matches(topicFilter, topicName)) {
                matches.addAll(entry.getValue());
            }
        }
        
        return matches;
    }
    
    /**
     * 获取客户端的订阅列表
     * 
     * @param clientId 客户端ID
     * @return 订阅列表
     */
    @NotNull
    public List<MqttSubscription> getClientSubscriptions(@NotNull String clientId) {
        Set<MqttSubscription> subscriptions = clientSubscriptions.get(clientId);
        return subscriptions != null ? new ArrayList<>(subscriptions) : new ArrayList<>();
    }
    
    /**
     * 获取订阅数量
     */
    public int getSubscriptionCount() {
        return clientSubscriptions.values().stream()
            .mapToInt(Set::size)
            .sum();
    }
    
    /**
     * 获取客户端数量
     */
    public int getClientCount() {
        return clientSubscriptions.size();
    }
    
    /**
     * 清除所有订阅
     */
    public void clear() {
        clientSubscriptions.clear();
        topicSubscriptions.clear();
        log.info("All subscriptions cleared");
    }
}
