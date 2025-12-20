package com.dtc.core.network.mqtt.message.publish;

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
 * MQTT 5.0 PUBACK, PUBREC, PUBREL, PUBCOMP 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5PubAckPubRecPubRelPubCompTest {
    
    @Test
    void testPubAckEncodeDecode() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5PubAck pubAck = new Mqtt5PubAck(1, Mqtt5ReasonCode.SUCCESS, properties);
        
        byte[] encoded = pubAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5PubAck);
        assertEquals(1, ((Mqtt5PubAck) decoded).getPacketIdentifier());
        assertEquals(Mqtt5ReasonCode.SUCCESS, ((Mqtt5PubAck) decoded).getReasonCode());
    }
    
    @Test
    void testPubRecEncodeDecode() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5PubRec pubRec = new Mqtt5PubRec(1, Mqtt5ReasonCode.SUCCESS, properties);
        
        byte[] encoded = pubRec.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5PubRec);
        assertEquals(1, ((Mqtt5PubRec) decoded).getPacketIdentifier());
    }
    
    @Test
    void testPubRelEncodeDecode() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5PubRel pubRel = new Mqtt5PubRel(1, Mqtt5ReasonCode.SUCCESS, properties);
        
        byte[] encoded = pubRel.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5PubRel);
        assertEquals(1, ((Mqtt5PubRel) decoded).getPacketIdentifier());
    }
    
    @Test
    void testPubCompEncodeDecode() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5PubComp pubComp = new Mqtt5PubComp(1, Mqtt5ReasonCode.SUCCESS, properties);
        
        byte[] encoded = pubComp.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5PubComp);
        assertEquals(1, ((Mqtt5PubComp) decoded).getPacketIdentifier());
    }
    
    @Test
    void testQoS2FlowWithProperties() {
        int packetId = 123;
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.REASON_STRING, 
            "Processing"));
        
        // PUBREC
        Mqtt5PubRec pubRec = new Mqtt5PubRec(packetId, Mqtt5ReasonCode.SUCCESS, properties);
        assertEquals(MqttMessageType.PUBREC, pubRec.getMessageType());
        
        // PUBREL
        Mqtt5PubRel pubRel = new Mqtt5PubRel(packetId, Mqtt5ReasonCode.SUCCESS, new Mqtt5Properties());
        assertEquals(MqttMessageType.PUBREL, pubRel.getMessageType());
        
        // PUBCOMP
        Mqtt5PubComp pubComp = new Mqtt5PubComp(packetId, Mqtt5ReasonCode.SUCCESS, new Mqtt5Properties());
        assertEquals(MqttMessageType.PUBCOMP, pubComp.getMessageType());
    }
    
    @Test
    void testProtocolVersion() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5PubAck pubAck = new Mqtt5PubAck(1, Mqtt5ReasonCode.SUCCESS, properties);
        assertEquals(MqttProtocolVersion.MQTT_5_0, pubAck.getProtocolVersion());
        
        Mqtt5PubRec pubRec = new Mqtt5PubRec(1, Mqtt5ReasonCode.SUCCESS, properties);
        assertEquals(MqttProtocolVersion.MQTT_5_0, pubRec.getProtocolVersion());
        
        Mqtt5PubRel pubRel = new Mqtt5PubRel(1, Mqtt5ReasonCode.SUCCESS, properties);
        assertEquals(MqttProtocolVersion.MQTT_5_0, pubRel.getProtocolVersion());
        
        Mqtt5PubComp pubComp = new Mqtt5PubComp(1, Mqtt5ReasonCode.SUCCESS, properties);
        assertEquals(MqttProtocolVersion.MQTT_5_0, pubComp.getProtocolVersion());
    }
}
