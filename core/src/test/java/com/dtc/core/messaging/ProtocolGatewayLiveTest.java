package com.dtc.core.messaging;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import com.dtc.core.messaging.custom.CustomFramingClient;
import com.dtc.core.messaging.mqtt.MqttGatewayClient;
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
