package com.dtc.core.network.mqtt.message.publish;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.codec.MqttCodecUtil;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 3.1/3.1.1 PUBACK 消息（QoS 1 发布确认）
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3PubAck implements MqttMessage {
    
    private final int packetIdentifier;
    
    public Mqtt3PubAck(int packetIdentifier) {
        this.packetIdentifier = packetIdentifier;
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.PUBACK;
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
        // PUBACK 消息类型 = 4, 固定头部 = 0x40
        return 0x40;
    }
    
    @Override
    public int getRemainingLength() {
        // PUBACK 固定为 2 字节：Packet Identifier
        return 2;
    }
    
    @Override
    @NotNull
    public byte[] encode() {
        ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
        try {
            buffer.writeByte(getFixedHeaderByte());
            buffer.writeByte(0x02); // 剩余长度
            MqttCodecUtil.writePacketIdentifier(buffer, packetIdentifier);
            
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }
}
