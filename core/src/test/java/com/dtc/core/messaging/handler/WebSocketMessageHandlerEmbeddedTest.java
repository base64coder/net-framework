package com.dtc.core.messaging.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.ProtocolTestSupport;
import com.dtc.core.messaging.fixture.websocket.GatewayWebSocketHandler;

import io.netty.channel.embedded.EmbeddedChannel;

@DisplayName("WebSocketMessageHandler 嵌入式网关流程")
class WebSocketMessageHandlerEmbeddedTest {

    private WebSocketMessageHandler handler;

    @BeforeEach
    void setUp() {
        MessageHandlerRegistry registry = ProtocolTestSupport.scanRegistry(GatewayWebSocketHandler.class);
        handler = ProtocolTestSupport.createWebSocketHandler(registry);
    }

    @Test
    @DisplayName("ping 返回 pong")
    void ping() {
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();
        handler.handleMessage(ProtocolTestSupport.webSocketEvent(channel, "ping"));
        channel.runPendingTasks();
        assertEquals("pong", ProtocolTestSupport.readOutboundText(channel));
    }

    @Test
    @DisplayName("hello 返回欢迎语")
    void hello() {
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();
        handler.handleMessage(ProtocolTestSupport.webSocketEvent(channel, "hello"));
        channel.runPendingTasks();
        assertEquals("Hello from WebSocket Gateway!", ProtocolTestSupport.readOutboundText(channel));
    }

    @Test
    @DisplayName("game:heartbeat 返回 ok")
    void heartbeat() {
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();
        handler.handleMessage(ProtocolTestSupport.webSocketEvent(channel, "game:heartbeat"));
        channel.runPendingTasks();
        assertEquals("ok", ProtocolTestSupport.readOutboundText(channel));
    }

    @Test
    @DisplayName("未注册命令走默认 Echo")
    void echoFallback() {
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();
        handler.handleMessage(ProtocolTestSupport.webSocketEvent(channel, "unknown-ws"));
        channel.runPendingTasks();
        String reply = ProtocolTestSupport.readOutboundText(channel);
        assertNotNull(reply);
        assertTrue(reply.contains("unknown-ws"));
    }
}
