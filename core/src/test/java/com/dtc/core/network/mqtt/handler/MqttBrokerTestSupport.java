package com.dtc.core.network.mqtt.handler;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.nio.charset.StandardCharsets;

import com.dtc.core.network.mqtt.MqttConnectionManager;
import com.dtc.core.network.mqtt.auth.AllowAllMqttAuthorizer;
import com.dtc.core.network.mqtt.auth.MqttAuthenticator;
import com.dtc.core.network.mqtt.auth.UsernamePasswordMqttAuthenticator;
import com.dtc.core.network.mqtt.codec.MqttFrameDecoder;
import com.dtc.core.network.mqtt.inflight.MqttInflightTracker;
import com.dtc.core.network.mqtt.retain.MqttRetainStore;
import com.dtc.core.network.mqtt.session.InMemoryMqttSessionStore;
import com.dtc.core.network.mqtt.session.MqttSessionManager;
import com.dtc.core.network.mqtt.session.MqttSessionStore;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

final class MqttBrokerTestSupport {

    private MqttBrokerTestSupport() {
    }

    static BrokerStack newBrokerStack() {
        return newBrokerStack(new UsernamePasswordMqttAuthenticator());
    }

    static BrokerStack newBrokerStack(MqttAuthenticator authenticator) {
        MqttConnectionManager connectionManager = new MqttConnectionManager();
        MqttSubscriptionManager subscriptionManager = new MqttSubscriptionManager(new AllowAllMqttAuthorizer());
        MqttSessionManager sessionManager = new MqttSessionManager();
        MqttInflightTracker inflightTracker = new MqttInflightTracker();
        MqttRetainStore retainStore = new MqttRetainStore();
        MqttSessionStore sessionStore = new InMemoryMqttSessionStore();
        MqttKeepAliveMonitor keepAliveMonitor = new MqttKeepAliveMonitor();
        MqttConnectHandler connectHandler = new MqttConnectHandler(
                connectionManager,
                sessionManager,
                sessionStore,
                subscriptionManager,
                authenticator,
                keepAliveMonitor);
        MqttMessageProcessor processor = new MqttMessageProcessor(
                connectionManager,
                sessionManager,
                subscriptionManager,
                connectHandler,
                new AllowAllMqttAuthorizer(),
                inflightTracker,
                retainStore);
        MqttWillService willService = new MqttWillService(processor);
        MqttConnectionLifecycle lifecycle = new MqttConnectionLifecycle(
                connectionManager,
                subscriptionManager,
                sessionManager,
                sessionStore,
                inflightTracker,
                willService,
                keepAliveMonitor);
        MqttBrokerEngine engine = new MqttBrokerEngine(processor);
        MqttBrokerChannelHandler brokerHandler = new MqttBrokerChannelHandler(
                connectHandler,
                engine,
                lifecycle,
                keepAliveMonitor);
        return new BrokerStack(brokerHandler, sessionStore, subscriptionManager, connectionManager);
    }

    static EmbeddedChannel openConnectedChannel(MqttBrokerChannelHandler brokerHandler, String clientId) {
        EmbeddedChannel channel = new EmbeddedChannel(new MqttFrameDecoder(1024 * 1024), brokerHandler);
        channel.writeInbound(Unpooled.wrappedBuffer(buildConnectPacket(clientId)));
        ByteBuf connAck = channel.readOutbound();
        assertNotNull(connAck);
        connAck.release();
        return channel;
    }

    static byte[] buildConnectPacket(String clientId) {
        return buildConnectPacket(clientId, 60, true, null);
    }

    static byte[] buildConnectPacket(
            String clientId, int keepAlive, boolean cleanSession, byte[] extraPayloadAfterClientId) {
        byte[] id = clientId.getBytes(StandardCharsets.UTF_8);
        int rem = 2 + 4 + 2 + 1 + 1 + 2 + id.length;
        if (extraPayloadAfterClientId != null) {
            rem += extraPayloadAfterClientId.length;
        }
        ByteBuf buf = Unpooled.buffer();
        buf.writeByte(0x10);
        writeRemainingLength(buf, rem);
        buf.writeShort(4);
        buf.writeBytes("MQTT".getBytes(StandardCharsets.UTF_8));
        buf.writeByte(4);
        buf.writeByte(cleanSession ? 0x02 : 0x00);
        buf.writeShort(keepAlive);
        buf.writeShort(id.length);
        buf.writeBytes(id);
        if (extraPayloadAfterClientId != null) {
            buf.writeBytes(extraPayloadAfterClientId);
        }
        byte[] out = new byte[buf.readableBytes()];
        buf.readBytes(out);
        buf.release();
        return out;
    }

    static void writeRemainingLength(ByteBuf buf, int length) {
        do {
            int digit = length % 128;
            length /= 128;
            if (length > 0) {
                digit |= 0x80;
            }
            buf.writeByte(digit);
        } while (length > 0);
    }

    record BrokerStack(
            MqttBrokerChannelHandler brokerHandler,
            MqttSessionStore sessionStore,
            MqttSubscriptionManager subscriptionManager,
            MqttConnectionManager connectionManager) {
    }
}
