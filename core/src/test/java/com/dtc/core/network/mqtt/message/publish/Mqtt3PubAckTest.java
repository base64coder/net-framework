package com.dtc.core.network.mqtt.message.publish;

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
 * MQTT 3.1/3.1.1 PUBACK 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt3PubAckTest {
    
    @Test
    void testEncodeDecode() {
        Mqtt3PubAck pubAck = new Mqtt3PubAck(1);
        
        byte[] encoded = pubAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3PubAck);
        assertEquals(1, ((Mqtt3PubAck) decoded).getPacketIdentifier());
    }
    
    @Test
    void testEncodeDecodeMultiplePacketIds() {
        for (int packetId = 1; packetId <= 65535; packetId += 1000) {
            Mqtt3PubAck pubAck = new Mqtt3PubAck(packetId);
            
            byte[] encoded = pubAck.encode();
            ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
            MqttMessage decoded = Mqtt3Decoder.decode(buffer);
            
            assertNotNull(decoded);
            assertTrue(decoded instanceof Mqtt3PubAck);
            assertEquals(packetId, ((Mqtt3PubAck) decoded).getPacketIdentifier());
        }
    }
    
    @Test
    void testMessageType() {
        Mqtt3PubAck pubAck = new Mqtt3PubAck(1);
        
        assertEquals(MqttMessageType.PUBACK, pubAck.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, pubAck.getProtocolVersion());
    }
    
    @Test
    void testFixedHeader() {
        Mqtt3PubAck pubAck = new Mqtt3PubAck(1);
        
        assertEquals(0x40, pubAck.getFixedHeaderByte());
        assertEquals(2, pubAck.getRemainingLength());
    }
}
