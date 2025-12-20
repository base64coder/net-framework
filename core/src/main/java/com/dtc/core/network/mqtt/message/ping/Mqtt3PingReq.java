package com.dtc.core.network.mqtt.message.ping;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;

/**
 * MQTT 3.1/3.1.1 PINGREQ 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3PingReq implements MqttMessage {
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.PINGREQ;
    }
    
    @Override
    @NotNull
    public MqttProtocolVersion getProtocolVersion() {
        return MqttProtocolVersion.MQTT_3_1_1;
    }
    
    @Override
    public byte getFixedHeaderByte() {
        // PINGREQ 消息类型 = 12, 固定头部 = 0xC0
        return (byte) 0xC0;
    }
    
    @Override
    public int getRemainingLength() {
        return 0; // PINGREQ 没有载荷
    }
    
    @Override
    @NotNull
    public byte[] encode() {
        return new byte[]{(byte) 0xC0, 0x00};
    }
}
