package com.dtc.core.network.mqtt.subscription;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttQoS;

/**
 * MQTT 订阅信息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class MqttSubscription {
    
    private final @NotNull String clientId;
    private final @NotNull String topicFilter;
    private final @NotNull MqttQoS requestedQos;
    private final long subscriptionTime;
    
    public MqttSubscription(@NotNull String clientId,
                           @NotNull String topicFilter,
                           @NotNull MqttQoS requestedQos) {
        this.clientId = clientId;
        this.topicFilter = topicFilter;
        this.requestedQos = requestedQos;
        this.subscriptionTime = System.currentTimeMillis();
    }
    
    @NotNull
    public String getClientId() {
        return clientId;
    }
    
    @NotNull
    public String getTopicFilter() {
        return topicFilter;
    }
    
    @NotNull
    public MqttQoS getRequestedQos() {
        return requestedQos;
    }
    
    public long getSubscriptionTime() {
        return subscriptionTime;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MqttSubscription that = (MqttSubscription) o;
        return clientId.equals(that.clientId) && topicFilter.equals(that.topicFilter);
    }
    
    @Override
    public int hashCode() {
        return clientId.hashCode() * 31 + topicFilter.hashCode();
    }
    
    @Override
    public String toString() {
        return "MqttSubscription{" +
                "clientId='" + clientId + '\'' +
                ", topicFilter='" + topicFilter + '\'' +
                ", qos=" + requestedQos +
                '}';
    }
}
