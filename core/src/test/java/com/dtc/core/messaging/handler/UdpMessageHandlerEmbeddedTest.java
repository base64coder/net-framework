package com.dtc.core.messaging.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.ProtocolTestSupport;
import com.dtc.core.messaging.fixture.udp.GatewayUdpHandler;

@DisplayName("UdpMessageHandler 嵌入式网关流程")
class UdpMessageHandlerEmbeddedTest {

    private UdpMessageHandler handler;

    @BeforeEach
    void setUp() {
        MessageHandlerRegistry registry = ProtocolTestSupport.scanRegistry(GatewayUdpHandler.class);
        handler = ProtocolTestSupport.createUdpHandler(registry);
    }

    @Test
    @DisplayName("ping 返回 pong")
    void ping() {
        ProtocolTestSupport.UdpTestChannel udp = ProtocolTestSupport.newUdpChannel();
        InetSocketAddress sender = new InetSocketAddress("127.0.0.1", 5555);
        handler.handleMessage(ProtocolTestSupport.udpEvent(udp.channel(), "ping", sender));
        assertEquals("pong", ProtocolTestSupport.readUdpReply(udp));
    }

    @Test
    @DisplayName("hello 返回网关欢迎语")
    void hello() {
        ProtocolTestSupport.UdpTestChannel udp = ProtocolTestSupport.newUdpChannel();
        InetSocketAddress sender = new InetSocketAddress("127.0.0.1", 5556);
        handler.handleMessage(ProtocolTestSupport.udpEvent(udp.channel(), "hello", sender));
        assertEquals("Hello from UDP Gateway!", ProtocolTestSupport.readUdpReply(udp));
    }

    @Test
    @DisplayName("cmd:* 前缀路由")
    void commandPrefix() {
        ProtocolTestSupport.UdpTestChannel udp = ProtocolTestSupport.newUdpChannel();
        InetSocketAddress sender = new InetSocketAddress("127.0.0.1", 5557);
        handler.handleMessage(ProtocolTestSupport.udpEvent(udp.channel(), "cmd:reload", sender));
        assertEquals("cmd:reload", ProtocolTestSupport.readUdpReply(udp));
    }

    @Test
    @DisplayName("未注册命令走 Echo 默认")
    void echoFallback() {
        ProtocolTestSupport.UdpTestChannel udp = ProtocolTestSupport.newUdpChannel();
        InetSocketAddress sender = new InetSocketAddress("127.0.0.1", 5558);
        handler.handleMessage(ProtocolTestSupport.udpEvent(udp.channel(), "unknown-udp", sender));
        String reply = ProtocolTestSupport.readUdpReply(udp);
        assertNotNull(reply);
        assertTrue(reply.contains("unknown-udp"));
    }
}
