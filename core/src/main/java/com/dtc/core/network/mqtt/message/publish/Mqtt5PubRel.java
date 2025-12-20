package com.dtc.core.network.mqtt.message.publish;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.codec.MqttCodecUtil;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5ReasonCode;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 5.0 PUBREL 消息（QoS 2 发布释放）
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt5PubRel implements MqttMessage {
    
    private final int packetIdentifier;
    private final @NotNull Mqtt5ReasonCode reasonCode;
    @NotNull
    private final Mqtt5Properties properties;
    
    public Mqtt5PubRel(int packetIdentifier,
                      @NotNull Mqtt5ReasonCode reasonCode,
                      @NotNull Mqtt5Properties properties) {
        this.packetIdentifier = packetIdentifier;
        this.reasonCode = reasonCode;
        this.properties = properties;
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.PUBREL;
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
    public Mqtt5ReasonCode getReasonCode() {
        return reasonCode;
    }
    
    @NotNull
    public Mqtt5Properties getProperties() {
        return properties;
    }
    
    @Override
    public byte getFixedHeaderByte() {
        // PUBREL 消息类型 = 6, DUP=0, QoS=1, RETAIN=0, 固定头部 = 0x62
        return 0x62;
    }
    
    @Override
    public int getRemainingLength() {
        int length = 0;
        
        // Packet Identifier: 2 bytes
        length += 2;
        
        // Reason Code: 1 byte
        length += 1;
        
        // Properties Length (可变长度编码)
        int propertiesLength = calculatePropertiesLength();
        length += MqttCodecUtil.calculateRemainingLengthBytes(propertiesLength);
        length += propertiesLength;
        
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
            
            // Reason Code
            buffer.writeByte(reasonCode.getValue());
            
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
            
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }
}
