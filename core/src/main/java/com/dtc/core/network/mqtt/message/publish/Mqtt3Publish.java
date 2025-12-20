package com.dtc.core.network.mqtt.message.publish;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.codec.MqttCodecUtil;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 3.1/3.1.1 PUBLISH 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3Publish implements MqttMessage {
    
    private final @NotNull String topic;
    private final @NotNull byte[] payload;
    private final @NotNull MqttQoS qos;
    private final boolean retain;
    private final boolean duplicate;
    private final int packetIdentifier; // 仅当 QoS > 0 时有效
    
    public Mqtt3Publish(@NotNull String topic,
                      @NotNull byte[] payload,
                      @NotNull MqttQoS qos,
                      boolean retain,
                      boolean duplicate,
                      int packetIdentifier) {
        this.topic = topic;
        this.payload = payload;
        this.qos = qos;
        this.retain = retain;
        this.duplicate = duplicate;
        this.packetIdentifier = packetIdentifier;
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.PUBLISH;
    }
    
    @Override
    @NotNull
    public MqttProtocolVersion getProtocolVersion() {
        return MqttProtocolVersion.MQTT_3_1_1;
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
    
    @Override
    public byte getFixedHeaderByte() {
        // PUBLISH 消息类型 = 3
        byte fixedHeader = (byte) 0x30;
        
        // DUP 标志
        if (duplicate) {
            fixedHeader |= 0x08;
        }
        
        // QoS 标志
        fixedHeader |= (qos.getValue() << 1);
        
        // Retain 标志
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
        
        // Payload
        length += payload.length;
        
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
