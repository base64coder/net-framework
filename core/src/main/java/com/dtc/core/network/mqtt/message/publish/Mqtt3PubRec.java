package com.dtc.core.network.mqtt.message.publish;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.codec.MqttCodecUtil;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 3.1/3.1.1 PUBREC 消息（QoS 2 发布收到）
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3PubRec implements MqttMessage {
    
    private final int packetIdentifier;
    
    public Mqtt3PubRec(int packetIdentifier) {
        this.packetIdentifier = packetIdentifier;
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.PUBREC;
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
        // PUBREC 消息类型 = 5, 固定头部 = 0x50
        return 0x50;
    }
    
    @Override
    public int getRemainingLength() {
        return 2;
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
