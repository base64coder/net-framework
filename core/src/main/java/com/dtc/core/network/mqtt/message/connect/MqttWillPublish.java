package com.dtc.core.network.mqtt.message.connect;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.MqttQoS;

/**
 * MQTT Will 消息（遗嘱消息）
 * 
 * 当客户端意外断开连接时，服务器会发布此消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class MqttWillPublish {
    
    private final @NotNull String topic;
    private final @NotNull byte[] payload;
    private final @NotNull MqttQoS qos;
    private final boolean retain;
    @Nullable
    private final String contentType;
    @Nullable
    private final byte[] correlationData;
    @Nullable
    private final String responseTopic;
    private final long messageExpiryInterval;
    
    public MqttWillPublish(@NotNull String topic, 
                           @NotNull byte[] payload, 
                           @NotNull MqttQoS qos, 
                           boolean retain) {
        this(topic, payload, qos, retain, null, null, null, 0);
    }
    
    public MqttWillPublish(@NotNull String topic,
                           @NotNull byte[] payload,
                           @NotNull MqttQoS qos,
                           boolean retain,
                           @Nullable String contentType,
                           @Nullable byte[] correlationData,
                           @Nullable String responseTopic,
                           long messageExpiryInterval) {
        this.topic = topic;
        this.payload = payload;
        this.qos = qos;
        this.retain = retain;
        this.contentType = contentType;
        this.correlationData = correlationData;
        this.responseTopic = responseTopic;
        this.messageExpiryInterval = messageExpiryInterval;
    }
    
    @NotNull
    public String getTopic() {
        return topic;
    }
    
    @NotNull
    public byte[] getPayload() {
        return payload;
    }
    
    @NotNull
    public MqttQoS getQos() {
        return qos;
    }
    
    public boolean isRetain() {
        return retain;
    }
    
    @Nullable
    public String getContentType() {
        return contentType;
    }
    
    @Nullable
    public byte[] getCorrelationData() {
        return correlationData;
    }
    
    @Nullable
    public String getResponseTopic() {
        return responseTopic;
    }
    
    public long getMessageExpiryInterval() {
        return messageExpiryInterval;
    }
}
