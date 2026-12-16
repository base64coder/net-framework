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

import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

@DisplayName("MQTT P1 Broker Pub/Sub 嵌入式")
class MqttBrokerPubSubEmbeddedTest {

    private MqttBrokerChannelHandler brokerHandler;

    @BeforeEach
    void setUp() {
        brokerHandler = MqttBrokerTestSupport.newBrokerStack().brokerHandler();
    }

    @Test
    @DisplayName("两客户端 QoS0 订阅同一 topic 互通")
    void twoClientsQoS0PubSub() {
        EmbeddedChannel subscriber = openConnectedChannel("sub-client");
        EmbeddedChannel publisher = openConnectedChannel("pub-client");

        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(1, List.of(
                new Mqtt3Subscribe.SubscriptionRequest("game/events", MqttQoS.AT_MOST_ONCE)));
        subscriber.writeInbound(Unpooled.wrappedBuffer(subscribe.encode()));

        ByteBuf subAck = subscriber.readOutbound();
        assertNotNull(subAck);
        assertEquals(MqttMessageType.SUBACK.getType(), (subAck.getByte(0) >> 4) & 0x0F);
        subAck.release();

        Mqtt3Publish publish = new Mqtt3Publish(
                "game/events",
                "hello-p1".getBytes(StandardCharsets.UTF_8),
                MqttQoS.AT_MOST_ONCE,
                false,
                false,
                0);
        publisher.writeInbound(Unpooled.wrappedBuffer(publish.encode()));

        ByteBuf routed = subscriber.readOutbound();
        assertNotNull(routed, "subscriber should receive routed PUBLISH");
        assertEquals(MqttMessageType.PUBLISH.getType(), (routed.getByte(0) >> 4) & 0x0F);

        byte[] frame = new byte[routed.readableBytes()];
        routed.readBytes(frame);
        routed.release();
        Mqtt3Publish received = (Mqtt3Publish) com.dtc.core.network.mqtt.codec.Mqtt3Decoder.decode(
                Unpooled.wrappedBuffer(frame));
        assertEquals("game/events", received.getTopic());
        assertArrayEquals("hello-p1".getBytes(StandardCharsets.UTF_8), received.getPayload());

        subscriber.close();
        publisher.close();
    }

    @Test
    @DisplayName("订阅 $ 保留主题返回 SUBACK 0x80")
    void rejectsReservedDollarTopic() {
        EmbeddedChannel channel = openConnectedChannel("dollar-client");

        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(2, List.of(
                new Mqtt3Subscribe.SubscriptionRequest("$SYS/broker", MqttQoS.AT_MOST_ONCE)));
        channel.writeInbound(Unpooled.wrappedBuffer(subscribe.encode()));

        ByteBuf subAck = channel.readOutbound();
        assertNotNull(subAck);
        assertTrue(subAck.readableBytes() >= 5);
        assertEquals(0x80, subAck.getByte(subAck.readerIndex() + 4) & 0xFF);
        subAck.release();
        channel.close();
    }

    private EmbeddedChannel openConnectedChannel(String clientId) {
        return MqttBrokerTestSupport.openConnectedChannel(brokerHandler, clientId);
    }
}
