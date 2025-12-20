package com.dtc.core.network.mqtt.message.disconnect;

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
 * MQTT 5.0 DISCONNECT 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5DisconnectTest {
    
    @Test
    void testEncodeDecode() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5Disconnect disconnect = new Mqtt5Disconnect(
            Mqtt5ReasonCode.NORMAL_DISCONNECTION,
            properties
        );
        
        byte[] encoded = disconnect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Disconnect);
        
        Mqtt5Disconnect decodedDisconnect = (Mqtt5Disconnect) decoded;
        assertEquals(Mqtt5ReasonCode.NORMAL_DISCONNECTION, decodedDisconnect.getReasonCode());
    }
    
    @Test
    void testEncodeDecodeWithReasonString() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.REASON_STRING, "Client shutdown"));
        
        Mqtt5Disconnect disconnect = new Mqtt5Disconnect(
            Mqtt5ReasonCode.NORMAL_DISCONNECTION,
            properties
        );
        
        byte[] encoded = disconnect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Disconnect);
        assertEquals("Client shutdown", ((Mqtt5Disconnect) decoded).getProperties().getReasonString());
    }
    
    @Test
    void testMessageType() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5Disconnect disconnect = new Mqtt5Disconnect(Mqtt5ReasonCode.NORMAL_DISCONNECTION, properties);
        
        assertEquals(MqttMessageType.DISCONNECT, disconnect.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_5_0, disconnect.getProtocolVersion());
    }
}
