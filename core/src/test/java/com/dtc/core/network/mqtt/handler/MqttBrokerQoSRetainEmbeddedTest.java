package com.dtc.core.network.mqtt.handler;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubAck;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubComp;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubRec;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubRel;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

@DisplayName("MQTT P2 QoS1/2 + Retain 嵌入式")
class MqttBrokerQoSRetainEmbeddedTest {

    private MqttBrokerChannelHandler brokerHandler;

    @BeforeEach
    void setUp() {
        brokerHandler = MqttBrokerTestSupport.newBrokerStack().brokerHandler();
    }

    @Test
    @DisplayName("QoS1 发布者与订阅者四步握手")
    void qos1PubSubHandshake() {
        EmbeddedChannel subscriber = MqttBrokerTestSupport.openConnectedChannel(brokerHandler, "qos1-sub");
        EmbeddedChannel publisher = MqttBrokerTestSupport.openConnectedChannel(brokerHandler, "qos1-pub");

        subscribe(subscriber, 1, "game/qos1", MqttQoS.AT_LEAST_ONCE);

        Mqtt3Publish publish = new Mqtt3Publish(
                "game/qos1",
                "qos1-payload".getBytes(StandardCharsets.UTF_8),
                MqttQoS.AT_LEAST_ONCE,
                false,
                false,
                10);
        publisher.writeInbound(Unpooled.wrappedBuffer(publish.encode()));

        Mqtt3PubAck pubAck = readMessage(publisher, Mqtt3PubAck.class);
        assertEquals(10, pubAck.getPacketIdentifier());

        Mqtt3Publish routed = readMessage(subscriber, Mqtt3Publish.class);
        assertEquals("game/qos1", routed.getTopic());
        assertEquals(MqttQoS.AT_LEAST_ONCE, routed.getQos());
        assertTrue(routed.getPacketIdentifier() > 0);
        assertArrayEquals("qos1-payload".getBytes(StandardCharsets.UTF_8), routed.getPayload());

        subscriber.writeInbound(Unpooled.wrappedBuffer(new Mqtt3PubAck(routed.getPacketIdentifier()).encode()));
        assertNoOutbound(subscriber);

        subscriber.close();
        publisher.close();
    }

    @Test
    @DisplayName("QoS2 发布者与订阅者完整握手")
    void qos2PubSubHandshake() {
        EmbeddedChannel subscriber = MqttBrokerTestSupport.openConnectedChannel(brokerHandler, "qos2-sub");
        EmbeddedChannel publisher = MqttBrokerTestSupport.openConnectedChannel(brokerHandler, "qos2-pub");

        subscribe(subscriber, 2, "game/qos2", MqttQoS.EXACTLY_ONCE);

        Mqtt3Publish publish = new Mqtt3Publish(
                "game/qos2",
                "qos2-payload".getBytes(StandardCharsets.UTF_8),
                MqttQoS.EXACTLY_ONCE,
                false,
                false,
                20);
        publisher.writeInbound(Unpooled.wrappedBuffer(publish.encode()));

        Mqtt3PubRec pubRecToPublisher = readMessage(publisher, Mqtt3PubRec.class);
        assertEquals(20, pubRecToPublisher.getPacketIdentifier());
        publisher.writeInbound(Unpooled.wrappedBuffer(new Mqtt3PubRel(20).encode()));
        readMessage(publisher, Mqtt3PubComp.class);

        Mqtt3Publish routed = readMessage(subscriber, Mqtt3Publish.class);
        assertEquals(MqttQoS.EXACTLY_ONCE, routed.getQos());
        int outboundId = routed.getPacketIdentifier();

        subscriber.writeInbound(Unpooled.wrappedBuffer(new Mqtt3PubRec(outboundId).encode()));
        Mqtt3PubRel pubRelToSubscriber = readMessage(subscriber, Mqtt3PubRel.class);
        assertEquals(outboundId, pubRelToSubscriber.getPacketIdentifier());

        subscriber.writeInbound(Unpooled.wrappedBuffer(new Mqtt3PubComp(outboundId).encode()));
        assertNoOutbound(subscriber);

        subscriber.close();
        publisher.close();
    }

    @Test
    @DisplayName("Retain 消息在新订阅时投递")
    void retainDeliveredOnSubscribe() {
        EmbeddedChannel publisher = MqttBrokerTestSupport.openConnectedChannel(brokerHandler, "retain-pub");

        Mqtt3Publish retainPublish = new Mqtt3Publish(
                "game/retain",
                "last-known".getBytes(StandardCharsets.UTF_8),
                MqttQoS.AT_MOST_ONCE,
                true,
                false,
                0);
        publisher.writeInbound(Unpooled.wrappedBuffer(retainPublish.encode()));
        assertNoOutbound(publisher);

        EmbeddedChannel lateSubscriber = MqttBrokerTestSupport.openConnectedChannel(brokerHandler, "retain-sub");
        subscribe(lateSubscriber, 3, "game/retain", MqttQoS.AT_MOST_ONCE);

        Mqtt3Publish retained = readMessage(lateSubscriber, Mqtt3Publish.class);
        assertEquals("game/retain", retained.getTopic());
        assertTrue(retained.isRetain());
        assertArrayEquals("last-known".getBytes(StandardCharsets.UTF_8), retained.getPayload());

        publisher.close();
        lateSubscriber.close();
    }

    private static void subscribe(
            EmbeddedChannel channel, int packetId, String topic, MqttQoS qos) {
        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(packetId, List.of(
                new Mqtt3Subscribe.SubscriptionRequest(topic, qos)));
        channel.writeInbound(Unpooled.wrappedBuffer(subscribe.encode()));
        ByteBuf subAck = channel.readOutbound();
        assertNotNull(subAck);
        assertEquals(MqttMessageType.SUBACK.getType(), (subAck.getByte(0) >> 4) & 0x0F);
        subAck.release();
    }

    private static <T extends MqttMessage> T readMessage(EmbeddedChannel channel, Class<T> type) {
        ByteBuf buf = channel.readOutbound();
        assertNotNull(buf, "expected outbound " + type.getSimpleName());
        byte[] frame = new byte[buf.readableBytes()];
        buf.readBytes(frame);
        buf.release();
        MqttMessage decoded = Mqtt3Decoder.decode(Unpooled.wrappedBuffer(frame));
        assertTrue(type.isInstance(decoded), "expected " + type.getSimpleName() + " got " + decoded);
        return type.cast(decoded);
    }

    private static void assertNoOutbound(EmbeddedChannel channel) {
        ByteBuf buf = channel.readOutbound();
        if (buf != null) {
            buf.release();
        }
        assertEquals(null, buf);
    }
}
