package com.dtc.core.network.mqtt.message.subscribe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.codec.MqttCodecUtil;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 5.0 SUBSCRIBE 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt5Subscribe implements MqttMessage {
    
    private final int packetIdentifier;
    private final @NotNull List<SubscriptionRequest> subscriptions;
    @NotNull
    private final Mqtt5Properties properties;
    
    public Mqtt5Subscribe(int packetIdentifier,
                         @NotNull List<SubscriptionRequest> subscriptions,
                         @NotNull Mqtt5Properties properties) {
        this.packetIdentifier = packetIdentifier;
        this.subscriptions = new ArrayList<>(subscriptions);
        this.properties = properties;
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.SUBSCRIBE;
    }
    
    @Override
    @NotNull
    public MqttProtocolVersion getProtocolVersion() {
        return MqttProtocolVersion.MQTT_5_0;
    }
    
    public int getPacketIdentifier() {
        return packetIdentifier;
    }
    
    @NotNull
    public List<SubscriptionRequest> getSubscriptions() {
        return Collections.unmodifiableList(subscriptions);
    }
    
    @NotNull
    public Mqtt5Properties getProperties() {
        return properties;
    }
    
    @Override
    public byte getFixedHeaderByte() {
        return (byte) 0x82; // SUBSCRIBE 消息类型 = 8, QoS = 1
    }
    
    @Override
    public int getRemainingLength() {
        int length = 0;
        
        // Packet Identifier: 2 bytes
        length += 2;
        
        // Properties Length (可变长度编码)
        int propertiesLength = calculatePropertiesLength();
        length += MqttCodecUtil.calculateRemainingLengthBytes(propertiesLength);
        length += propertiesLength;
        
        // Subscriptions
        for (SubscriptionRequest sub : subscriptions) {
            // Topic Filter
            length += 2 + sub.getTopicFilter().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            // Subscription Options: 1 byte
            length += 1;
        }
        
        return length;
    }
    
    private int calculatePropertiesLength() {
        int length = 0;
        for (com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property prop : properties.getAllProperties()) {
            length += 1; // Property Identifier
            if (prop.isIntValue()) {
                length += 4;
            } else if (prop.isStringValue()) {
                String str = prop.getStringValue();
                length += 2 + str.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            } else if (prop.isBinaryValue()) {
                length += 2 + prop.getBinaryValue().length;
            }
        }
        return length;
    }
    
    @Override
    @NotNull
    public byte[] encode() {
        ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
        try {
            buffer.writeByte(getFixedHeaderByte());
            
            int remainingLength = getRemainingLength();
            MqttCodecUtil.writeRemainingLength(buffer, remainingLength);
            
            // Packet Identifier
            MqttCodecUtil.writePacketIdentifier(buffer, packetIdentifier);
            
            // Properties Length
            int propertiesLength = calculatePropertiesLength();
            MqttCodecUtil.writeRemainingLength(buffer, propertiesLength);
            
            // Properties
            for (com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property prop : properties.getAllProperties()) {
                buffer.writeByte(prop.getIdentifier().getValue());
                if (prop.isIntValue()) {
                    buffer.writeInt(prop.getIntValue());
                } else if (prop.isStringValue()) {
                    MqttCodecUtil.writeUtf8String(buffer, prop.getStringValue());
                } else if (prop.isBinaryValue()) {
                    byte[] data = prop.getBinaryValue();
                    buffer.writeShort(data.length);
                    buffer.writeBytes(data);
                }
            }
            
            // Subscriptions
            for (SubscriptionRequest sub : subscriptions) {
                MqttCodecUtil.writeUtf8String(buffer, sub.getTopicFilter());
                // Subscription Options (简化：只包含 QoS)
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
