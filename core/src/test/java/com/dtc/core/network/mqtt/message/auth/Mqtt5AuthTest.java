package com.dtc.core.network.mqtt.message.auth;

import com.dtc.core.network.mqtt.codec.Mqtt5Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5ReasonCode;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT 5.0 AUTH 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5AuthTest {
    
    @Test
    void testEncodeDecode() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.AUTHENTICATION_METHOD, "SCRAM-SHA-256"));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.AUTHENTICATION_DATA, "auth-data".getBytes()));
        
        Mqtt5Auth auth = new Mqtt5Auth(
            Mqtt5ReasonCode.SUCCESS,
            properties
        );
        
        byte[] encoded = auth.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Auth);
        
        Mqtt5Auth decodedAuth = (Mqtt5Auth) decoded;
        assertEquals(Mqtt5ReasonCode.SUCCESS, decodedAuth.getReasonCode());
        assertEquals("SCRAM-SHA-256", decodedAuth.getProperties().getAuthenticationMethod());
    }
    
    @Test
    void testMessageType() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5Auth auth = new Mqtt5Auth(Mqtt5ReasonCode.SUCCESS, properties);
        
        assertEquals(MqttMessageType.AUTH, auth.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_5_0, auth.getProtocolVersion());
    }
}
