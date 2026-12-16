package com.dtc.core.messaging.tcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import com.dtc.core.network.tcp.TcpFraming;

/**
 * 对运行中的网关（默认 9999）做联机验证。
 * 启用：{@code mvn test -pl core -Dtcp.live=true}
 */
@EnabledIfSystemProperty(named = "tcp.live", matches = "true")
@DisplayName("TCP 网关联机测试 (9999)")
class TcpGatewayLiveTest {

    private static final String HOST = System.getProperty("tcp.live.host", "127.0.0.1");
    private static final int PORT = Integer.getInteger("tcp.live.port", 9999);

    @Test
    @DisplayName("ping / hello / login / join / game 命令")
    void gatewayCommands() throws Exception {
        assumeTrue(TcpFramingClient.isPortOpen(HOST, PORT),
                () -> "TCP gateway not listening on " + HOST + ":" + PORT);

        assertCommand("ping", "pong");
        assertCommand("hello", "Hello from TCP Server!");
        assertCommand("login:alice", "Login successful: alice");
        assertCommand("join:room-live", "room-live");
        assertCommand("game:heartbeat", "ok");
        assertCommand("match:quick", "queued");
    }

    @Test
    @DisplayName("协议心跳 0x01")
    void protocolHeartbeat() throws Exception {
        assumeTrue(TcpFramingClient.isPortOpen(HOST, PORT));

        try (TcpFramingClient client = new TcpFramingClient(HOST, PORT)) {
            client.drainWelcome();
            client.sendHeartbeat();
            TcpFramingClient.TcpFrame frame = client.recvFrame();
            assertNotNull(frame);
            assertTrue(frame.isHeartbeat());
        }
    }

    private static void assertCommand(String cmd, String expectedSubstring) throws Exception {
        try (TcpFramingClient client = new TcpFramingClient(HOST, PORT)) {
            client.drainWelcome();
            TcpFramingClient.TcpFrame reply = client.sendDataAndRecv(cmd);
            assertNotNull(reply, "no reply for " + cmd);
            assertTrue(reply.isData(), "expected data frame for " + cmd);
            assertTrue(reply.body().contains(expectedSubstring),
                    () -> "cmd=" + cmd + " body=" + reply.body());
        }
    }

    @Test
    @DisplayName("错误 auth 返回 0x04 JSON 信封")
    void authErrorEnvelope() throws Exception {
        assumeTrue(TcpFramingClient.isPortOpen(HOST, PORT));

        try (TcpFramingClient client = new TcpFramingClient(HOST, PORT)) {
            client.drainWelcome();
            client.sendData("auth:");
            TcpFramingClient.TcpFrame frame = client.recvFrame();
            assertNotNull(frame);
            assertEquals(TcpFraming.TYPE_ERROR, frame.type());
            assertTrue(frame.body().contains("\"code\""));
            assertTrue(frame.body().contains("401") || frame.body().contains("UNAUTHORIZED"),
                    () -> "expected auth error body=" + frame.body());
        }
    }
}
