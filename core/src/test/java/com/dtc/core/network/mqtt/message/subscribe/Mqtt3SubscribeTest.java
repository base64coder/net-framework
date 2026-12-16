package com.dtc.core.network.mqtt.message.subscribe;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
 * MQTT 3.1/3.1.1 SUBSCRIBE 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt3SubscribeTest {
    
    @Test
    void testEncodeDecodeSingleSubscription() {
        List<Mqtt3Subscribe.SubscriptionRequest> subscriptions = Arrays.asList(
            new Mqtt3Subscribe.SubscriptionRequest("sport/tennis", MqttQoS.AT_LEAST_ONCE)
        );
        
        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(1, subscriptions);
        
        byte[] encoded = subscribe.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Subscribe);
        
        Mqtt3Subscribe decodedSubscribe = (Mqtt3Subscribe) decoded;
        assertEquals(1, decodedSubscribe.getPacketIdentifier());
        assertEquals(1, decodedSubscribe.getSubscriptions().size());
        assertEquals("sport/tennis", decodedSubscribe.getSubscriptions().get(0).getTopicFilter());
        assertEquals(MqttQoS.AT_LEAST_ONCE, decodedSubscribe.getSubscriptions().get(0).getRequestedQos());
    }
    
    @Test
    void testEncodeDecodeMultipleSubscriptions() {
        List<Mqtt3Subscribe.SubscriptionRequest> subscriptions = Arrays.asList(
            new Mqtt3Subscribe.SubscriptionRequest("sport/tennis", MqttQoS.AT_LEAST_ONCE),
            new Mqtt3Subscribe.SubscriptionRequest("sport/football", MqttQoS.EXACTLY_ONCE),
            new Mqtt3Subscribe.SubscriptionRequest("sport/+", MqttQoS.AT_MOST_ONCE)
        );
        
        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(2, subscriptions);
        
        byte[] encoded = subscribe.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Subscribe);
        
        Mqtt3Subscribe decodedSubscribe = (Mqtt3Subscribe) decoded;
        assertEquals(2, decodedSubscribe.getPacketIdentifier());
        assertEquals(3, decodedSubscribe.getSubscriptions().size());
    }
    
    @Test
    void testAllQoSLevels() {
        for (MqttQoS qos : java.util.List.of(
                MqttQoS.AT_MOST_ONCE, MqttQoS.AT_LEAST_ONCE, MqttQoS.EXACTLY_ONCE)) {
            List<Mqtt3Subscribe.SubscriptionRequest> subscriptions = Arrays.asList(
                new Mqtt3Subscribe.SubscriptionRequest("test/topic", qos)
            );
            
            Mqtt3Subscribe subscribe = new Mqtt3Subscribe(1, subscriptions);
            
            byte[] encoded = subscribe.encode();
            ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
            MqttMessage decoded = Mqtt3Decoder.decode(buffer);
            
            assertNotNull(decoded);
            assertTrue(decoded instanceof Mqtt3Subscribe);
            assertEquals(qos, ((Mqtt3Subscribe) decoded).getSubscriptions().get(0).getRequestedQos());
        }
    }
    
    @Test
    void testMessageType() {
        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(1, Collections.emptyList());
        
        assertEquals(MqttMessageType.SUBSCRIBE, subscribe.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, subscribe.getProtocolVersion());
    }
    
    @Test
    void testFixedHeader() {
        List<Mqtt3Subscribe.SubscriptionRequest> subscriptions = Arrays.asList(
            new Mqtt3Subscribe.SubscriptionRequest("test", MqttQoS.AT_LEAST_ONCE)
        );
        
        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(1, subscriptions);
        
        assertEquals((byte) 0x82, subscribe.getFixedHeaderByte()); // SUBSCRIBE with QoS 1
        assertTrue(subscribe.getRemainingLength() > 0);
    }
    
    @Test
    void testImmutableSubscriptions() {
        List<Mqtt3Subscribe.SubscriptionRequest> original = Arrays.asList(
            new Mqtt3Subscribe.SubscriptionRequest("test", MqttQoS.AT_LEAST_ONCE)
        );
        
        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(1, original);
        List<Mqtt3Subscribe.SubscriptionRequest> returned = subscribe.getSubscriptions();
        
        // 返回的列表应该是不可变的
        assertThrows(UnsupportedOperationException.class, () -> {
            returned.add(new Mqtt3Subscribe.SubscriptionRequest("new", MqttQoS.AT_MOST_ONCE));
        });
    }
}
