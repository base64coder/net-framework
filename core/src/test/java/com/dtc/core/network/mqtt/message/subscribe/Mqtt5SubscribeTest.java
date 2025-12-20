package com.dtc.core.network.mqtt.message.subscribe;

import java.util.Arrays;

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
 * MQTT 5.0 SUBSCRIBE 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5SubscribeTest {
    
    @Test
    void testEncodeDecodeWithProperties() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SUBSCRIPTION_IDENTIFIER, 1));
        
        Mqtt5Subscribe subscribe = new Mqtt5Subscribe(
            1,
            Arrays.asList(
                new Mqtt5Subscribe.SubscriptionRequest("sport/tennis", MqttQoS.AT_LEAST_ONCE)
            ),
            properties
        );
        
        byte[] encoded = subscribe.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Subscribe);
        
        Mqtt5Subscribe decodedSubscribe = (Mqtt5Subscribe) decoded;
        assertEquals(1, decodedSubscribe.getPacketIdentifier());
        assertEquals(1, decodedSubscribe.getSubscriptions().size());
    }
    
    @Test
    void testMessageType() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5Subscribe subscribe = new Mqtt5Subscribe(1, Arrays.asList(
            new Mqtt5Subscribe.SubscriptionRequest("test", MqttQoS.AT_LEAST_ONCE)
        ), properties);
        
        assertEquals(MqttMessageType.SUBSCRIBE, subscribe.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_5_0, subscribe.getProtocolVersion());
    }
}
