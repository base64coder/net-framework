package com.dtc.core.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import com.dtc.core.messaging.custom.CustomFramingClient;
import com.dtc.core.messaging.mqtt.MqttGatewayClient;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.messaging.udp.UdpGatewayClient;
import com.dtc.core.messaging.websocket.WebSocketGatewayClient;

/**
 * 对运行中的网关做 UDP / WebSocket / MQTT / Custom 联机验证。
 * 启用：{@code mvn test -pl core -Dprotocol.live=true}
 */
@EnabledIfSystemProperty(named = "protocol.live", matches = "true")
@DisplayName("多协议网关联机测试")
class ProtocolGatewayLiveTest {

    private static final String HOST = System.getProperty("protocol.live.host", "127.0.0.1");

    @Test
    @DisplayName("UDP 9997 ping/hello/cmd")
    void udpGateway() throws Exception {
        int port = Integer.getInteger("udp.live.port", 9997);
        assumeTrue(UdpGatewayClient.isPortOpen(HOST, port),
                () -> "UDP gateway not listening on " + HOST + ":" + port);

        try (UdpGatewayClient client = new UdpGatewayClient(HOST, port)) {
            assertTrue(client.sendAndReceive("ping").contains("pong"));
            assertTrue(client.sendAndReceive("hello").contains("Hello from UDP"));
            assertTrue(client.sendAndReceive("cmd:reload").contains("reload")
                    || client.sendAndReceive("cmd:reload").contains("Command"));
        }
    }

    @Test
    @DisplayName("WebSocket 8082 ping/hello/game:heartbeat")
    void webSocketGateway() throws Exception {
        int port = Integer.getInteger("ws.live.port", 8082);
        assumeTrue(WebSocketGatewayClient.isPortOpen(HOST, port),
                () -> "WebSocket gateway not listening on " + HOST + ":" + port);

        try (WebSocketGatewayClient client = WebSocketGatewayClient.connect(HOST, port)) {
            assertTrue(client.sendAndReceive("ping").contains("pong"));
            assertTrue(client.sendAndReceive("hello").contains("Hello from WebSocket"));
            assertTrue(client.sendAndReceive("game:heartbeat").contains("ok"));
        }
    }

    @Test
    @DisplayName("MQTT 1883 CONNECT / PING / PUBLISH")
    void mqttGateway() throws Exception {
        int port = Integer.getInteger("mqtt.live.port", 1883);
        assumeTrue(MqttGatewayClient.isPortOpen(HOST, port),
                () -> "MQTT broker not listening on " + HOST + ":" + port);

        try (MqttGatewayClient client = new MqttGatewayClient(HOST, port)) {
            client.connect();
            client.ping();
            client.publish("game/cmd", "move-north");
            client.publish("game/heartbeat", "1");
        }
    }

    @Test
    @DisplayName("MQTT 1883 双客户端 QoS0 Pub/Sub")
    void mqttPubSubGateway() throws Exception {
        int port = Integer.getInteger("mqtt.live.port", 1883);
        assumeTrue(MqttGatewayClient.isPortOpen(HOST, port),
                () -> "MQTT broker not listening on " + HOST + ":" + port);

        try (MqttGatewayClient subscriber = new MqttGatewayClient(HOST, port);
                MqttGatewayClient publisher = new MqttGatewayClient(HOST, port)) {
            subscriber.connect("live-subscriber");
            publisher.connect("live-publisher");
            subscriber.subscribe("game/live/events");
            publisher.publish("game/live/events", "p1-live");
            Mqtt3Publish received = subscriber.readPublish();
            assertNotNull(received);
            assertTrue(new String(received.getPayload(), java.nio.charset.StandardCharsets.UTF_8).contains("p1-live"));
        }
    }

    @Test
    @DisplayName("MQTT 1883 QoS1/QoS2 + Retain 联机")
    void mqttQoSRetainGateway() throws Exception {
        int port = Integer.getInteger("mqtt.live.port", 1883);
        assumeTrue(MqttGatewayClient.isPortOpen(HOST, port),
                () -> "MQTT broker not listening on " + HOST + ":" + port);

        String qos1Topic = "game/live/qos1";
        String qos2Topic = "game/live/qos2";
        String retainTopic = "game/live/retain";

        try (MqttGatewayClient qos1Sub = new MqttGatewayClient(HOST, port);
                MqttGatewayClient qos1Pub = new MqttGatewayClient(HOST, port)) {
            qos1Sub.connect("live-qos1-sub");
            qos1Pub.connect("live-qos1-pub");
            qos1Sub.subscribe(qos1Topic, MqttQoS.AT_LEAST_ONCE, 11);
            qos1Pub.publish(qos1Topic, "qos1-live", MqttQoS.AT_LEAST_ONCE, false, 101);
            qos1Pub.expectPubAck(101);
            Mqtt3Publish qos1Received = qos1Sub.readPublishQoS1();
            assertEquals(qos1Topic, qos1Received.getTopic());
            assertTrue(new String(qos1Received.getPayload(), StandardCharsets.UTF_8).contains("qos1-live"));
        }

        try (MqttGatewayClient qos2Sub = new MqttGatewayClient(HOST, port);
                MqttGatewayClient qos2Pub = new MqttGatewayClient(HOST, port)) {
            qos2Sub.connect("live-qos2-sub");
            qos2Pub.connect("live-qos2-pub");
            qos2Sub.subscribe(qos2Topic, MqttQoS.EXACTLY_ONCE, 12);
            qos2Pub.publish(qos2Topic, "qos2-live", MqttQoS.EXACTLY_ONCE, false, 202);
            qos2Pub.completePublisherQoS2(202);
            Mqtt3Publish qos2Received = qos2Sub.readPublishQoS2();
            assertEquals(qos2Topic, qos2Received.getTopic());
            assertTrue(new String(qos2Received.getPayload(), StandardCharsets.UTF_8).contains("qos2-live"));
        }

        try (MqttGatewayClient retainPub = new MqttGatewayClient(HOST, port)) {
            retainPub.connect("live-retain-pub");
            retainPub.publishRetain(retainTopic, "retain-live-" + System.currentTimeMillis());
        }

        try (MqttGatewayClient retainSub = new MqttGatewayClient(HOST, port)) {
            retainSub.connect("live-retain-sub");
            retainSub.subscribe(retainTopic, 13);
            Mqtt3Publish retained = retainSub.readPublish();
            assertEquals(retainTopic, retained.getTopic());
            assertTrue(retained.isRetain());
            assertTrue(new String(retained.getPayload(), StandardCharsets.UTF_8).contains("retain-live-"));
        }
    }

    @Test
    @DisplayName("Custom 9998 HELLO / DATA JSON 帧")
    void customGateway() throws Exception {
        int port = Integer.getInteger("custom.live.port", 9998);
        assumeTrue(CustomFramingClient.isPortOpen(HOST, port),
                () -> "Custom gateway not listening on " + HOST + ":" + port);

        try (CustomFramingClient client = new CustomFramingClient(HOST, port)) {
            String hello = client.sendJson("{\"type\":\"HELLO\",\"data\":\"live\"}");
            assertNotNull(hello);
            assertTrue(hello.contains("Hello from Custom"));

            String data = client.sendJson("{\"type\":\"DATA\",\"data\":\"payload-live\"}");
            assertNotNull(data);
            assertTrue(data.contains("processed:payload-live") || data.contains("Processed"));
        }
    }
}
