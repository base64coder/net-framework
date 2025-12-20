package com.dtc.core.network.mqtt.message.disconnect;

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
 * MQTT 3.1/3.1.1 DISCONNECT 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt3DisconnectTest {
    
    @Test
    void testEncodeDecode() {
        Mqtt3Disconnect disconnect = new Mqtt3Disconnect();
        
        byte[] encoded = disconnect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Disconnect);
    }
    
    @Test
    void testMessageType() {
        Mqtt3Disconnect disconnect = new Mqtt3Disconnect();
        
        assertEquals(MqttMessageType.DISCONNECT, disconnect.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, disconnect.getProtocolVersion());
    }
    
    @Test
    void testFixedHeader() {
        Mqtt3Disconnect disconnect = new Mqtt3Disconnect();
        
        assertEquals((byte) 0xE0, disconnect.getFixedHeaderByte());
        assertEquals(0, disconnect.getRemainingLength());
    }
    
    @Test
    void testEncoding() {
        Mqtt3Disconnect disconnect = new Mqtt3Disconnect();
        byte[] encoded = disconnect.encode();
        
        assertEquals(2, encoded.length);
        assertEquals((byte) 0xE0, encoded[0]);
        assertEquals(0x00, encoded[1]);
    }
}
