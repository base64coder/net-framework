package com.dtc.core.network.mqtt.message.connect;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * MQTT 5.0 CONNECT 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5ConnectTest {
    
    @Test
    void testEncodeDecodeBasic() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5Connect connect = new Mqtt5Connect(
            "test-client-5.0",
            60,
            true,
            null,
            null,
            null,
            properties
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Connect);
        
        Mqtt5Connect decodedConnect = (Mqtt5Connect) decoded;
        assertEquals("test-client-5.0", decodedConnect.getClientIdentifier());
        assertEquals(60, decodedConnect.getKeepAlive());
        assertTrue(decodedConnect.isCleanStart());
    }
    
    @Test
    void testEncodeDecodeWithProperties() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.RECEIVE_MAXIMUM, 65535));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.MAXIMUM_PACKET_SIZE, 1024 * 1024));
        
        Mqtt5Connect connect = new Mqtt5Connect(
            "client-with-props",
            60,
            true,
            null,
            null,
            null,
            properties
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Connect);
        
        Mqtt5Connect decodedConnect = (Mqtt5Connect) decoded;
        assertEquals(Integer.valueOf(3600), decodedConnect.getProperties().getSessionExpiryInterval());
        assertEquals(Integer.valueOf(65535), decodedConnect.getProperties().getReceiveMaximum());
    }
    
    @Test
    void testEncodeDecodeWithUsernamePassword() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5Connect connect = new Mqtt5Connect(
            "client-auth",
            60,
            true,
            "username",
            "password".getBytes(),
            null,
            properties
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Connect);
        
        Mqtt5Connect decodedConnect = (Mqtt5Connect) decoded;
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
        
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5Connect connect = new Mqtt5Connect(
            "client-will",
            60,
            true,
            null,
            null,
            will,
            properties
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Connect);
        
        Mqtt5Connect decodedConnect = (Mqtt5Connect) decoded;
        assertNotNull(decodedConnect.getWillPublish());
        assertEquals("will/topic", decodedConnect.getWillPublish().getTopic());
    }
    
    @Test
    void testMessageType() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5Connect connect = new Mqtt5Connect("test", 60, true, null, null, null, properties);
        
        assertEquals(MqttMessageType.CONNECT, connect.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_5_0, connect.getProtocolVersion());
    }
    
    @Test
    void testCleanStart() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5Connect connect1 = new Mqtt5Connect("test", 60, true, null, null, null, properties);
        assertTrue(connect1.isCleanStart());
        
        Mqtt5Connect connect2 = new Mqtt5Connect("test", 60, false, null, null, null, properties);
        assertFalse(connect2.isCleanStart());
    }
}
