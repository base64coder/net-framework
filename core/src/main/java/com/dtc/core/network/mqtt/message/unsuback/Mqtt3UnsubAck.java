package com.dtc.core.network.mqtt.message.unsuback;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.codec.MqttCodecUtil;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 3.1/3.1.1 UNSUBACK 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3UnsubAck implements MqttMessage {
    
    private final int packetIdentifier;
    
    public Mqtt3UnsubAck(int packetIdentifier) {
        this.packetIdentifier = packetIdentifier;
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.UNSUBACK;
    }
    
    @Override
    @NotNull
    public MqttProtocolVersion getProtocolVersion() {
        return MqttProtocolVersion.MQTT_3_1_1;
    }
    
    public int getPacketIdentifier() {
        return packetIdentifier;
    }
    
    @Override
    public byte getFixedHeaderByte() {
        // UNSUBACK 消息类型 = 11, 固定头部 = 0xB0
        return (byte) 0xB0;
    }
    
    @Override
    public int getRemainingLength() {
        return 2; // Packet Identifier
    }
    
    @Override
    @NotNull
    public byte[] encode() {
        ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
        try {
            buffer.writeByte(getFixedHeaderByte());
            buffer.writeByte(0x02);
            MqttCodecUtil.writePacketIdentifier(buffer, packetIdentifier);
            
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }
}
