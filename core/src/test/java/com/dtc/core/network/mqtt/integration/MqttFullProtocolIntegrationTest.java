package com.dtc.core.network.mqtt.integration;

import com.dtc.core.network.mqtt.codec.MqttDecoder;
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
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubAck;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubAck;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubRec;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubRel;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubComp;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubRec;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubRel;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubComp;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt5Subscribe;
import com.dtc.core.network.mqtt.message.suback.Mqtt3SubAck;
import com.dtc.core.network.mqtt.message.suback.Mqtt5SubAck;
import com.dtc.core.network.mqtt.message.unsubscribe.Mqtt3Unsubscribe;
import com.dtc.core.network.mqtt.message.unsubscribe.Mqtt5Unsubscribe;
import com.dtc.core.network.mqtt.message.unsuback.Mqtt3UnsubAck;
import com.dtc.core.network.mqtt.message.unsuback.Mqtt5UnsubAck;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingReq;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingResp;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt3Disconnect;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt5Disconnect;
import com.dtc.core.network.mqtt.message.auth.Mqtt5Auth;
import com.dtc.core.network.mqtt.auth.AllowAllMqttAuthorizer;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 完整 MQTT 协议集成测试（涵盖所有版本和消息类型）
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttFullProtocolIntegrationTest {
    
    private MqttSubscriptionManager subscriptionManager;
    
    @BeforeEach
    void setUp() {
        subscriptionManager = new MqttSubscriptionManager(new AllowAllMqttAuthorizer());
    }
    
    @Test
    void testAllMqtt31MessageTypes() {
        // CONNECT
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1, "client", 60, true, null, null, null);
        assertRoundTrip(connect, Mqtt3Connect.class);
        
        // CONNACK
        Mqtt3ConnAck connAck = new Mqtt3ConnAck(
            MqttProtocolVersion.MQTT_3_1, false, MqttConnAckReturnCode.ACCEPTED);
        assertRoundTrip(connAck, Mqtt3ConnAck.class);
        
        // PUBLISH
        Mqtt3Publish publish = new Mqtt3Publish(
            "topic", "data".getBytes(), MqttQoS.AT_LEAST_ONCE, false, false, 1);
        assertRoundTrip(publish, Mqtt3Publish.class);
        
        // PUBACK
        Mqtt3PubAck pubAck = new Mqtt3PubAck(1);
        assertRoundTrip(pubAck, Mqtt3PubAck.class);
        
        // PUBREC
        Mqtt3PubRec pubRec = new Mqtt3PubRec(1);
        assertRoundTrip(pubRec, Mqtt3PubRec.class);
        
        // PUBREL
        Mqtt3PubRel pubRel = new Mqtt3PubRel(1);
        assertRoundTrip(pubRel, Mqtt3PubRel.class);
        
        // PUBCOMP
        Mqtt3PubComp pubComp = new Mqtt3PubComp(1);
        assertRoundTrip(pubComp, Mqtt3PubComp.class);
        
        // SUBSCRIBE
        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(1, Arrays.asList(
            new Mqtt3Subscribe.SubscriptionRequest("topic", MqttQoS.AT_LEAST_ONCE)));
        assertRoundTrip(subscribe, Mqtt3Subscribe.class);
        
        // SUBACK
        Mqtt3SubAck subAck = new Mqtt3SubAck(1, Arrays.asList(MqttQoS.AT_LEAST_ONCE));
        assertRoundTrip(subAck, Mqtt3SubAck.class);
        
        // UNSUBSCRIBE
        Mqtt3Unsubscribe unsubscribe = new Mqtt3Unsubscribe(1, Arrays.asList("topic"));
        assertRoundTrip(unsubscribe, Mqtt3Unsubscribe.class);
        
        // UNSUBACK
        Mqtt3UnsubAck unsubAck = new Mqtt3UnsubAck(1);
        assertRoundTrip(unsubAck, Mqtt3UnsubAck.class);
        
        // PINGREQ
        Mqtt3PingReq pingReq = new Mqtt3PingReq();
        assertRoundTrip(pingReq, Mqtt3PingReq.class);
        
        // PINGRESP
        Mqtt3PingResp pingResp = new Mqtt3PingResp();
        assertRoundTrip(pingResp, Mqtt3PingResp.class);
        
        // DISCONNECT
        Mqtt3Disconnect disconnect = new Mqtt3Disconnect();
        assertRoundTrip(disconnect, Mqtt3Disconnect.class);
    }
    
    @Test
    void testAllMqtt50MessageTypes() {
        Mqtt5Properties props = new Mqtt5Properties();
        
        // CONNECT
        Mqtt5Connect connect = new Mqtt5Connect("client", 60, true, null, null, null, props);
        assertRoundTrip(connect, Mqtt5Connect.class);
        
        // CONNACK
        Mqtt5ConnAck connAck = new Mqtt5ConnAck(false, Mqtt5ReasonCode.SUCCESS, props);
        assertRoundTrip(connAck, Mqtt5ConnAck.class);
        
        // PUBLISH
        Mqtt5Publish publish = new Mqtt5Publish(
            "topic", "data".getBytes(), MqttQoS.AT_LEAST_ONCE, false, false, 1, props);
        assertRoundTrip(publish, Mqtt5Publish.class);
        
        // PUBACK
        Mqtt5PubAck pubAck = new Mqtt5PubAck(1, Mqtt5ReasonCode.SUCCESS, props);
        assertRoundTrip(pubAck, Mqtt5PubAck.class);
        
        // PUBREC
        Mqtt5PubRec pubRec = new Mqtt5PubRec(1, Mqtt5ReasonCode.SUCCESS, props);
        assertRoundTrip(pubRec, Mqtt5PubRec.class);
        
        // PUBREL
        Mqtt5PubRel pubRel = new Mqtt5PubRel(1, Mqtt5ReasonCode.SUCCESS, props);
        assertRoundTrip(pubRel, Mqtt5PubRel.class);
        
        // PUBCOMP
        Mqtt5PubComp pubComp = new Mqtt5PubComp(1, Mqtt5ReasonCode.SUCCESS, props);
        assertRoundTrip(pubComp, Mqtt5PubComp.class);
        
        // SUBSCRIBE
        Mqtt5Subscribe subscribe = new Mqtt5Subscribe(1, Arrays.asList(
            new Mqtt5Subscribe.SubscriptionRequest("topic", MqttQoS.AT_LEAST_ONCE)), props);
        assertRoundTrip(subscribe, Mqtt5Subscribe.class);
        
        // SUBACK
        Mqtt5SubAck subAck = new Mqtt5SubAck(1, Arrays.asList(Mqtt5ReasonCode.GRANTED_QOS_1), props);
        assertRoundTrip(subAck, Mqtt5SubAck.class);
        
        // UNSUBSCRIBE
        Mqtt5Unsubscribe unsubscribe = new Mqtt5Unsubscribe(1, Arrays.asList("topic"), props);
        assertRoundTrip(unsubscribe, Mqtt5Unsubscribe.class);
        
        // UNSUBACK
        Mqtt5UnsubAck unsubAck = new Mqtt5UnsubAck(1, Arrays.asList(Mqtt5ReasonCode.SUCCESS), props);
        assertRoundTrip(unsubAck, Mqtt5UnsubAck.class);
        
        // DISCONNECT
        Mqtt5Disconnect disconnect = new Mqtt5Disconnect(Mqtt5ReasonCode.NORMAL_DISCONNECTION, props);
        assertRoundTrip(disconnect, Mqtt5Disconnect.class);
        
        // AUTH
        Mqtt5Auth auth = new Mqtt5Auth(Mqtt5ReasonCode.SUCCESS, props);
        assertRoundTrip(auth, Mqtt5Auth.class);
    }
    
    @Test
    void testCrossVersionCompatibility() {
        // 测试不同版本的客户端可以同时工作
        subscriptionManager.subscribe("client-31", "sport/tennis", MqttQoS.AT_LEAST_ONCE);
        subscriptionManager.subscribe("client-50", "sport/tennis", MqttQoS.AT_LEAST_ONCE);
        
        // MQTT 3.1.1 发布
        Mqtt3Publish publish31 = new Mqtt3Publish(
            "sport/tennis", "data".getBytes(), MqttQoS.AT_LEAST_ONCE, false, false, 1);
        byte[] encoded31 = publish31.encode();
        MqttMessage decoded31 = MqttDecoder.decode(Unpooled.wrappedBuffer(encoded31));
        assertTrue(decoded31 instanceof Mqtt3Publish);
        
        // MQTT 5.0 发布
        Mqtt5Properties props = new Mqtt5Properties();
        Mqtt5Publish publish50 = new Mqtt5Publish(
            "sport/tennis", "data".getBytes(), MqttQoS.AT_LEAST_ONCE, false, false, 1, props);
        byte[] encoded50 = publish50.encode();
        MqttMessage decoded50 = MqttDecoder.decode(Unpooled.wrappedBuffer(encoded50));
        assertTrue(decoded50 instanceof Mqtt5Publish);
        
        // 两个客户端都应该收到消息
        var subscriptions = subscriptionManager.findSubscriptions("sport/tennis");
        assertEquals(2, subscriptions.size());
    }
    
    private <T extends MqttMessage> void assertRoundTrip(T message, Class<T> expectedClass) {
        byte[] encoded = message.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = MqttDecoder.decode(buffer);
        
        assertNotNull(decoded, "Decoded message should not be null");
        assertTrue(expectedClass.isInstance(decoded), 
            "Decoded message should be instance of " + expectedClass.getSimpleName());
        assertEquals(message.getMessageType(), decoded.getMessageType());
        if (message instanceof com.dtc.core.network.mqtt.message.connect.Mqtt3Connect
                || message instanceof com.dtc.core.network.mqtt.message.connect.Mqtt5Connect) {
            assertEquals(message.getProtocolVersion(), decoded.getProtocolVersion());
        }
    }
}
