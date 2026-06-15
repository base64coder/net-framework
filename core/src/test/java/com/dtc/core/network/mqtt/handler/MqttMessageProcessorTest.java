package com.dtc.core.network.mqtt.handler;

import com.dtc.core.network.mqtt.MqttConnectionManager;
import com.dtc.core.network.mqtt.codec.MqttDecoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubAck;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe;
import com.dtc.core.network.mqtt.message.suback.Mqtt3SubAck;
import com.dtc.core.network.mqtt.message.unsubscribe.Mqtt3Unsubscribe;
import com.dtc.core.network.mqtt.message.unsuback.Mqtt3UnsubAck;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingReq;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingResp;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt3Disconnect;
import com.dtc.core.network.mqtt.auth.AllowAllMqttAuthenticator;
import com.dtc.core.network.mqtt.auth.MqttAuthorizer;
import com.dtc.core.network.mqtt.inflight.MqttInflightTracker;
import com.dtc.core.network.mqtt.retain.MqttRetainStore;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;
import com.dtc.core.network.mqtt.session.InMemoryMqttSessionStore;
import com.dtc.core.network.mqtt.session.MqttSessionManager;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * MQTT 消息处理器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttMessageProcessorTest {
    
    @Mock
    private MqttConnectionManager connectionManager;
    
    @Mock
    private MqttSubscriptionManager subscriptionManager;
    
    @Mock
    private MqttSessionManager sessionManager;
    
    @Mock
    private MqttAuthorizer authorizer;

    private MqttConnectHandler connectHandler;
    
    @Mock
    private ChannelHandlerContext ctx;
    
    private MqttMessageProcessor messageProcessor;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        connectHandler = new MqttConnectHandler(
                connectionManager,
                sessionManager,
                new InMemoryMqttSessionStore(),
                subscriptionManager,
                new AllowAllMqttAuthenticator(),
                new MqttKeepAliveMonitor());
        messageProcessor = new MqttMessageProcessor(
            connectionManager,
            sessionManager,
            subscriptionManager,
            connectHandler,
            authorizer,
            new MqttInflightTracker(),
            new MqttRetainStore()
        );
        when(authorizer.authorizePublish(anyString(), anyString())).thenReturn(true);
        when(authorizer.authorizeSubscribe(anyString(), anyString())).thenReturn(true);
    }
    
    @Test
    void testProcessConnect() {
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
        
        MqttMessage decoded = MqttDecoder.decode(buffer);
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Connect);
        
        // 验证消息解码成功
        // 注意：实际的消息处理需要完整的上下文，这里主要测试解码
    }
    
    @Test
    void testProcessPublish() {
        Mqtt3Publish publish = new Mqtt3Publish(
            "test/topic",
            "Hello".getBytes(),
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
    void testProcessSubscribe() {
        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(1, Arrays.asList(
            new Mqtt3Subscribe.SubscriptionRequest("sport/tennis", MqttQoS.AT_LEAST_ONCE)
        ));
        
        byte[] encoded = subscribe.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        MqttMessage decoded = MqttDecoder.decode(buffer);
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3Subscribe);
        
        when(subscriptionManager.subscribe(anyString(), anyString(), any())).thenReturn(MqttQoS.AT_LEAST_ONCE);
    }
    
    @Test
    void testProcessPubAck() {
        Mqtt3PubAck pubAck = new Mqtt3PubAck(1);
        
        byte[] encoded = pubAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        MqttMessage decoded = MqttDecoder.decode(buffer);
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3PubAck);
    }
    
    @Test
    void testProcessPingReq() {
        Mqtt3PingReq pingReq = new Mqtt3PingReq();
        
        byte[] encoded = pingReq.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        MqttMessage decoded = MqttDecoder.decode(buffer);
        assertNotNull(decoded);
        assertEquals(MqttMessageType.PINGREQ, decoded.getMessageType());
    }
    
    @Test
    void testProcessDisconnect() {
        Mqtt3Disconnect disconnect = new Mqtt3Disconnect();
        
        byte[] encoded = disconnect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        
        MqttMessage decoded = MqttDecoder.decode(buffer);
        assertNotNull(decoded);
        assertEquals(MqttMessageType.DISCONNECT, decoded.getMessageType());
    }
}
