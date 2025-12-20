package com.dtc.core.network.mqtt.message.unsubscribe;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.Mqtt5Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * MQTT 5.0 UNSUBSCRIBE 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5UnsubscribeTest {
    
    @Test
    void testEncodeDecode() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5Unsubscribe unsubscribe = new Mqtt5Unsubscribe(
            1,
            Arrays.asList("sport/tennis"),
            properties
        );
        
        byte[] encoded = unsubscribe.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Unsubscribe);
        
        Mqtt5Unsubscribe decodedUnsubscribe = (Mqtt5Unsubscribe) decoded;
        assertEquals(1, decodedUnsubscribe.getPacketIdentifier());
        assertEquals(1, decodedUnsubscribe.getTopicFilters().size());
        assertEquals("sport/tennis", decodedUnsubscribe.getTopicFilters().get(0));
    }
    
    @Test
    void testMessageType() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5Unsubscribe unsubscribe = new Mqtt5Unsubscribe(1, Arrays.asList("test"), properties);
        
        assertEquals(MqttMessageType.UNSUBSCRIBE, unsubscribe.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_5_0, unsubscribe.getProtocolVersion());
    }
}
