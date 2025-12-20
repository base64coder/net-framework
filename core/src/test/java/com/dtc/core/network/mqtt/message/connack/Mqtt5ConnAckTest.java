package com.dtc.core.network.mqtt.message.connack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.Mqtt5Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5ReasonCode;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * MQTT 5.0 CONNACK 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5ConnAckTest {
    
    @Test
    void testEncodeDecodeSuccess() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5ConnAck connAck = new Mqtt5ConnAck(
            false,
            Mqtt5ReasonCode.SUCCESS,
            properties
        );
        
        byte[] encoded = connAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5ConnAck);
        
        Mqtt5ConnAck decodedConnAck = (Mqtt5ConnAck) decoded;
        assertFalse(decodedConnAck.isSessionPresent());
        assertEquals(Mqtt5ReasonCode.SUCCESS, decodedConnAck.getReasonCode());
    }
    
    @Test
    void testEncodeDecodeWithSessionPresent() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5ConnAck connAck = new Mqtt5ConnAck(
            true,
            Mqtt5ReasonCode.SUCCESS,
            properties
        );
        
        byte[] encoded = connAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5ConnAck);
        assertTrue(((Mqtt5ConnAck) decoded).isSessionPresent());
    }
    
    @Test
    void testEncodeDecodeWithProperties() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.RECEIVE_MAXIMUM, 65535));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.MAXIMUM_PACKET_SIZE, 1024 * 1024));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.REASON_STRING, "Connection successful"));
        
        Mqtt5ConnAck connAck = new Mqtt5ConnAck(
            false,
            Mqtt5ReasonCode.SUCCESS,
            properties
        );
        
        byte[] encoded = connAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5ConnAck);
        
        Mqtt5ConnAck decodedConnAck = (Mqtt5ConnAck) decoded;
        assertEquals("Connection successful", decodedConnAck.getProperties().getReasonString());
    }
    
    @Test
    void testAllReasonCodes() {
        Mqtt5ReasonCode[] testCodes = {
            Mqtt5ReasonCode.SUCCESS,
            Mqtt5ReasonCode.UNSUPPORTED_PROTOCOL_VERSION,
            Mqtt5ReasonCode.CLIENT_IDENTIFIER_NOT_VALID,
            Mqtt5ReasonCode.BAD_USER_NAME_OR_PASSWORD,
            Mqtt5ReasonCode.NOT_AUTHORIZED,
            Mqtt5ReasonCode.SERVER_UNAVAILABLE
        };
        
        for (Mqtt5ReasonCode reasonCode : testCodes) {
            Mqtt5Properties properties = new Mqtt5Properties();
            Mqtt5ConnAck connAck = new Mqtt5ConnAck(false, reasonCode, properties);
            
            byte[] encoded = connAck.encode();
            ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
            MqttMessage decoded = Mqtt5Decoder.decode(buffer);
            
            assertNotNull(decoded);
            assertTrue(decoded instanceof Mqtt5ConnAck);
            assertEquals(reasonCode, ((Mqtt5ConnAck) decoded).getReasonCode());
        }
    }
    
    @Test
    void testMessageType() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5ConnAck connAck = new Mqtt5ConnAck(false, Mqtt5ReasonCode.SUCCESS, properties);
        
        assertEquals(MqttMessageType.CONNACK, connAck.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_5_0, connAck.getProtocolVersion());
    }
}
