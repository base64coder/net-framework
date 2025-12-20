package com.dtc.core.network.mqtt.message.publish;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * MQTT 5.0 PUBLISH 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5PublishTest {
    
    @Test
    void testEncodeDecodeQoS0() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5Publish publish = new Mqtt5Publish(
            "test/topic",
            "Hello MQTT 5.0".getBytes(),
            MqttQoS.AT_MOST_ONCE,
            false,
            false,
            0,
            properties
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Publish);
        
        Mqtt5Publish decodedPublish = (Mqtt5Publish) decoded;
        assertEquals("test/topic", decodedPublish.getTopic());
        assertEquals(MqttQoS.AT_MOST_ONCE, decodedPublish.getQos());
        assertArrayEquals("Hello MQTT 5.0".getBytes(), decodedPublish.getPayload());
    }
    
    @Test
    void testEncodeDecodeWithProperties() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.CONTENT_TYPE, "application/json"));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.MESSAGE_EXPIRY_INTERVAL, 3600));
        
        Mqtt5Publish publish = new Mqtt5Publish(
            "sensor/data",
            "{\"value\":25.5}".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            true,
            false,
            1,
            properties
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Publish);
        
        Mqtt5Publish decodedPublish = (Mqtt5Publish) decoded;
        assertEquals("application/json", 
            decodedPublish.getProperties().getProperty(
                Mqtt5Property.PropertyIdentifier.CONTENT_TYPE).getStringValue());
    }
    
    @Test
    void testEncodeDecodeQoS2() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5Publish publish = new Mqtt5Publish(
            "important/data",
            "critical".getBytes(),
            MqttQoS.EXACTLY_ONCE,
            false,
            true,
            123,
            properties
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Publish);
        
        Mqtt5Publish decodedPublish = (Mqtt5Publish) decoded;
        assertEquals(MqttQoS.EXACTLY_ONCE, decodedPublish.getQos());
        assertTrue(decodedPublish.isDuplicate());
        assertEquals(123, decodedPublish.getPacketIdentifier());
    }
    
    @Test
    void testMessageType() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5Publish publish = new Mqtt5Publish(
            "test", "data".getBytes(), MqttQoS.AT_MOST_ONCE, false, false, 0, properties);
        
        assertEquals(MqttMessageType.PUBLISH, publish.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_5_0, publish.getProtocolVersion());
    }
}
