package com.dtc.core.messaging.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.bootstrap.ioc.GuiceApplicationContexts;
import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.fixture.game.GatewayGameTcpHandler;
import com.dtc.core.messaging.tcp.TcpTestSupport;
import com.dtc.core.network.tcp.TcpFraming;
import com.dtc.framework.context.GuiceApplicationContext;
import com.google.inject.AbstractModule;

import io.netty.channel.embedded.EmbeddedChannel;

@DisplayName("TcpMessageHandler 嵌入式游戏网关流程")
class TcpMessageHandlerEmbeddedTest {

    private MessageHandlerRegistry registry;
    private TcpMessageHandler handler;

    @BeforeEach
    void setUp() {
        GuiceApplicationContext context = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
            }
        });
        registry = new MessageHandlerRegistry();
        registry.scanAndRegister(
                context.getInjector(),
                GatewayGameTcpHandler.class.getPackageName(),
                GatewayGameTcpHandler.class.getClassLoader());
        handler = TcpTestSupport.createTcpMessageHandler(registry);
    }

    @Test
    @DisplayName("game:heartbeat 返回 ok")
    void heartbeat() {
        EmbeddedChannel channel = TcpTestSupport.newChannel();
        TcpTestSupport.dispatch(handler, channel, "game:heartbeat");
        assertEquals("ok", TcpTestSupport.readOutboundDataBody(channel));
    }

    @Test
    @DisplayName("join:room-1 返回 JSON 信封")
    void joinRoom() {
        EmbeddedChannel channel = TcpTestSupport.newChannel();
        TcpTestSupport.dispatch(handler, channel, "join:room-1");
        String body = TcpTestSupport.readOutboundDataBody(channel);
        assertTrue(body.contains("\"code\""));
        assertTrue(body.contains("room-1"));
    }

    @Test
    @DisplayName("auth: 空 token 返回 0x04 错误帧")
    void authInvalidToken() {
        EmbeddedChannel channel = TcpTestSupport.newChannel();
        TcpTestSupport.dispatch(handler, channel, "auth:");
        assertEquals(TcpFraming.TYPE_ERROR, TcpTestSupport.readOutboundType(channel));
    }

    @Test
    @DisplayName("未注册命令走 Echo 默认")
    void echoFallback() {
        EmbeddedChannel channel = TcpTestSupport.newChannel();
        TcpTestSupport.dispatch(handler, channel, "unknown-x");
        assertEquals("Echo: unknown-x", TcpTestSupport.readOutboundDataBody(channel));
    }

    @Test
    @DisplayName("心跳帧 0x01 回 ACK")
    void nettyHeartbeat() {
        EmbeddedChannel channel = TcpTestSupport.newChannel();
        TcpTestSupport.dispatch(handler, channel, TcpTestSupport.heartbeatEvent(channel));
        assertEquals(TcpFraming.TYPE_HEARTBEAT, TcpTestSupport.readOutboundType(channel));
    }

    @Test
    @DisplayName("match:quick 返回队列 JSON 字符串")
    void matchQuick() {
        EmbeddedChannel channel = TcpTestSupport.newChannel();
        TcpTestSupport.dispatch(handler, channel, "match:quick");
        assertEquals("{\"queued\":true,\"mode\":\"quick\"}", TcpTestSupport.readOutboundDataBody(channel));
    }
}
