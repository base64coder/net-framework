package com.dtc.core.network.mqtt.message.unsubscribe;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * MQTT 3.1/3.1.1 UNSUBSCRIBE 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt3UnsubscribeTest {
    
    @Test
    void testEncodeDecodeSingleTopic() {
        Mqtt3Unsubscribe unsubscribe = new Mqtt3Unsubscribe(1, Arrays.asList("sport/tennis"));
        
        byte[] encoded = unsubscribe.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Unsubscribe);
        
        Mqtt3Unsubscribe decodedUnsubscribe = (Mqtt3Unsubscribe) decoded;
        assertEquals(1, decodedUnsubscribe.getPacketIdentifier());
        assertEquals(1, decodedUnsubscribe.getTopicFilters().size());
        assertEquals("sport/tennis", decodedUnsubscribe.getTopicFilters().get(0));
    }
    
    @Test
    void testEncodeDecodeMultipleTopics() {
        Mqtt3Unsubscribe unsubscribe = new Mqtt3Unsubscribe(2, Arrays.asList(
            "sport/tennis",
            "sport/football",
            "sport/#"
        ));
        
        byte[] encoded = unsubscribe.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Unsubscribe);
        
        Mqtt3Unsubscribe decodedUnsubscribe = (Mqtt3Unsubscribe) decoded;
        assertEquals(2, decodedUnsubscribe.getPacketIdentifier());
        assertEquals(3, decodedUnsubscribe.getTopicFilters().size());
    }
    
    @Test
    void testMessageType() {
        Mqtt3Unsubscribe unsubscribe = new Mqtt3Unsubscribe(1, Collections.emptyList());
        
        assertEquals(MqttMessageType.UNSUBSCRIBE, unsubscribe.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, unsubscribe.getProtocolVersion());
    }
    
    @Test
    void testFixedHeader() {
        Mqtt3Unsubscribe unsubscribe = new Mqtt3Unsubscribe(1, Arrays.asList("test"));
        
        assertEquals((byte) 0xA2, unsubscribe.getFixedHeaderByte()); // UNSUBSCRIBE with QoS 1
        assertTrue(unsubscribe.getRemainingLength() > 0);
    }
    
    @Test
    void testImmutableTopicFilters() {
        Mqtt3Unsubscribe unsubscribe = new Mqtt3Unsubscribe(1, Arrays.asList("test"));
        
        // 返回的列表应该是不可变的
        assertThrows(UnsupportedOperationException.class, () -> {
            unsubscribe.getTopicFilters().add("new");
        });
    }
}
