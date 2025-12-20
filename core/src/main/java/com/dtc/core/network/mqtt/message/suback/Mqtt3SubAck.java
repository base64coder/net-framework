package com.dtc.core.network.mqtt.message.suback;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * MQTT 3.1/3.1.1 SUBACK 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3SubAck implements MqttMessage {
    
    private final int packetIdentifier;
    private final @NotNull List<MqttQoS> grantedQosLevels;
    
    public Mqtt3SubAck(int packetIdentifier, @NotNull List<MqttQoS> grantedQosLevels) {
        this.packetIdentifier = packetIdentifier;
        this.grantedQosLevels = new ArrayList<>(grantedQosLevels);
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.SUBACK;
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
    public List<MqttQoS> getGrantedQosLevels() {
        return Collections.unmodifiableList(grantedQosLevels);
    }
    
    @Override
    public byte getFixedHeaderByte() {
        // SUBACK 消息类型 = 9, 固定头部 = 0x90
        return (byte) 0x90;
    }
    
    @Override
    public int getRemainingLength() {
        // Packet Identifier (2 bytes) + QoS levels (1 byte each)
        return 2 + grantedQosLevels.size();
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
            
            // Granted QoS levels
            for (MqttQoS qos : grantedQosLevels) {
                buffer.writeByte(qos.getValue());
            }
            
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }
}
