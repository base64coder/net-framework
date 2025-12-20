package com.dtc.core.network.mqtt.message.connect;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * MQTT 3.1/3.1.1 CONNECT 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt3ConnectTest {
    
    @Test
    void testEncodeDecodeBasic() {
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "test-client",
            60,
            true,
            null,
            null,
            null
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Connect);
        
        Mqtt3Connect decodedConnect = (Mqtt3Connect) decoded;
        assertEquals("test-client", decodedConnect.getClientIdentifier());
        assertEquals(60, decodedConnect.getKeepAlive());
        assertTrue(decodedConnect.isCleanSession());
        assertNull(decodedConnect.getUsername());
        assertNull(decodedConnect.getPassword());
        assertNull(decodedConnect.getWillPublish());
    }
    
    @Test
    void testEncodeDecodeWithUsernamePassword() {
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "client-with-auth",
            120,
            false,
            "username",
            "password".getBytes(),
            null
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Connect);
        
        Mqtt3Connect decodedConnect = (Mqtt3Connect) decoded;
        assertEquals("client-with-auth", decodedConnect.getClientIdentifier());
        assertEquals(120, decodedConnect.getKeepAlive());
        assertFalse(decodedConnect.isCleanSession());
        assertEquals("username", decodedConnect.getUsername());
        assertArrayEquals("password".getBytes(), decodedConnect.getPassword());
    }
    
    @Test
    void testEncodeDecodeWithWill() {
        MqttWillPublish will = new MqttWillPublish(
            "will/topic",
            "will message".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            true
        );
        
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "client-with-will",
            60,
            true,
            null,
            null,
            will
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Connect);
        
        Mqtt3Connect decodedConnect = (Mqtt3Connect) decoded;
        assertNotNull(decodedConnect.getWillPublish());
        assertEquals("will/topic", decodedConnect.getWillPublish().getTopic());
        assertArrayEquals("will message".getBytes(), decodedConnect.getWillPublish().getPayload());
        assertEquals(MqttQoS.AT_LEAST_ONCE, decodedConnect.getWillPublish().getQos());
        assertTrue(decodedConnect.getWillPublish().isRetain());
    }
    
    @Test
    void testEncodeDecodeWithAllFields() {
        MqttWillPublish will = new MqttWillPublish(
            "will/topic",
            "will payload".getBytes(),
            MqttQoS.EXACTLY_ONCE,
            false
        );
        
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "full-client",
            180,
            false,
            "user",
            "pass".getBytes(),
            will
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Connect);
        
        Mqtt3Connect decodedConnect = (Mqtt3Connect) decoded;
        assertEquals("full-client", decodedConnect.getClientIdentifier());
        assertEquals(180, decodedConnect.getKeepAlive());
        assertFalse(decodedConnect.isCleanSession());
        assertEquals("user", decodedConnect.getUsername());
        assertArrayEquals("pass".getBytes(), decodedConnect.getPassword());
        assertNotNull(decodedConnect.getWillPublish());
    }
    
    @Test
    void testMessageType() {
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "test",
            60,
            true,
            null,
            null,
            null
        );
        
        assertEquals(MqttMessageType.CONNECT, connect.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, connect.getProtocolVersion());
    }
    
    @Test
    void testFixedHeader() {
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "test",
            60,
            true,
            null,
            null,
            null
        );
        
        assertEquals(0x10, connect.getFixedHeaderByte());
        assertTrue(connect.getRemainingLength() > 0);
    }
    
    @Test
    void testEmptyClientId() {
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "",
            60,
            true, // Clean Session must be true for empty client ID
            null,
            null,
            null
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Connect);
        assertEquals("", ((Mqtt3Connect) decoded).getClientIdentifier());
    }
    
    @Test
    void testMqtt31Version() {
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1,
            "client-31",
            60,
            true,
            null,
            null,
            null
        );
        
        assertEquals(MqttProtocolVersion.MQTT_3_1, connect.getProtocolVersion());
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Connect);
    }
}
