package com.dtc.core.network.mqtt.message.unsubscribe;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * MQTT 3.1/3.1.1 UNSUBSCRIBE 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3Unsubscribe implements MqttMessage {
    
    private final int packetIdentifier;
    private final @NotNull List<String> topicFilters;
    
    public Mqtt3Unsubscribe(int packetIdentifier, @NotNull List<String> topicFilters) {
        this.packetIdentifier = packetIdentifier;
        this.topicFilters = new ArrayList<>(topicFilters);
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.UNSUBSCRIBE;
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
    public List<String> getTopicFilters() {
        return Collections.unmodifiableList(topicFilters);
    }
    
    @Override
    public byte getFixedHeaderByte() {
        // UNSUBSCRIBE 消息类型 = 10, QoS = 1 (必须), 固定头部 = 0xA2
        return (byte) 0xA2;
    }
    
    @Override
    public int getRemainingLength() {
        int length = 2; // Packet Identifier
        
        for (String topicFilter : topicFilters) {
            // Topic Filter (2 bytes length + string)
            length += 2 + topicFilter.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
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
            
            // Topic Filters
            for (String topicFilter : topicFilters) {
                com.dtc.core.network.mqtt.codec.MqttCodecUtil.writeUtf8String(buffer, topicFilter);
            }
            
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }
}
