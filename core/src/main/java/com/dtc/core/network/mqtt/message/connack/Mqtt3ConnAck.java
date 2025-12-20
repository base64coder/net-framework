package com.dtc.core.network.mqtt.message.connack;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;

/**
 * MQTT 3.1/3.1.1 CONNACK 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3ConnAck implements MqttMessage {
    
    private final @NotNull MqttProtocolVersion protocolVersion;
    private final boolean sessionPresent;
    private final @NotNull MqttConnAckReturnCode returnCode;
    
    public Mqtt3ConnAck(@NotNull MqttProtocolVersion protocolVersion,
                       boolean sessionPresent,
                       @NotNull MqttConnAckReturnCode returnCode) {
        this.protocolVersion = protocolVersion;
        this.sessionPresent = sessionPresent;
        this.returnCode = returnCode;
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.CONNACK;
    }
    
    @Override
    @NotNull
    public MqttProtocolVersion getProtocolVersion() {
        return protocolVersion;
    }
    
    public boolean isSessionPresent() {
        return sessionPresent;
    }
    
    @NotNull
    public MqttConnAckReturnCode getReturnCode() {
        return returnCode;
    }
    
    @Override
    public byte getFixedHeaderByte() {
        // CONNACK 消息类型 = 2, 固定头部 = 0x20
        return 0x20;
    }
    
    @Override
    public int getRemainingLength() {
        // CONNACK 固定为 2 字节：Connect Acknowledge Flags (1 byte) + Return Code (1 byte)
        return 2;
    }
    
    @Override
    @NotNull
    public byte[] encode() {
        io.netty.buffer.ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
        try {
            // 固定头部
            buffer.writeByte(getFixedHeaderByte());
            
            // 剩余长度（固定为 2）
            buffer.writeByte(0x02);
            
            // 可变头部
            // Connect Acknowledge Flags
            byte flags = 0;
            if (sessionPresent && protocolVersion.isMqtt311()) {
                flags |= 0x01; // Session Present (仅 MQTT 3.1.1 支持)
            }
            buffer.writeByte(flags);
            
            // Return Code
            buffer.writeByte(returnCode.getCode());
            
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }
}
