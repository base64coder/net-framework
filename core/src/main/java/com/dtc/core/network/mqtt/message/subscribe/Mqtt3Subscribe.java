package com.dtc.core.network.mqtt.message.subscribe;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * MQTT 3.1/3.1.1 SUBSCRIBE 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3Subscribe implements MqttMessage {
    
    private final int packetIdentifier;
    private final @NotNull List<SubscriptionRequest> subscriptions;
    
    public Mqtt3Subscribe(int packetIdentifier, @NotNull List<SubscriptionRequest> subscriptions) {
        this.packetIdentifier = packetIdentifier;
        this.subscriptions = new ArrayList<>(subscriptions);
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.SUBSCRIBE;
    }
    
    @Override
    @NotNull
    public MqttProtocolVersion getProtocolVersion() {
        return MqttProtocolVersion.MQTT_3_1_1;
    }
    
    public int getPacketIdentifier() {
        return packetIdentifier;
    }
    
    @NotNull
    public List<SubscriptionRequest> getSubscriptions() {
        return Collections.unmodifiableList(subscriptions);
    }
    
    @Override
    public byte getFixedHeaderByte() {
        // SUBSCRIBE 消息类型 = 8, QoS = 1 (必须), 固定头部 = 0x82
        return (byte) 0x82;
    }
    
    @Override
    public int getRemainingLength() {
        int length = 2; // Packet Identifier
        
        for (SubscriptionRequest sub : subscriptions) {
            // Topic Filter (2 bytes length + string)
            length += 2 + sub.getTopicFilter().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            // Requested QoS: 1 byte
            length += 1;
        }
        
        return length;
    }
    
    @Override
    @NotNull
    public byte[] encode() {
        io.netty.buffer.ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
        try {
            buffer.writeByte(getFixedHeaderByte());
            
            int remainingLength = getRemainingLength();
            com.dtc.core.network.mqtt.codec.MqttCodecUtil.writeRemainingLength(buffer, remainingLength);
            
            // Packet Identifier
            com.dtc.core.network.mqtt.codec.MqttCodecUtil.writePacketIdentifier(buffer, packetIdentifier);
            
            // Subscriptions
            for (SubscriptionRequest sub : subscriptions) {
                com.dtc.core.network.mqtt.codec.MqttCodecUtil.writeUtf8String(buffer, sub.getTopicFilter());
                buffer.writeByte(sub.getRequestedQos().getValue());
            }
            
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }
    
    /**
     * 订阅请求
     */
    public static class SubscriptionRequest {
        private final @NotNull String topicFilter;
        private final @NotNull MqttQoS requestedQos;
        
        public SubscriptionRequest(@NotNull String topicFilter, @NotNull MqttQoS requestedQos) {
            this.topicFilter = topicFilter;
            this.requestedQos = requestedQos;
        }
        
        @NotNull
        public String getTopicFilter() {
            return topicFilter;
        }
        
        @NotNull
        public MqttQoS getRequestedQos() {
            return requestedQos;
        }
    }
}
