package com.dtc.core.network.mqtt.codec;

import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.connect.Mqtt5Connect;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.connack.Mqtt5ConnAck;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5ReasonCode;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.message.publish.Mqtt5Publish;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 统一 MQTT 解码器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttDecoderTest {
    
    @Test
    void testDecodeMqtt31Connect() {
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1,
            "client-31",
            60,
            true,
            null,
            null,
            null
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = MqttDecoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Connect);
        assertEquals(MqttProtocolVersion.MQTT_3_1, decoded.getProtocolVersion());
    }
    
    @Test
    void testDecodeMqtt311Connect() {
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "client-311",
            60,
            true,
            null,
            null,
            null
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = MqttDecoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Connect);
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, decoded.getProtocolVersion());
    }
    
    @Test
    void testDecodeMqtt50Connect() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5Connect connect = new Mqtt5Connect(
            "client-50",
            60,
            true,
            null,
            null,
            null,
            properties
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = MqttDecoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Connect);
        assertEquals(MqttProtocolVersion.MQTT_5_0, decoded.getProtocolVersion());
    }
    
    @Test
    void testDecodeMqtt3Publish() {
        Mqtt3Publish publish = new Mqtt3Publish(
            "test/topic",
            "data".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = MqttDecoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Publish);
    }
    
    @Test
    void testDecodeMqtt5Publish() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5Publish publish = new Mqtt5Publish(
            "test/topic",
            "data".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1,
            properties
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = MqttDecoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Publish);
    }
    
    @Test
    void testProtocolVersionDetection() {
        // MQTT 3.1
        Mqtt3Connect connect31 = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1, "test", 60, true, null, null, null);
        byte[] encoded31 = connect31.encode();
        ByteBuf buffer31 = Unpooled.wrappedBuffer(encoded31);
        MqttMessage decoded31 = MqttDecoder.decode(buffer31);
        assertEquals(MqttProtocolVersion.MQTT_3_1, decoded31.getProtocolVersion());
        
        // MQTT 3.1.1
        Mqtt3Connect connect311 = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1, "test", 60, true, null, null, null);
        byte[] encoded311 = connect311.encode();
        ByteBuf buffer311 = Unpooled.wrappedBuffer(encoded311);
        MqttMessage decoded311 = MqttDecoder.decode(buffer311);
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, decoded311.getProtocolVersion());
        
        // MQTT 5.0
        Mqtt5Properties props = new Mqtt5Properties();
        Mqtt5Connect connect50 = new Mqtt5Connect("test", 60, true, null, null, null, props);
        byte[] encoded50 = connect50.encode();
        ByteBuf buffer50 = Unpooled.wrappedBuffer(encoded50);
        MqttMessage decoded50 = MqttDecoder.decode(buffer50);
        assertEquals(MqttProtocolVersion.MQTT_5_0, decoded50.getProtocolVersion());
    }
}
