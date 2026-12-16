package com.dtc.core.network.mqtt.integration;

import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubAck;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingReq;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingResp;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt3Disconnect;
import com.dtc.core.network.mqtt.auth.AllowAllMqttAuthorizer;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;
import com.dtc.core.network.mqtt.subscription.TopicMatcher;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT 协议集成测试
 * 
 * 测试完整的 MQTT 协议流程：连接、发布、订阅、断开连接
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttProtocolIntegrationTest {
    
    private MqttSubscriptionManager subscriptionManager;
    
    @BeforeEach
    void setUp() {
        subscriptionManager = new MqttSubscriptionManager(new AllowAllMqttAuthorizer());
    }
    
    @Test
    void testConnectFlow() {
        // 1. 客户端发送 CONNECT
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "test-client",
            60,
            true,
            null,
            null,
            null
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 2. 服务器解码 CONNECT
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Connect);
        
        Mqtt3Connect decodedConnect = (Mqtt3Connect) decoded;
        assertEquals("test-client", decodedConnect.getClientIdentifier());
        
        // 3. 服务器发送 CONNACK
        Mqtt3ConnAck connAck = new Mqtt3ConnAck(
            MqttProtocolVersion.MQTT_3_1_1,
            false,
            MqttConnAckReturnCode.ACCEPTED
        );
        
        byte[] connAckEncoded = connAck.encode();
        ByteBuf connAckBuffer = Unpooled.wrappedBuffer(connAckEncoded);
        
        // 4. 客户端解码 CONNACK
        MqttMessage decodedConnAck = Mqtt3Decoder.decode(connAckBuffer);
        assertNotNull(decodedConnAck);
        assertTrue(decodedConnAck instanceof Mqtt3ConnAck);
        
        Mqtt3ConnAck decodedConnAckMsg = (Mqtt3ConnAck) decodedConnAck;
        assertEquals(MqttConnAckReturnCode.ACCEPTED, decodedConnAckMsg.getReturnCode());
    }
    
    @Test
    void testPublishSubscribeFlow() {
        // 1. 客户端订阅主题
        subscriptionManager.subscribe("client1", "sport/tennis", MqttQoS.AT_LEAST_ONCE);
        
        // 2. 客户端发布消息
        Mqtt3Publish publish = new Mqtt3Publish(
            "sport/tennis",
            "Match started".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 3. 服务器解码 PUBLISH
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Publish);
        
        Mqtt3Publish decodedPublish = (Mqtt3Publish) decoded;
        assertEquals("sport/tennis", decodedPublish.getTopic());
        
        // 4. 服务器查找订阅者
        var subscriptions = subscriptionManager.findSubscriptions("sport/tennis");
        assertEquals(1, subscriptions.size());
        assertEquals("client1", subscriptions.get(0).getClientId());
        
        // 5. 服务器发送 PUBACK (QoS 1)
        Mqtt3PubAck pubAck = new Mqtt3PubAck(1);
        byte[] pubAckEncoded = pubAck.encode();
        ByteBuf pubAckBuffer = Unpooled.wrappedBuffer(pubAckEncoded);
        
        // 6. 客户端解码 PUBACK
        MqttMessage decodedPubAck = Mqtt3Decoder.decode(pubAckBuffer);
        assertNotNull(decodedPubAck);
        assertTrue(decodedPubAck instanceof Mqtt3PubAck);
        
        Mqtt3PubAck decodedPubAckMsg = (Mqtt3PubAck) decodedPubAck;
        assertEquals(1, decodedPubAckMsg.getPacketIdentifier());
    }
    
    @Test
    void testPingFlow() {
        // 1. 客户端发送 PINGREQ
        Mqtt3PingReq pingReq = new Mqtt3PingReq();
        byte[] encoded = pingReq.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 2. 服务器解码 PINGREQ
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        assertNotNull(decoded);
        assertEquals(MqttMessageType.PINGREQ, decoded.getMessageType());
        
        // 3. 服务器发送 PINGRESP
        Mqtt3PingResp pingResp = new Mqtt3PingResp();
        byte[] pingRespEncoded = pingResp.encode();
        ByteBuf pingRespBuffer = Unpooled.wrappedBuffer(pingRespEncoded);
        
        // 4. 客户端解码 PINGRESP
        MqttMessage decodedPingResp = Mqtt3Decoder.decode(pingRespBuffer);
        assertNotNull(decodedPingResp);
        assertEquals(MqttMessageType.PINGRESP, decodedPingResp.getMessageType());
    }
    
    @Test
    void testDisconnectFlow() {
        // 1. 客户端发送 DISCONNECT
        Mqtt3Disconnect disconnect = new Mqtt3Disconnect();
        byte[] encoded = disconnect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        // 2. 服务器解码 DISCONNECT
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        assertNotNull(decoded);
        assertEquals(MqttMessageType.DISCONNECT, decoded.getMessageType());
    }
    
    @Test
    void testTopicMatching() {
        // 订阅多个主题
        subscriptionManager.subscribe("client1", "sport/tennis", MqttQoS.AT_LEAST_ONCE);
        subscriptionManager.subscribe("client2", "sport/+", MqttQoS.AT_MOST_ONCE);
        subscriptionManager.subscribe("client3", "sport/#", MqttQoS.EXACTLY_ONCE);
        
        // 发布到 sport/tennis
        var matches1 = subscriptionManager.findSubscriptions("sport/tennis");
        assertEquals(3, matches1.size());
        
        // 发布到 sport/football
        var matches2 = subscriptionManager.findSubscriptions("sport/football");
        assertEquals(2, matches2.size()); // sport/+ 和 sport/# 匹配
        
        // 发布到 sport/tennis/player
        var matches3 = subscriptionManager.findSubscriptions("sport/tennis/player");
        assertEquals(1, matches3.size()); // 只有 sport/# 匹配
    }
}
