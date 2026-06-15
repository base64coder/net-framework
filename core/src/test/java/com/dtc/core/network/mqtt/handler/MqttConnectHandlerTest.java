package com.dtc.core.network.mqtt.handler;

import com.dtc.core.network.mqtt.MqttConnectionManager;
import com.dtc.core.network.mqtt.auth.AllowAllMqttAuthenticator;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.session.InMemoryMqttSessionStore;
import com.dtc.core.network.mqtt.session.MqttConnectionState;
import com.dtc.core.network.mqtt.session.MqttSessionManager;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MqttConnectHandlerTest {

    private MqttConnectionManager connectionManager;
    private EmbeddedChannel channel;
    private ChannelHandlerContext ctx;
    private MqttSessionManager sessionManager;
    private InMemoryMqttSessionStore sessionStore;
    private MqttConnectHandler connectHandler;

    @BeforeEach
    void setUp() {
        connectionManager = new MqttConnectionManager();
        sessionManager = new MqttSessionManager();
        sessionStore = new InMemoryMqttSessionStore();
        connectHandler = new MqttConnectHandler(
                connectionManager,
                sessionManager,
                sessionStore,
                new MqttSubscriptionManager(new com.dtc.core.network.mqtt.auth.AllowAllMqttAuthorizer()),
                new AllowAllMqttAuthenticator(),
                new MqttKeepAliveMonitor());
        channel = new EmbeddedChannel(new ChannelInboundHandlerAdapter() {});
        ctx = channel.pipeline().context(ChannelInboundHandlerAdapter.class);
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
                null);

        Mqtt3ConnAck connAck = connectHandler.handleConnect(ctx, connect);

        assertNotNull(connAck);
        assertEquals(MqttConnAckReturnCode.ACCEPTED, connAck.getReturnCode());
        assertFalse(connAck.isSessionPresent());
        assertNotNull(sessionManager.getSession("test-client"));
        assertTrue(connectionManager.isConnected("test-client"));
        assertEquals("test-client", MqttConnectionState.clientId(ctx));
    }

    @Test
    void testHandleMqtt31ConnectWithSession() {
        sessionManager.createOrRestoreSession("test-client", false, 60);
        sessionStore.save("test-client", java.util.List.of(), null);

        Mqtt3Connect connect = new Mqtt3Connect(
                MqttProtocolVersion.MQTT_3_1_1,
                "test-client",
                60,
                false,
                null,
                null,
                null);

        Mqtt3ConnAck connAck = connectHandler.handleConnect(ctx, connect);

        assertNotNull(connAck);
        assertEquals(MqttConnAckReturnCode.ACCEPTED, connAck.getReturnCode());
        assertTrue(connAck.isSessionPresent());
    }

    @Test
    void testHandleMqtt31ConnectWithWill() {
        com.dtc.core.network.mqtt.message.connect.MqttWillPublish will =
                new com.dtc.core.network.mqtt.message.connect.MqttWillPublish(
                        "will/topic",
                        "will message".getBytes(),
                        MqttQoS.AT_LEAST_ONCE,
                        true);

        Mqtt3Connect connect = new Mqtt3Connect(
                MqttProtocolVersion.MQTT_3_1_1,
                "client-with-will",
                60,
                true,
                null,
                null,
                will);

        Mqtt3ConnAck connAck = connectHandler.handleConnect(ctx, connect);

        assertNotNull(connAck);
        assertEquals(MqttConnAckReturnCode.ACCEPTED, connAck.getReturnCode());
        assertNotNull(MqttConnectionState.get(ctx).getWill());
    }

    @Test
    void testHandleMqtt31ConnectWithExistingConnection() {
        EmbeddedChannel oldChannel = new EmbeddedChannel(new ChannelInboundHandlerAdapter() {});
        connectionManager.addConnection("existing-client", oldChannel.pipeline().context(ChannelInboundHandlerAdapter.class));

        Mqtt3Connect connect = new Mqtt3Connect(
                MqttProtocolVersion.MQTT_3_1_1,
                "existing-client",
                60,
                true,
                null,
                null,
                null);

        Mqtt3ConnAck connAck = connectHandler.handleConnect(ctx, connect);

        assertNotNull(connAck);
        assertEquals(MqttConnAckReturnCode.ACCEPTED, connAck.getReturnCode());
        assertTrue(connectionManager.isConnected("existing-client"));
        assertSame(ctx, connectionManager.getConnection("existing-client"));
    }
}
