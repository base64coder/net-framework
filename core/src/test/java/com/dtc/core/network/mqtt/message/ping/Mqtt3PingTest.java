package com.dtc.core.network.mqtt.message.ping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * MQTT 3.1/3.1.1 PINGREQ/PINGRESP 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt3PingTest {
    
    @Test
    void testPingReqEncodeDecode() {
        Mqtt3PingReq pingReq = new Mqtt3PingReq();
        
        byte[] encoded = pingReq.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3PingReq);
    }
    
    @Test
    void testPingRespEncodeDecode() {
        Mqtt3PingResp pingResp = new Mqtt3PingResp();
        
        byte[] encoded = pingResp.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3PingResp);
    }
    
    @Test
    void testPingReqMessageType() {
        Mqtt3PingReq pingReq = new Mqtt3PingReq();
        
        assertEquals(MqttMessageType.PINGREQ, pingReq.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, pingReq.getProtocolVersion());
        assertEquals((byte) 0xC0, pingReq.getFixedHeaderByte());
        assertEquals(0, pingReq.getRemainingLength());
    }
    
    @Test
    void testPingRespMessageType() {
        Mqtt3PingResp pingResp = new Mqtt3PingResp();
        
        assertEquals(MqttMessageType.PINGRESP, pingResp.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, pingResp.getProtocolVersion());
        assertEquals((byte) 0xD0, pingResp.getFixedHeaderByte());
        assertEquals(0, pingResp.getRemainingLength());
    }
    
    @Test
    void testPingReqEncoding() {
        Mqtt3PingReq pingReq = new Mqtt3PingReq();
        byte[] encoded = pingReq.encode();
        
        assertEquals(2, encoded.length);
        assertEquals((byte) 0xC0, encoded[0]);
        assertEquals(0x00, encoded[1]);
    }
    
    @Test
    void testPingRespEncoding() {
        Mqtt3PingResp pingResp = new Mqtt3PingResp();
        byte[] encoded = pingResp.encode();
        
        assertEquals(2, encoded.length);
        assertEquals((byte) 0xD0, encoded[0]);
        assertEquals(0x00, encoded[1]);
    }
}
