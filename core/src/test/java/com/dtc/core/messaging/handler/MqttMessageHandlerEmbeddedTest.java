package com.dtc.core.messaging.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.ProtocolTestSupport;
import com.dtc.core.messaging.fixture.mqtt.GatewayMqttHandler;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingReq;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

@DisplayName("MqttMessageHandler 嵌入式网关流程")
class MqttMessageHandlerEmbeddedTest {

    private MqttMessageHandler handler;

    @BeforeEach
    void setUp() {
        MessageHandlerRegistry registry = ProtocolTestSupport.scanRegistry(GatewayMqttHandler.class);
        handler = ProtocolTestSupport.createMqttHandler(registry);
    }

    @Test
    @DisplayName("CONNECT 返回 CONNACK")
    void connectAck() {
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();
        Mqtt3Connect connect = new Mqtt3Connect(
                MqttProtocolVersion.MQTT_3_1_1,
                "test-client",
                60,
                true,
                null,
                null,
                null);
        handler.handleMessage(ProtocolTestSupport.mqttEvent(channel, connect.encode()));
        channel.runPendingTasks();
        byte[] out = ProtocolTestSupport.readOutboundBytes(channel);
        assertNotNull(out);
        MqttMessage decoded = Mqtt3Decoder.decode(Unpooled.wrappedBuffer(out));
        assertEquals("CONNACK", decoded.getMessageType().name());
    }

    @Test
    @DisplayName("PINGREQ 返回 PINGRESP")
    void ping() {
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();
        handler.handleMessage(ProtocolTestSupport.mqttEvent(channel, new Mqtt3PingReq().encode()));
        channel.runPendingTasks();
        byte[] out = ProtocolTestSupport.readOutboundBytes(channel);
        assertNotNull(out);
        MqttMessage decoded = Mqtt3Decoder.decode(Unpooled.wrappedBuffer(out));
        assertEquals("PINGRESP", decoded.getMessageType().name());
    }

    @Test
    @DisplayName("PUBLISH game/cmd 命中注解处理器")
    void publishGameCmd() {
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();
        Mqtt3Publish publish = new Mqtt3Publish(
                "game/cmd",
                "move-north".getBytes(),
                MqttQoS.AT_MOST_ONCE,
                false,
                false,
                0);
        handler.handleMessage(ProtocolTestSupport.mqttEvent(channel, publish.encode()));
        channel.runPendingTasks();
        // 处理器返回 String，当前 MQTT 路径仅记录日志，不断言出站帧
    }
}
