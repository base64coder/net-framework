package com.dtc.core.network.mqtt.serialization;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.google.protobuf.Message;
import com.google.protobuf.MessageLite;
import com.google.protobuf.Parser;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * MQTT Protobuf 发布辅助类
 * 
 * 提供便捷方法创建使用 Protobuf 序列化的 MQTT PUBLISH 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Singleton
public class MqttProtobufPublishHelper {
    
    private static final Logger log = LoggerFactory.getLogger(MqttProtobufPublishHelper.class);
    
    private final MqttPayloadSerializer payloadSerializer;
    
    @Inject
    public MqttProtobufPublishHelper(@NotNull MqttPayloadSerializer payloadSerializer) {
        this.payloadSerializer = payloadSerializer;
    }
    
    /**
     * 创建使用 Protobuf 序列化的 PUBLISH 消息
     * 
     * @param topic 主题
     * @param message Protobuf 消息
     * @param qos QoS 等级
     * @param retain 是否保留
     * @param packetIdentifier 包标识符（QoS > 0 时必需）
     * @return MQTT PUBLISH 消息
     */
    @NotNull
    public Mqtt3Publish createProtobufPublish(@NotNull String topic,
                                            @NotNull Message message,
                                            @NotNull MqttQoS qos,
                                            boolean retain,
                                            int packetIdentifier) {
        byte[] payload = payloadSerializer.serializeProtobuf(message);
        return new Mqtt3Publish(topic, payload, qos, retain, false, packetIdentifier);
    }
    
    /**
     * 创建使用 Protobuf 序列化的 PUBLISH 消息（MessageLite）
     */
    @NotNull
    public Mqtt3Publish createProtobufPublish(@NotNull String topic,
                                            @NotNull MessageLite message,
                                            @NotNull MqttQoS qos,
                                            boolean retain,
                                            int packetIdentifier) {
        byte[] payload = payloadSerializer.serializeProtobuf(message);
        return new Mqtt3Publish(topic, payload, qos, retain, false, packetIdentifier);
    }
    
    /**
     * 从 PUBLISH 消息中提取 Protobuf 消息
     * 
     * @param publish MQTT PUBLISH 消息
     * @param parser Protobuf Parser
     * @param <T> 消息类型
     * @return 反序列化后的 Protobuf 消息
     */
    @NotNull
    public <T extends Message> T extractProtobufMessage(@NotNull Mqtt3Publish publish, 
                                                         @NotNull Parser<T> parser) {
        byte[] payload = publish.getPayload();
        return payloadSerializer.deserializeProtobuf(payload, parser);
    }
    
    /**
     * 从 PUBLISH 消息中提取 Protobuf MessageLite
     */
    @NotNull
    public <T extends MessageLite> T extractProtobufMessageLite(@NotNull Mqtt3Publish publish,
                                                              @NotNull Parser<T> parser) {
        byte[] payload = publish.getPayload();
        return payloadSerializer.deserializeProtobufLite(payload, parser);
    }
    
    /**
     * 检查 PUBLISH 消息的 payload 是否为 Protobuf 类型
     */
    public boolean isProtobufPayload(@NotNull Mqtt3Publish publish) {
        return payloadSerializer.isProtobuf(publish.getPayload());
    }
}
