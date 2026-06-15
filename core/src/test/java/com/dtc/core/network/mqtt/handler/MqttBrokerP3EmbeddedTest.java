package com.dtc.core.network.mqtt.handler;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.auth.UsernamePasswordMqttAuthenticator;
import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.connect.MqttWillPublish;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt3Disconnect;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

@DisplayName("MQTT P3 Will/KeepAlive/Session/Auth 嵌入式")
class MqttBrokerP3EmbeddedTest {

    @Test
    @DisplayName("粗暴断连触发 Will")
    void willOnAbruptDisconnect() {
        MqttBrokerTestSupport.BrokerStack stack = MqttBrokerTestSupport.newBrokerStack();
        EmbeddedChannel willWatcher = openWithWill(stack, "will-pub", "game/will", "offline");
        EmbeddedChannel subscriber = MqttBrokerTestSupport.openConnectedChannel(stack.brokerHandler(), "will-sub");
        subscribe(subscriber, 1, "game/will", MqttQoS.AT_MOST_ONCE);

        willWatcher.close();

        Mqtt3Publish received = readPublish(subscriber);
        assertEquals("game/will", received.getTopic());
        assertArrayEquals("offline".getBytes(StandardCharsets.UTF_8), received.getPayload());

        subscriber.close();
    }

    @Test
    @DisplayName("DISCONNECT 不触发 Will")
    void gracefulDisconnectSkipsWill() throws Exception {
        MqttBrokerTestSupport.BrokerStack stack = MqttBrokerTestSupport.newBrokerStack();
        EmbeddedChannel publisher = openWithWill(stack, "grace-pub", "game/grace", "should-not-fire");
        EmbeddedChannel subscriber = MqttBrokerTestSupport.openConnectedChannel(stack.brokerHandler(), "grace-sub");
        subscribe(subscriber, 2, "game/grace", MqttQoS.AT_MOST_ONCE);

        publisher.writeInbound(Unpooled.wrappedBuffer(new Mqtt3Disconnect().encode()));
        Thread.sleep(200);

        ByteBuf unexpected = subscriber.readOutbound();
        if (unexpected != null) {
            unexpected.release();
        }
        assertEquals(null, unexpected);

        publisher.close();
        subscriber.close();
    }

    @Test
    @DisplayName("Keep Alive 超时断开")
    void keepAliveTimeoutClosesConnection() throws Exception {
        MqttBrokerTestSupport.BrokerStack stack = MqttBrokerTestSupport.newBrokerStack();
        EmbeddedChannel channel = new EmbeddedChannel(new com.dtc.core.network.mqtt.codec.MqttFrameDecoder(), stack.brokerHandler());
        channel.writeInbound(Unpooled.wrappedBuffer(MqttBrokerTestSupport.buildConnectPacket("ka-client", 1, true, null)));
        ByteBuf connAck = channel.readOutbound();
        assertNotNull(connAck);
        connAck.release();

        long deadline = System.currentTimeMillis() + 2500;
        while (channel.isActive() && System.currentTimeMillis() < deadline) {
            channel.runScheduledPendingTasks();
            Thread.sleep(50);
        }
        assertFalse(channel.isActive());

        channel.close();
    }

    @Test
    @DisplayName("错密 CONNACK 拒绝、正确用户可连")
    void authRejectsBadCredentials() {
        UsernamePasswordMqttAuthenticator authenticator = new UsernamePasswordMqttAuthenticator(
                Map.of("mqtt-user", "mqtt-pass"), false);
        MqttBrokerTestSupport.BrokerStack stack = MqttBrokerTestSupport.newBrokerStack(authenticator);

        EmbeddedChannel bad = new EmbeddedChannel(new com.dtc.core.network.mqtt.codec.MqttFrameDecoder(), stack.brokerHandler());
        bad.writeInbound(Unpooled.wrappedBuffer(authConnect("bad-auth", "mqtt-user", "wrong")));
        Mqtt3ConnAck badAck = readConnAck(bad);
        assertEquals(MqttConnAckReturnCode.REFUSED_BAD_USERNAME_OR_PASSWORD, badAck.getReturnCode());
        bad.close();

        EmbeddedChannel good = new EmbeddedChannel(new com.dtc.core.network.mqtt.codec.MqttFrameDecoder(), stack.brokerHandler());
        good.writeInbound(Unpooled.wrappedBuffer(authConnect("good-auth", "mqtt-user", "mqtt-pass")));
        Mqtt3ConnAck goodAck = readConnAck(good);
        assertEquals(MqttConnAckReturnCode.ACCEPTED, goodAck.getReturnCode());
        good.close();
    }

    @Test
    @DisplayName("Clean Session=false 重连恢复订阅")
    void persistentSessionRestored() {
        MqttBrokerTestSupport.BrokerStack stack = MqttBrokerTestSupport.newBrokerStack();
        EmbeddedChannel client = new EmbeddedChannel(new com.dtc.core.network.mqtt.codec.MqttFrameDecoder(), stack.brokerHandler());
        client.writeInbound(Unpooled.wrappedBuffer(MqttBrokerTestSupport.buildConnectPacket("persist-client", 60, false, null)));
        readConnAck(client);
        subscribe(client, 10, "game/persist", MqttQoS.AT_MOST_ONCE);
        client.close();

        assertTrue(stack.sessionStore().hasSession("persist-client"));

        EmbeddedChannel reconnect = new EmbeddedChannel(new com.dtc.core.network.mqtt.codec.MqttFrameDecoder(), stack.brokerHandler());
        reconnect.writeInbound(Unpooled.wrappedBuffer(MqttBrokerTestSupport.buildConnectPacket("persist-client", 60, false, null)));
        Mqtt3ConnAck connAck = readConnAck(reconnect);
        assertTrue(connAck.isSessionPresent());
        assertEquals(1, stack.subscriptionManager().getClientSubscriptions("persist-client").size());
        reconnect.close();
    }

    private static EmbeddedChannel openWithWill(
            MqttBrokerTestSupport.BrokerStack stack, String clientId, String topic, String payload) {
        MqttWillPublish will = new MqttWillPublish(
                topic, payload.getBytes(StandardCharsets.UTF_8), MqttQoS.AT_MOST_ONCE, false);
        Mqtt3Connect connect = new Mqtt3Connect(
                com.dtc.core.network.mqtt.message.MqttProtocolVersion.MQTT_3_1_1,
                clientId,
                60,
                true,
                null,
                null,
                will);
        EmbeddedChannel channel = new EmbeddedChannel(new com.dtc.core.network.mqtt.codec.MqttFrameDecoder(), stack.brokerHandler());
        channel.writeInbound(Unpooled.wrappedBuffer(connect.encode()));
        readConnAck(channel);
        return channel;
    }

    private static byte[] authConnect(String clientId, String username, String password) {
        Mqtt3Connect connect = new Mqtt3Connect(
                MqttProtocolVersion.MQTT_3_1_1,
                clientId,
                60,
                true,
                username,
                password.getBytes(StandardCharsets.UTF_8),
                null);
        return connect.encode();
    }

    private static void subscribe(EmbeddedChannel channel, int packetId, String topic, MqttQoS qos) {
        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(packetId, List.of(
                new Mqtt3Subscribe.SubscriptionRequest(topic, qos)));
        channel.writeInbound(Unpooled.wrappedBuffer(subscribe.encode()));
        ByteBuf subAck = channel.readOutbound();
        assertNotNull(subAck);
        subAck.release();
    }

    private static Mqtt3ConnAck readConnAck(EmbeddedChannel channel) {
        ByteBuf buf = channel.readOutbound();
        assertNotNull(buf);
        byte[] frame = new byte[buf.readableBytes()];
        buf.readBytes(frame);
        buf.release();
        return (Mqtt3ConnAck) Mqtt3Decoder.decode(Unpooled.wrappedBuffer(frame));
    }

    private static Mqtt3Publish readPublish(EmbeddedChannel channel) {
        ByteBuf buf = channel.readOutbound();
        assertNotNull(buf, "expected PUBLISH");
        byte[] frame = new byte[buf.readableBytes()];
        buf.readBytes(frame);
        buf.release();
        MqttMessage msg = Mqtt3Decoder.decode(Unpooled.wrappedBuffer(frame));
        assertTrue(msg instanceof Mqtt3Publish);
        return (Mqtt3Publish) msg;
    }
}
