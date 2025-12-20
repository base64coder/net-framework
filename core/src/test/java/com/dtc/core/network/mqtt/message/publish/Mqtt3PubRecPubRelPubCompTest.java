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
 * MQTT 3.1/3.1.1 PUBREC, PUBREL, PUBCOMP 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt3PubRecPubRelPubCompTest {
    
    @Test
    void testPubRecEncodeDecode() {
        Mqtt3PubRec pubRec = new Mqtt3PubRec(1);
        
        byte[] encoded = pubRec.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3PubRec);
        assertEquals(1, ((Mqtt3PubRec) decoded).getPacketIdentifier());
    }
    
    @Test
    void testPubRelEncodeDecode() {
        Mqtt3PubRel pubRel = new Mqtt3PubRel(1);
        
        byte[] encoded = pubRel.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3PubRel);
        assertEquals(1, ((Mqtt3PubRel) decoded).getPacketIdentifier());
    }
    
    @Test
    void testPubCompEncodeDecode() {
        Mqtt3PubComp pubComp = new Mqtt3PubComp(1);
        
        byte[] encoded = pubComp.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3PubComp);
        assertEquals(1, ((Mqtt3PubComp) decoded).getPacketIdentifier());
    }
    
    @Test
    void testQoS2Flow() {
        int packetId = 123;
        
        // PUBREC
        Mqtt3PubRec pubRec = new Mqtt3PubRec(packetId);
        assertEquals(MqttMessageType.PUBREC, pubRec.getMessageType());
        assertEquals(0x50, pubRec.getFixedHeaderByte());
        assertEquals(2, pubRec.getRemainingLength());
        
        // PUBREL
        Mqtt3PubRel pubRel = new Mqtt3PubRel(packetId);
        assertEquals(MqttMessageType.PUBREL, pubRel.getMessageType());
        assertEquals(0x62, pubRel.getFixedHeaderByte());
        assertEquals(2, pubRel.getRemainingLength());
        
        // PUBCOMP
        Mqtt3PubComp pubComp = new Mqtt3PubComp(packetId);
        assertEquals(MqttMessageType.PUBCOMP, pubComp.getMessageType());
        assertEquals(0x70, pubComp.getFixedHeaderByte());
        assertEquals(2, pubComp.getRemainingLength());
    }
    
    @Test
    void testProtocolVersion() {
        Mqtt3PubRec pubRec = new Mqtt3PubRec(1);
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, pubRec.getProtocolVersion());
        
        Mqtt3PubRel pubRel = new Mqtt3PubRel(1);
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, pubRel.getProtocolVersion());
        
        Mqtt3PubComp pubComp = new Mqtt3PubComp(1);
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, pubComp.getProtocolVersion());
    }
}
