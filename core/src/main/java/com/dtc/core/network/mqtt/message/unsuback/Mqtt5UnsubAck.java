package com.dtc.core.network.mqtt.message.unsuback;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.codec.MqttCodecUtil;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5ReasonCode;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 5.0 UNSUBACK 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt5UnsubAck implements MqttMessage {
    
    private final int packetIdentifier;
    private final @NotNull List<Mqtt5ReasonCode> reasonCodes;
    @NotNull
    private final Mqtt5Properties properties;
    
    public Mqtt5UnsubAck(int packetIdentifier,
                         @NotNull List<Mqtt5ReasonCode> reasonCodes,
                         @NotNull Mqtt5Properties properties) {
        this.packetIdentifier = packetIdentifier;
        this.reasonCodes = new ArrayList<>(reasonCodes);
        this.properties = properties;
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.UNSUBACK;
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
    public List<Mqtt5ReasonCode> getReasonCodes() {
        return Collections.unmodifiableList(reasonCodes);
    }
    
    @NotNull
    public Mqtt5Properties getProperties() {
        return properties;
    }
    
    @Override
    public byte getFixedHeaderByte() {
        return (byte) 0xB0; // UNSUBACK 消息类型 = 11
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
        
        // Reason Codes: 1 byte each
        length += reasonCodes.size();
        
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
            
            // Reason Codes
            for (Mqtt5ReasonCode reasonCode : reasonCodes) {
                buffer.writeByte(reasonCode.getValue());
            }
            
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }
}
