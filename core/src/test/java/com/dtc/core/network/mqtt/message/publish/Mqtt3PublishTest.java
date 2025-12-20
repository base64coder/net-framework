package com.dtc.core.network.mqtt.message.publish;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * MQTT 3.1/3.1.1 PUBLISH 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt3PublishTest {
    
    @Test
    void testEncodeDecodeQoS0() {
        Mqtt3Publish publish = new Mqtt3Publish(
            "test/topic",
            "Hello MQTT".getBytes(),
            MqttQoS.AT_MOST_ONCE,
            false,
            false,
            0
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Publish);
        
        Mqtt3Publish decodedPublish = (Mqtt3Publish) decoded;
        assertEquals("test/topic", decodedPublish.getTopic());
        assertEquals(MqttQoS.AT_MOST_ONCE, decodedPublish.getQos());
        assertArrayEquals("Hello MQTT".getBytes(), decodedPublish.getPayload());
        assertFalse(decodedPublish.isRetain());
        assertFalse(decodedPublish.isDuplicate());
        assertEquals(0, decodedPublish.getPacketIdentifier());
    }
    
    @Test
    void testEncodeDecodeQoS1() {
        Mqtt3Publish publish = new Mqtt3Publish(
            "sensor/temperature",
            "25.5".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            true,
            false,
            1
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Publish);
        
        Mqtt3Publish decodedPublish = (Mqtt3Publish) decoded;
        assertEquals("sensor/temperature", decodedPublish.getTopic());
        assertEquals(MqttQoS.AT_LEAST_ONCE, decodedPublish.getQos());
        assertTrue(decodedPublish.isRetain());
        assertEquals(1, decodedPublish.getPacketIdentifier());
    }
    
    @Test
    void testEncodeDecodeQoS2() {
        Mqtt3Publish publish = new Mqtt3Publish(
            "important/data",
            "critical data".getBytes(),
            MqttQoS.EXACTLY_ONCE,
            false,
            true,
            123
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Publish);
        
        Mqtt3Publish decodedPublish = (Mqtt3Publish) decoded;
        assertEquals("important/data", decodedPublish.getTopic());
        assertEquals(MqttQoS.EXACTLY_ONCE, decodedPublish.getQos());
        assertTrue(decodedPublish.isDuplicate());
        assertEquals(123, decodedPublish.getPacketIdentifier());
    }
    
    @Test
    void testEncodeDecodeEmptyPayload() {
        Mqtt3Publish publish = new Mqtt3Publish(
            "empty/topic",
            new byte[0],
            MqttQoS.AT_MOST_ONCE,
            false,
            false,
            0
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Publish);
        assertEquals(0, ((Mqtt3Publish) decoded).getPayload().length);
    }
    
    @Test
    void testEncodeDecodeLargePayload() {
        byte[] largePayload = new byte[1024];
        for (int i = 0; i < largePayload.length; i++) {
            largePayload[i] = (byte) (i % 256);
        }
        
        Mqtt3Publish publish = new Mqtt3Publish(
            "large/data",
            largePayload,
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Publish);
        assertArrayEquals(largePayload, ((Mqtt3Publish) decoded).getPayload());
    }
    
    @Test
    void testMessageType() {
        Mqtt3Publish publish = new Mqtt3Publish(
            "test",
            "data".getBytes(),
            MqttQoS.AT_MOST_ONCE,
            false,
            false,
            0
        );
        
        assertEquals(MqttMessageType.PUBLISH, publish.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, publish.getProtocolVersion());
    }
    
    @Test
    void testFixedHeaderFlags() {
        // QoS 0, no flags
        Mqtt3Publish publish1 = new Mqtt3Publish(
            "test", "data".getBytes(), MqttQoS.AT_MOST_ONCE, false, false, 0);
        assertEquals(0x30, publish1.getFixedHeaderByte());
        
        // QoS 1, retain
        Mqtt3Publish publish2 = new Mqtt3Publish(
            "test", "data".getBytes(), MqttQoS.AT_LEAST_ONCE, true, false, 1);
        assertEquals(0x33, publish2.getFixedHeaderByte()); // 0x30 | 0x02 (QoS 1) | 0x01 (retain)
        
        // QoS 2, duplicate
        Mqtt3Publish publish3 = new Mqtt3Publish(
            "test", "data".getBytes(), MqttQoS.EXACTLY_ONCE, false, true, 2);
        assertEquals(0x3C, publish3.getFixedHeaderByte()); // 0x30 | 0x04 (QoS 2) | 0x08 (duplicate)
    }
    
    @Test
    void testRemainingLength() {
        Mqtt3Publish publish = new Mqtt3Publish(
            "test/topic",
            "payload".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1
        );
        
        int remainingLength = publish.getRemainingLength();
        assertTrue(remainingLength > 0);
        // Topic (2 + 10) + Packet ID (2) + Payload (7) = 21
        assertTrue(remainingLength >= 21);
    }
}
