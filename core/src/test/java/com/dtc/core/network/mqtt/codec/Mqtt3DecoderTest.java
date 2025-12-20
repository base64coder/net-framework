package com.dtc.core.network.mqtt.codec;

import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingReq;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingResp;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt3Disconnect;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubAck;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe;
import com.dtc.core.network.mqtt.message.suback.Mqtt3SubAck;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT 3.1/3.1.1 解码器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt3DecoderTest {
    
    @Test
    void testDecodeConnect() {
        // 创建 CONNECT 消息
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "test-client",
            60,
            true,
            null,
            null,
            null
        );
        
        // 编码
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.CONNECT, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt3Connect);
        
        Mqtt3Connect decodedConnect = (Mqtt3Connect) decoded;
        assertEquals("test-client", decodedConnect.getClientIdentifier());
        assertEquals(60, decodedConnect.getKeepAlive());
        assertTrue(decodedConnect.isCleanSession());
    }
    
    @Test
    void testDecodeConnAck() {
        // 创建 CONNACK 消息
        Mqtt3ConnAck connAck = new Mqtt3ConnAck(
            MqttProtocolVersion.MQTT_3_1_1,
            false,
            MqttConnAckReturnCode.ACCEPTED
        );
        
        // 编码
        byte[] encoded = connAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.CONNACK, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt3ConnAck);
        
        Mqtt3ConnAck decodedConnAck = (Mqtt3ConnAck) decoded;
        assertFalse(decodedConnAck.isSessionPresent());
        assertEquals(MqttConnAckReturnCode.ACCEPTED, decodedConnAck.getReturnCode());
    }
    
    @Test
    void testDecodePublish() {
        // 创建 PUBLISH 消息
        Mqtt3Publish publish = new Mqtt3Publish(
            "test/topic",
            "Hello MQTT".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1
        );
        
        // 编码
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.PUBLISH, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt3Publish);
        
        Mqtt3Publish decodedPublish = (Mqtt3Publish) decoded;
        assertEquals("test/topic", decodedPublish.getTopic());
        assertEquals(MqttQoS.AT_LEAST_ONCE, decodedPublish.getQos());
        assertEquals(1, decodedPublish.getPacketIdentifier());
        assertArrayEquals("Hello MQTT".getBytes(), decodedPublish.getPayload());
    }
    
    @Test
    void testDecodePubAck() {
        // 创建 PUBACK 消息
        Mqtt3PubAck pubAck = new Mqtt3PubAck(1);
        
        // 编码
        byte[] encoded = pubAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.PUBACK, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt3PubAck);
        
        Mqtt3PubAck decodedPubAck = (Mqtt3PubAck) decoded;
        assertEquals(1, decodedPubAck.getPacketIdentifier());
    }
    
    @Test
    void testDecodePingReq() {
        // 创建 PINGREQ 消息
        Mqtt3PingReq pingReq = new Mqtt3PingReq();
        
        // 编码
        byte[] encoded = pingReq.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.PINGREQ, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt3PingReq);
    }
    
    @Test
    void testDecodePingResp() {
        // 创建 PINGRESP 消息
        Mqtt3PingResp pingResp = new Mqtt3PingResp();
        
        // 编码
        byte[] encoded = pingResp.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.PINGRESP, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt3PingResp);
    }
    
    @Test
    void testDecodeDisconnect() {
        // 创建 DISCONNECT 消息
        Mqtt3Disconnect disconnect = new Mqtt3Disconnect();
        
        // 编码
        byte[] encoded = disconnect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.DISCONNECT, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt3Disconnect);
    }
}
