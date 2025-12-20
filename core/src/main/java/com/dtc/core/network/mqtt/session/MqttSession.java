package com.dtc.core.network.mqtt.session;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.subscription.MqttSubscription;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MQTT 会话
 * 
 * 管理客户端的会话状态，包括订阅、未确认的消息等
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class MqttSession {
    
    private final @NotNull String clientId;
    private final boolean cleanSession;
    private final long keepAlive;
    private final long createTime;
    private long lastActivityTime;
    
    // 订阅列表
    private final Map<String, MqttSubscription> subscriptions = new ConcurrentHashMap<>();
    
    // 未确认的 QoS 1 消息（Packet ID -> Message）
    private final Map<Integer, Mqtt3Publish> unacknowledgedQos1Messages = new ConcurrentHashMap<>();
    
    // 未确认的 QoS 2 消息（Packet ID -> Message）
    private final Map<Integer, Mqtt3Publish> unacknowledgedQos2Messages = new ConcurrentHashMap<>();
    
    // 已收到 PUBREC 但未收到 PUBREL 的消息（Packet ID）
    private final Map<Integer, Integer> pubRecReceived = new ConcurrentHashMap<>();
    
    public MqttSession(@NotNull String clientId, boolean cleanSession, long keepAlive) {
        this.clientId = clientId;
        this.cleanSession = cleanSession;
        this.keepAlive = keepAlive;
        this.createTime = System.currentTimeMillis();
        this.lastActivityTime = createTime;
    }
    
    @NotNull
    public String getClientId() {
        return clientId;
    }
    
    public boolean isCleanSession() {
        return cleanSession;
    }
    
    public long getKeepAlive() {
        return keepAlive;
    }
    
    public long getCreateTime() {
        return createTime;
    }
    
    public long getLastActivityTime() {
        return lastActivityTime;
    }
    
    public void updateActivityTime() {
        this.lastActivityTime = System.currentTimeMillis();
    }
    
    /**
     * 添加订阅
     */
    public void addSubscription(@NotNull MqttSubscription subscription) {
        subscriptions.put(subscription.getTopicFilter(), subscription);
        updateActivityTime();
    }
    
    /**
     * 移除订阅
     */
    public void removeSubscription(@NotNull String topicFilter) {
        subscriptions.remove(topicFilter);
        updateActivityTime();
    }
    
    /**
     * 获取所有订阅
     */
    @NotNull
    public List<MqttSubscription> getSubscriptions() {
        return List.copyOf(subscriptions.values());
    }
    
    /**
     * 添加未确认的 QoS 1 消息
     */
    public void addUnacknowledgedQos1Message(int packetId, @NotNull Mqtt3Publish message) {
        unacknowledgedQos1Messages.put(packetId, message);
    }
    
    /**
     * 移除未确认的 QoS 1 消息
     */
    @Nullable
    public Mqtt3Publish removeUnacknowledgedQos1Message(int packetId) {
        return unacknowledgedQos1Messages.remove(packetId);
    }
    
    /**
     * 添加未确认的 QoS 2 消息
     */
    public void addUnacknowledgedQos2Message(int packetId, @NotNull Mqtt3Publish message) {
        unacknowledgedQos2Messages.put(packetId, message);
    }
    
    /**
     * 移除未确认的 QoS 2 消息
     */
    @Nullable
    public Mqtt3Publish removeUnacknowledgedQos2Message(int packetId) {
        return unacknowledgedQos2Messages.remove(packetId);
    }
    
    /**
     * 记录收到 PUBREC
     */
    public void recordPubRec(int packetId) {
        pubRecReceived.put(packetId, packetId);
    }
    
    /**
     * 检查是否已收到 PUBREC
     */
    public boolean hasPubRec(int packetId) {
        return pubRecReceived.containsKey(packetId);
    }
    
    /**
     * 移除 PUBREC 记录
     */
    public void removePubRec(int packetId) {
        pubRecReceived.remove(packetId);
    }
    
    /**
     * 检查会话是否过期
     */
    public boolean isExpired(long sessionExpiryInterval) {
        if (sessionExpiryInterval == 0) {
            return false; // 永不过期
        }
        return (System.currentTimeMillis() - lastActivityTime) > sessionExpiryInterval * 1000;
    }
    
    /**
     * 检查是否有未确认的消息
     */
    public boolean hasUnacknowledgedMessages() {
        return !unacknowledgedQos1Messages.isEmpty() || 
               !unacknowledgedQos2Messages.isEmpty();
    }
}
