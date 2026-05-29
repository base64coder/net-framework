package com.dtc.core.network.mqtt.message.publish;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.codec.MqttCodecUtil;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 5.0 PUBLISH 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt5Publish implements MqttMessage {
    
    private final @NotNull String topic;
    private final @NotNull byte[] payload;
    private final @NotNull MqttQoS qos;
    private final boolean retain;
    private final boolean duplicate;
    private final int packetIdentifier; // 仅当 QoS > 0 时有效
    @NotNull
    private final Mqtt5Properties properties;
    
    public Mqtt5Publish(@NotNull String topic,
                      @NotNull byte[] payload,
                      @NotNull MqttQoS qos,
                      boolean retain,
                      boolean duplicate,
                      int packetIdentifier,
                      @NotNull com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties properties) {
        this.topic = topic;
        this.payload = payload;
        this.qos = qos;
        this.retain = retain;
        this.duplicate = duplicate;
        this.packetIdentifier = packetIdentifier;
        this.properties = properties;
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.PUBLISH;
    }
    
    @Override
    @NotNull
    public MqttProtocolVersion getProtocolVersion() {
        return MqttProtocolVersion.MQTT_5_0;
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
    
    public boolean isDuplicate() {
        return duplicate;
    }
    
    public int getPacketIdentifier() {
        return packetIdentifier;
    }
    
    @NotNull
    public Mqtt5Properties getProperties() {
        return properties;
    }
    
    @Override
    public byte getFixedHeaderByte() {
        byte fixedHeader = (byte) 0x30; // PUBLISH 消息类型 = 3
        
        if (duplicate) {
            fixedHeader |= 0x08;
        }
        
        fixedHeader |= (qos.getValue() << 1);
        
        if (retain) {
            fixedHeader |= 0x01;
        }
        
        return fixedHeader;
    }
    
    @Override
    public int getRemainingLength() {
        int length = 0;
        
        // Topic Name
        length += 2 + topic.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        
        // Packet Identifier (only if QoS > 0)
        if (qos.getValue() > 0) {
            length += 2;
        }
        
        // Properties Length (可变长度编码)
        int propertiesLength = calculatePropertiesLength();
        length += MqttCodecUtil.calculateRemainingLengthBytes(propertiesLength);
        length += propertiesLength;
        
        // Payload
        length += payload.length;
        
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
            } else if (prop.getValue() instanceof com.dtc.core.network.mqtt.message.mqtt5.Mqtt5UserProperty userProp) {
                length += 2 + userProp.getKey().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                length += 2 + userProp.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            }
        }
        return length;
    }
    
    @Override
    @NotNull
    public byte[] encode() {
        ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
        try {
            // 固定头部
            buffer.writeByte(getFixedHeaderByte());
            
            // 剩余长度
            int remainingLength = getRemainingLength();
            MqttCodecUtil.writeRemainingLength(buffer, remainingLength);
            
            // 可变头部
            // Topic Name
            MqttCodecUtil.writeUtf8String(buffer, topic);
            
            // Packet Identifier (only if QoS > 0)
            if (qos.getValue() > 0) {
                MqttCodecUtil.writePacketIdentifier(buffer, packetIdentifier);
            }
            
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
                } else if (prop.getValue() instanceof com.dtc.core.network.mqtt.message.mqtt5.Mqtt5UserProperty userProp) {
                    MqttCodecUtil.writeUtf8String(buffer, userProp.getKey());
                    MqttCodecUtil.writeUtf8String(buffer, userProp.getValue());
                } else if (prop.isBinaryValue()) {
                    byte[] data = prop.getBinaryValue();
                    buffer.writeShort(data.length);
                    buffer.writeBytes(data);
                }
            }
            
            // 载荷
            buffer.writeBytes(payload);
            
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }
}
