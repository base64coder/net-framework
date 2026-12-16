package com.dtc.core.messaging.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.ProtocolTestSupport;
import com.dtc.core.messaging.fixture.custom.GatewayCustomHandler;

import io.netty.channel.embedded.EmbeddedChannel;

@DisplayName("CustomMessageHandler 嵌入式网关流程")
class CustomMessageHandlerEmbeddedTest {

    private CustomMessageHandler handler;

    @BeforeEach
    void setUp() {
        MessageHandlerRegistry registry = ProtocolTestSupport.scanRegistry(GatewayCustomHandler.class);
        handler = ProtocolTestSupport.createCustomHandler(registry);
    }

    @Test
    @DisplayName("HELLO JSON 命中注解处理器")
    void helloJson() {
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();
        handler.handleMessage(ProtocolTestSupport.customEvent(channel,
                "{\"type\":\"HELLO\",\"data\":\"client-1\"}"));
        channel.runPendingTasks();
        String reply = ProtocolTestSupport.readOutboundText(channel);
        assertNotNull(reply);
        assertTrue(reply.contains("Hello from Custom Gateway!"));
    }

    @Test
    @DisplayName("DATA JSON 返回 processed 前缀")
    void dataJson() {
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();
        handler.handleMessage(ProtocolTestSupport.customEvent(channel,
                "{\"type\":\"DATA\",\"data\":\"payload-1\"}"));
        channel.runPendingTasks();
        String reply = ProtocolTestSupport.readOutboundText(channel);
        assertNotNull(reply);
        assertTrue(reply.contains("processed:payload-1"));
    }

    @Test
    @DisplayName("未知 type 走默认 ERROR 响应")
    void unknownType() {
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();
        handler.handleMessage(ProtocolTestSupport.customEvent(channel,
                "{\"type\":\"UNKNOWN\",\"data\":\"x\"}"));
        channel.runPendingTasks();
        String reply = ProtocolTestSupport.readOutboundText(channel);
        assertNotNull(reply);
        assertTrue(reply.contains("ERROR") || reply.contains("Unknown"));
    }
}
