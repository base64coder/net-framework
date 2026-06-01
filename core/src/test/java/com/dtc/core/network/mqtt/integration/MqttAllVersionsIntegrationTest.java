package com.dtc.core.network.mqtt.integration;

import com.dtc.core.network.mqtt.codec.MqttDecoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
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
import com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt5Subscribe;
import com.dtc.core.network.mqtt.auth.AllowAllMqttAuthorizer;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 所有 MQTT 版本完整集成测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttAllVersionsIntegrationTest {
    
    private MqttSubscriptionManager subscriptionManager;
    
    @BeforeEach
    void setUp() {
        subscriptionManager = new MqttSubscriptionManager(new AllowAllMqttAuthorizer());
    }
    
    @Test
    void testMqtt31FullFlow() {
        // 1. CONNECT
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
        assertTrue(decoded instanceof Mqtt3Connect);
        assertEquals(MqttProtocolVersion.MQTT_3_1, decoded.getProtocolVersion());
        
        // 2. CONNACK
        Mqtt3ConnAck connAck = new Mqtt3ConnAck(
            MqttProtocolVersion.MQTT_3_1,
            false,
            MqttConnAckReturnCode.ACCEPTED
        );
        assertNotNull(connAck);
        
        // 3. SUBSCRIBE
        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(1, Arrays.asList(
            new Mqtt3Subscribe.SubscriptionRequest("test/topic", MqttQoS.AT_LEAST_ONCE)));
        subscriptionManager.subscribe("client-31", "test/topic", MqttQoS.AT_LEAST_ONCE);
        
        // 4. PUBLISH
        Mqtt3Publish publish = new Mqtt3Publish(
            "test/topic",
            "Hello MQTT 3.1".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1
        );
        
        var subscriptions = subscriptionManager.findSubscriptions("test/topic");
        assertEquals(1, subscriptions.size());
    }
    
    @Test
    void testMqtt311FullFlow() {
        // 1. CONNECT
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
        assertTrue(decoded instanceof Mqtt3Connect);
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, decoded.getProtocolVersion());
        
        // 2. SUBSCRIBE
        subscriptionManager.subscribe("client-311", "sport/tennis", MqttQoS.EXACTLY_ONCE);
        
        // 3. PUBLISH (QoS 2)
        Mqtt3Publish publish = new Mqtt3Publish(
            "sport/tennis",
            "Match result".getBytes(),
            MqttQoS.EXACTLY_ONCE,
            false,
            false,
            123
        );
        
        var subscriptions = subscriptionManager.findSubscriptions("sport/tennis");
        assertEquals(1, subscriptions.size());
    }
    
    @Test
    void testMqtt50FullFlow() {
        // 1. CONNECT with Properties
        Mqtt5Properties connectProps = new Mqtt5Properties();
        connectProps.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600));
        connectProps.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.RECEIVE_MAXIMUM, 65535));
        
        Mqtt5Connect connect = new Mqtt5Connect(
            "client-50",
            60,
            true,
            null,
            null,
            null,
            connectProps
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = MqttDecoder.decode(buffer);
        assertTrue(decoded instanceof Mqtt5Connect);
        assertEquals(MqttProtocolVersion.MQTT_5_0, decoded.getProtocolVersion());
        
        // 2. CONNACK with Properties
        Mqtt5Properties connAckProps = new Mqtt5Properties();
        connAckProps.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.MAXIMUM_PACKET_SIZE, 1024 * 1024));
        
        Mqtt5ConnAck connAck = new Mqtt5ConnAck(false, Mqtt5ReasonCode.SUCCESS, connAckProps);
        assertEquals(Mqtt5ReasonCode.SUCCESS, connAck.getReasonCode());
        
        // 3. SUBSCRIBE with Properties
        Mqtt5Properties subscribeProps = new Mqtt5Properties();
        Mqtt5Subscribe subscribe = new Mqtt5Subscribe(1, Arrays.asList(
            new Mqtt5Subscribe.SubscriptionRequest("sensor/data", MqttQoS.AT_LEAST_ONCE)),
            subscribeProps);
        
        subscriptionManager.subscribe("client-50", "sensor/data", MqttQoS.AT_LEAST_ONCE);
        
        // 4. PUBLISH with Properties
        Mqtt5Properties publishProps = new Mqtt5Properties();
        publishProps.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.CONTENT_TYPE, "application/json"));
        
        Mqtt5Publish publish = new Mqtt5Publish(
            "sensor/data",
            "{\"temperature\":25.5}".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1,
            publishProps
        );
        
        var subscriptions = subscriptionManager.findSubscriptions("sensor/data");
        assertEquals(1, subscriptions.size());
    }
    
    @Test
    void testCrossVersionCompatibility() {
        // MQTT 3.1.1 客户端订阅
        subscriptionManager.subscribe("client-311", "shared/topic", MqttQoS.AT_LEAST_ONCE);
        
        // MQTT 5.0 客户端订阅
        subscriptionManager.subscribe("client-50", "shared/topic", MqttQoS.AT_LEAST_ONCE);
        
        // MQTT 3.1.1 发布
        Mqtt3Publish publish311 = new Mqtt3Publish(
            "shared/topic",
            "From 3.1.1".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1
        );
        
        // MQTT 5.0 发布
        Mqtt5Properties props = new Mqtt5Properties();
        Mqtt5Publish publish50 = new Mqtt5Publish(
            "shared/topic",
            "From 5.0".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1,
            props
        );
        
        // 两个客户端都应该收到消息
        var subscriptions = subscriptionManager.findSubscriptions("shared/topic");
        assertEquals(2, subscriptions.size());
    }
}
