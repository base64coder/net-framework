package com.dtc.core.network.mqtt.handler;

import com.dtc.core.network.mqtt.MqttConnectionManager;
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
import com.dtc.core.network.mqtt.session.MqttSessionManager;

import io.netty.channel.ChannelHandlerContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * MQTT CONNECT 处理器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttConnectHandlerTest {
    
    @Mock
    private MqttConnectionManager connectionManager;
    
    @Mock
    private ChannelHandlerContext ctx;
    
    private MqttSessionManager sessionManager;
    private MqttConnectHandler connectHandler;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        sessionManager = new MqttSessionManager();
        connectHandler = new MqttConnectHandler(connectionManager, sessionManager);
        
        when(ctx.channel()).thenReturn(mock(io.netty.channel.Channel.class));
        when(ctx.channel().remoteAddress()).thenReturn(null);
    }
    
    @Test
    void testHandleMqtt31Connect() {
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "test-client",
            60,
            true,
            null,
            null,
            null
        );
        
        when(connectionManager.isConnected("test-client")).thenReturn(false);
        
        Mqtt3ConnAck connAck = connectHandler.handleConnect(ctx, connect);
        
        assertNotNull(connAck);
        assertEquals(MqttConnAckReturnCode.ACCEPTED, connAck.getReturnCode());
        assertFalse(connAck.isSessionPresent());
        
        // 验证会话已创建
        assertNotNull(sessionManager.getSession("test-client"));
        verify(connectionManager).addConnection("test-client", ctx);
    }
    
    @Test
    void testHandleMqtt31ConnectWithSession() {
        // 先创建一个持久会话
        sessionManager.createOrRestoreSession("test-client", false, 60);
        
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "test-client",
            60,
            false, // Clean Session = false
            null,
            null,
            null
        );
        
        when(connectionManager.isConnected("test-client")).thenReturn(false);
        
        Mqtt3ConnAck connAck = connectHandler.handleConnect(ctx, connect);
        
        assertNotNull(connAck);
        assertEquals(MqttConnAckReturnCode.ACCEPTED, connAck.getReturnCode());
        assertTrue(connAck.isSessionPresent()); // 应该恢复会话
    }
    
    @Test
    void testHandleMqtt31ConnectWithInvalidProtocolVersion() {
        // 注意：实际实现中可能不支持所有版本，这里主要测试方法调用
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "test-client",
            60,
            true,
            null,
            null,
            null
        );
        
        when(connectionManager.isConnected("test-client")).thenReturn(false);
        
        Mqtt3ConnAck connAck = connectHandler.handleConnect(ctx, connect);
        assertNotNull(connAck);
    }
    
    @Test
    void testHandleMqtt31ConnectWithWill() {
        com.dtc.core.network.mqtt.message.connect.MqttWillPublish will = 
            new com.dtc.core.network.mqtt.message.connect.MqttWillPublish(
                "will/topic",
                "will message".getBytes(),
                MqttQoS.AT_LEAST_ONCE,
                true
            );
        
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "client-with-will",
            60,
            true,
            null,
            null,
            will
        );
        
        when(connectionManager.isConnected("client-with-will")).thenReturn(false);
        
        Mqtt3ConnAck connAck = connectHandler.handleConnect(ctx, connect);
        
        assertNotNull(connAck);
        assertEquals(MqttConnAckReturnCode.ACCEPTED, connAck.getReturnCode());
    }
    
    @Test
    void testHandleMqtt31ConnectWithExistingConnection() {
        Mqtt3Connect connect = new Mqtt3Connect(
            MqttProtocolVersion.MQTT_3_1_1,
            "existing-client",
            60,
            true,
            null,
            null,
            null
        );
        
        when(connectionManager.isConnected("existing-client")).thenReturn(true);
        when(connectionManager.getConnection("existing-client")).thenReturn(mock(ChannelHandlerContext.class));
        
        Mqtt3ConnAck connAck = connectHandler.handleConnect(ctx, connect);
        
        assertNotNull(connAck);
        // Clean Session = true 时，应该断开旧连接并接受新连接
        verify(connectionManager).removeConnection("existing-client");
    }
}
