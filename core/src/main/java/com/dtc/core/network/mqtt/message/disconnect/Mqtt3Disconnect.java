package com.dtc.core.network.mqtt.message.disconnect;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;

/**
 * MQTT 3.1/3.1.1 DISCONNECT 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3Disconnect implements MqttMessage {
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.DISCONNECT;
    }
    
    @Override
    @NotNull
    public MqttProtocolVersion getProtocolVersion() {
        return MqttProtocolVersion.MQTT_3_1_1;
    }
    
    @Override
    public byte getFixedHeaderByte() {
        // DISCONNECT 消息类型 = 14, 固定头部 = 0xE0
        return (byte) 0xE0;
    }
    
    @Override
    public int getRemainingLength() {
        return 0; // MQTT 3.1.1 DISCONNECT 没有载荷
    }
    
    @Override
    @NotNull
    public byte[] encode() {
        return new byte[]{(byte) 0xE0, 0x00};
    }
}
