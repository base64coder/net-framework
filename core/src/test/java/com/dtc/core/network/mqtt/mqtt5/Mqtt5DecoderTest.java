package com.dtc.core.network.mqtt.mqtt5;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.Mqtt5Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connack.Mqtt5ConnAck;
import com.dtc.core.network.mqtt.message.connect.Mqtt5Connect;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt5Disconnect;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5ReasonCode;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubAck;
import com.dtc.core.network.mqtt.message.publish.Mqtt5Publish;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * MQTT 5.0 解码器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5DecoderTest {
    
    @Test
    void testDecodeConnect() {
        // 创建 MQTT 5.0 CONNECT 消息
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600));
        
        Mqtt5Connect connect = new Mqtt5Connect(
            "test-client",
            60,
            true,
            null,
            null,
            null,
            properties
        );
        
        // 编码
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.CONNECT, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt5Connect);
        
        Mqtt5Connect decodedConnect = (Mqtt5Connect) decoded;
        assertEquals("test-client", decodedConnect.getClientIdentifier());
        assertEquals(60, decodedConnect.getKeepAlive());
        assertTrue(decodedConnect.isCleanStart());
        assertEquals(MqttProtocolVersion.MQTT_5_0, decodedConnect.getProtocolVersion());
    }
    
    @Test
    void testDecodeConnAck() {
        // 创建 MQTT 5.0 CONNACK 消息
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.RECEIVE_MAXIMUM, 65535));
        
        Mqtt5ConnAck connAck = new Mqtt5ConnAck(
            false,
            Mqtt5ReasonCode.SUCCESS,
            properties
        );
        
        // 编码
        byte[] encoded = connAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.CONNACK, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt5ConnAck);
        
        Mqtt5ConnAck decodedConnAck = (Mqtt5ConnAck) decoded;
        assertFalse(decodedConnAck.isSessionPresent());
        assertEquals(Mqtt5ReasonCode.SUCCESS, decodedConnAck.getReasonCode());
    }
    
    @Test
    void testDecodePublish() {
        // 创建 MQTT 5.0 PUBLISH 消息
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.CONTENT_TYPE, "application/json"));
        
        Mqtt5Publish publish = new Mqtt5Publish(
            "test/topic",
            "Hello MQTT 5.0".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1,
            properties
        );
        
        // 编码
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.PUBLISH, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt5Publish);
        
        Mqtt5Publish decodedPublish = (Mqtt5Publish) decoded;
        assertEquals("test/topic", decodedPublish.getTopic());
        assertEquals(MqttQoS.AT_LEAST_ONCE, decodedPublish.getQos());
        assertEquals(1, decodedPublish.getPacketIdentifier());
    }
    
    @Test
    void testDecodePubAck() {
        // 创建 MQTT 5.0 PUBACK 消息
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5PubAck pubAck = new Mqtt5PubAck(
            1,
            Mqtt5ReasonCode.SUCCESS,
            properties
        );
        
        // 编码
        byte[] encoded = pubAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.PUBACK, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt5PubAck);
        
        Mqtt5PubAck decodedPubAck = (Mqtt5PubAck) decoded;
        assertEquals(1, decodedPubAck.getPacketIdentifier());
        assertEquals(Mqtt5ReasonCode.SUCCESS, decodedPubAck.getReasonCode());
    }
    
    @Test
    void testDecodeDisconnect() {
        // 创建 MQTT 5.0 DISCONNECT 消息
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.REASON_STRING, "Normal shutdown"));
        
        Mqtt5Disconnect disconnect = new Mqtt5Disconnect(
            Mqtt5ReasonCode.NORMAL_DISCONNECTION,
            properties
        );
        
        // 编码
        byte[] encoded = disconnect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 解码
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertEquals(MqttMessageType.DISCONNECT, decoded.getMessageType());
        assertTrue(decoded instanceof Mqtt5Disconnect);
        
        Mqtt5Disconnect decodedDisconnect = (Mqtt5Disconnect) decoded;
        assertEquals(Mqtt5ReasonCode.NORMAL_DISCONNECTION, decodedDisconnect.getReasonCode());
    }
}
