package com.dtc.core.network.mqtt.integration;

import com.dtc.core.network.mqtt.codec.Mqtt5Decoder;
import com.dtc.core.network.mqtt.codec.MqttDecoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connect.Mqtt5Connect;
import com.dtc.core.network.mqtt.message.connack.Mqtt5ConnAck;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt5Disconnect;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5ReasonCode;
import com.dtc.core.network.mqtt.message.publish.Mqtt5Publish;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubAck;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubRec;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubRel;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubComp;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt5Subscribe;
import com.dtc.core.network.mqtt.message.suback.Mqtt5SubAck;
import com.dtc.core.network.mqtt.message.unsubscribe.Mqtt5Unsubscribe;
import com.dtc.core.network.mqtt.message.unsuback.Mqtt5UnsubAck;
import com.dtc.core.network.mqtt.auth.AllowAllMqttAuthorizer;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT 5.0 协议集成测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5ProtocolIntegrationTest {
    
    private MqttSubscriptionManager subscriptionManager;
    
    @BeforeEach
    void setUp() {
        subscriptionManager = new MqttSubscriptionManager(new AllowAllMqttAuthorizer());
    }
    
    @Test
    void testConnectFlow() {
        // 1. 客户端发送 CONNECT
        Mqtt5Properties connectProps = new Mqtt5Properties();
        connectProps.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600));
        
        Mqtt5Connect connect = new Mqtt5Connect(
            "test-client-5.0",
            60,
            true,
            null,
            null,
            null,
            connectProps
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 2. 服务器解码 CONNECT
        MqttMessage decoded = MqttDecoder.decode(buffer);
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Connect);
        
        Mqtt5Connect decodedConnect = (Mqtt5Connect) decoded;
        assertEquals("test-client-5.0", decodedConnect.getClientIdentifier());
        assertEquals(Integer.valueOf(3600), decodedConnect.getProperties().getSessionExpiryInterval());
        
        // 3. 服务器发送 CONNACK
        Mqtt5Properties connAckProps = new Mqtt5Properties();
        connAckProps.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.RECEIVE_MAXIMUM, 65535));
        
        Mqtt5ConnAck connAck = new Mqtt5ConnAck(
            false,
            Mqtt5ReasonCode.SUCCESS,
            connAckProps
        );
        
        byte[] connAckEncoded = connAck.encode();
        ByteBuf connAckBuffer = Unpooled.wrappedBuffer(connAckEncoded);
        
        // 4. 客户端解码 CONNACK
        MqttMessage decodedConnAck = MqttDecoder.decode(connAckBuffer);
        assertNotNull(decodedConnAck);
        assertTrue(decodedConnAck instanceof Mqtt5ConnAck);
        assertEquals(Mqtt5ReasonCode.SUCCESS, ((Mqtt5ConnAck) decodedConnAck).getReasonCode());
    }
    
    @Test
    void testPublishSubscribeFlow() {
        // 1. 客户端订阅
        subscriptionManager.subscribe("client1", "sport/tennis", MqttQoS.AT_LEAST_ONCE);
        
        // 2. 客户端发布消息
        Mqtt5Properties publishProps = new Mqtt5Properties();
        publishProps.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.CONTENT_TYPE, "application/json"));
        
        Mqtt5Publish publish = new Mqtt5Publish(
            "sport/tennis",
            "{\"score\":\"15-0\"}".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1,
            publishProps
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 3. 服务器解码 PUBLISH
        MqttMessage decoded = MqttDecoder.decode(buffer);
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Publish);
        
        Mqtt5Publish decodedPublish = (Mqtt5Publish) decoded;
        assertEquals("sport/tennis", decodedPublish.getTopic());
        
        // 4. 服务器查找订阅者
        var subscriptions = subscriptionManager.findSubscriptions("sport/tennis");
        assertEquals(1, subscriptions.size());
        
        // 5. 服务器发送 PUBACK
        Mqtt5Properties pubAckProps = new Mqtt5Properties();
        Mqtt5PubAck pubAck = new Mqtt5PubAck(1, Mqtt5ReasonCode.SUCCESS, pubAckProps);
        
        byte[] pubAckEncoded = pubAck.encode();
        ByteBuf pubAckBuffer = Unpooled.wrappedBuffer(pubAckEncoded);
        
        // 6. 客户端解码 PUBACK
        MqttMessage decodedPubAck = MqttDecoder.decode(pubAckBuffer);
        assertNotNull(decodedPubAck);
        assertTrue(decodedPubAck instanceof Mqtt5PubAck);
        assertEquals(Mqtt5ReasonCode.SUCCESS, ((Mqtt5PubAck) decodedPubAck).getReasonCode());
    }
    
    @Test
    void testQoS2Flow() {
        int packetId = 123;
        
        // 1. PUBLISH (QoS 2)
        Mqtt5Properties publishProps = new Mqtt5Properties();
        Mqtt5Publish publish = new Mqtt5Publish(
            "important/data",
            "critical".getBytes(),
            MqttQoS.EXACTLY_ONCE,
            false,
            false,
            packetId,
            publishProps
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = MqttDecoder.decode(buffer);
        assertTrue(decoded instanceof Mqtt5Publish);
        
        // 2. PUBREC
        Mqtt5Properties pubRecProps = new Mqtt5Properties();
        Mqtt5PubRec pubRec = new Mqtt5PubRec(packetId, Mqtt5ReasonCode.SUCCESS, pubRecProps);
        
        byte[] pubRecEncoded = pubRec.encode();
        ByteBuf pubRecBuffer = Unpooled.wrappedBuffer(pubRecEncoded);
        MqttMessage decodedPubRec = MqttDecoder.decode(pubRecBuffer);
        assertTrue(decodedPubRec instanceof Mqtt5PubRec);
        assertEquals(packetId, ((Mqtt5PubRec) decodedPubRec).getPacketIdentifier());
        
        // 3. PUBREL
        Mqtt5Properties pubRelProps = new Mqtt5Properties();
        Mqtt5PubRel pubRel = new Mqtt5PubRel(packetId, Mqtt5ReasonCode.SUCCESS, pubRelProps);
        
        byte[] pubRelEncoded = pubRel.encode();
        ByteBuf pubRelBuffer = Unpooled.wrappedBuffer(pubRelEncoded);
        MqttMessage decodedPubRel = MqttDecoder.decode(pubRelBuffer);
        assertTrue(decodedPubRel instanceof Mqtt5PubRel);
        
        // 4. PUBCOMP
        Mqtt5Properties pubCompProps = new Mqtt5Properties();
        Mqtt5PubComp pubComp = new Mqtt5PubComp(packetId, Mqtt5ReasonCode.SUCCESS, pubCompProps);
        
        byte[] pubCompEncoded = pubComp.encode();
        ByteBuf pubCompBuffer = Unpooled.wrappedBuffer(pubCompEncoded);
        MqttMessage decodedPubComp = MqttDecoder.decode(pubCompBuffer);
        assertTrue(decodedPubComp instanceof Mqtt5PubComp);
        assertEquals(packetId, ((Mqtt5PubComp) decodedPubComp).getPacketIdentifier());
    }
    
    @Test
    void testSubscribeUnsubscribeFlow() {
        // 1. SUBSCRIBE
        Mqtt5Properties subscribeProps = new Mqtt5Properties();
        Mqtt5Subscribe subscribe = new Mqtt5Subscribe(
            1,
            Arrays.asList(
                new Mqtt5Subscribe.SubscriptionRequest("sport/tennis", MqttQoS.AT_LEAST_ONCE),
                new Mqtt5Subscribe.SubscriptionRequest("sport/football", MqttQoS.EXACTLY_ONCE)
            ),
            subscribeProps
        );
        
        byte[] encoded = subscribe.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = MqttDecoder.decode(buffer);
        assertTrue(decoded instanceof Mqtt5Subscribe);
        
        // 2. SUBACK
        Mqtt5Properties subAckProps = new Mqtt5Properties();
        Mqtt5SubAck subAck = new Mqtt5SubAck(
            1,
            Arrays.asList(
                Mqtt5ReasonCode.GRANTED_QOS_1,
                Mqtt5ReasonCode.GRANTED_QOS_2
            ),
            subAckProps
        );
        
        byte[] subAckEncoded = subAck.encode();
        ByteBuf subAckBuffer = Unpooled.wrappedBuffer(subAckEncoded);
        MqttMessage decodedSubAck = MqttDecoder.decode(subAckBuffer);
        assertTrue(decodedSubAck instanceof Mqtt5SubAck);
        assertEquals(2, ((Mqtt5SubAck) decodedSubAck).getReasonCodes().size());
        
        // 3. UNSUBSCRIBE
        Mqtt5Properties unsubscribeProps = new Mqtt5Properties();
        Mqtt5Unsubscribe unsubscribe = new Mqtt5Unsubscribe(
            2,
            Arrays.asList("sport/tennis"),
            unsubscribeProps
        );
        
        byte[] unsubscribeEncoded = unsubscribe.encode();
        ByteBuf unsubscribeBuffer = Unpooled.wrappedBuffer(unsubscribeEncoded);
        MqttMessage decodedUnsubscribe = MqttDecoder.decode(unsubscribeBuffer);
        assertTrue(decodedUnsubscribe instanceof Mqtt5Unsubscribe);
        
        // 4. UNSUBACK
        Mqtt5Properties unsubAckProps = new Mqtt5Properties();
        Mqtt5UnsubAck unsubAck = new Mqtt5UnsubAck(
            2,
            Arrays.asList(Mqtt5ReasonCode.SUCCESS),
            unsubAckProps
        );
        
        byte[] unsubAckEncoded = unsubAck.encode();
        ByteBuf unsubAckBuffer = Unpooled.wrappedBuffer(unsubAckEncoded);
        MqttMessage decodedUnsubAck = MqttDecoder.decode(unsubAckBuffer);
        assertTrue(decodedUnsubAck instanceof Mqtt5UnsubAck);
    }
    
    @Test
    void testDisconnectFlow() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.REASON_STRING, "Normal shutdown"));
        
        Mqtt5Disconnect disconnect = new Mqtt5Disconnect(
            Mqtt5ReasonCode.NORMAL_DISCONNECTION,
            properties
        );
        
        byte[] encoded = disconnect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = MqttDecoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Disconnect);
        assertEquals(Mqtt5ReasonCode.NORMAL_DISCONNECTION, ((Mqtt5Disconnect) decoded).getReasonCode());
    }
}
