package com.dtc.core.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.bootstrap.ioc.GuiceApplicationContexts;
import com.dtc.core.messaging.fixture.game.GatewayGameTcpHandler;
import com.dtc.core.messaging.fixture.routing.GatewayRoutingTcpHandler;
import com.dtc.framework.context.GuiceApplicationContext;
import com.google.inject.AbstractModule;

@DisplayName("MessageHandlerRegistry 游戏网关路由")
class MessageHandlerRegistryRoutingTest {

    private MessageHandlerRegistry registry;

    @BeforeEach
    void setUp() {
        GuiceApplicationContext context = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
            }
        });
        registry = new MessageHandlerRegistry();
        ClassLoader cl = GatewayRoutingTcpHandler.class.getClassLoader();
        registry.scanAndRegister(context.getInjector(), GatewayRoutingTcpHandler.class.getPackageName(), cl);
    }

    @Test
    @DisplayName("精确路由优先于默认")
    void exactRouteWins() throws Exception {
        MessageHandlerRegistry.HandlerMethod handler = registry.findHandler("TCP", "exact");
        assertNotNull(handler);
        assertEquals("route:exact", handler.invoke(null, "exact"));
    }

    @Test
    @DisplayName("prefix:* 前缀匹配")
    void prefixRoute() throws Exception {
        MessageHandlerRegistry.HandlerMethod handler = registry.findHandler("TCP", "prefix:room-9");
        assertNotNull(handler);
        assertEquals("route:prefix", handler.invoke(null, "prefix:room-9"));
    }

    @Test
    @DisplayName("正则路由 login: 与 join:")
    void regexRoute() throws Exception {
        MessageHandlerRegistry.HandlerMethod handler = registry.findHandler("TCP", "regex:abc");
        assertNotNull(handler);
        assertEquals("route:regex", handler.invoke(null, "regex:abc"));
    }

    @Test
    @DisplayName("默认路由按 priority 取最高优先级（数值小优先）")
    void defaultRouteUsesHighestPriority() throws Exception {
        MessageHandlerRegistry.HandlerMethod handler = registry.findHandler("TCP", "unknown-cmd");
        assertNotNull(handler);
        assertEquals("route:default-high", handler.invoke(null, "unknown-cmd"));
    }

    @Test
    @DisplayName("游戏命令 join: / auth: / match: 可注册")
    void gameGatewayHandlersRegistered() {
        GuiceApplicationContext context = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
            }
        });
        MessageHandlerRegistry gameRegistry = new MessageHandlerRegistry();
        gameRegistry.scanAndRegister(
                context.getInjector(),
                GatewayGameTcpHandler.class.getPackageName(),
                GatewayGameTcpHandler.class.getClassLoader());

        assertNotNull(gameRegistry.findHandler("TCP", "game:heartbeat"));
        assertNotNull(gameRegistry.findHandler("TCP", "join:room-1"));
        assertNotNull(gameRegistry.findHandler("TCP", "auth:tok-xyz"));
        assertNotNull(gameRegistry.findHandler("TCP", "match:quick"));
        assertNotNull(gameRegistry.findHandler("TCP", "api:balance"));
    }

    @Test
    @DisplayName("UDP / WebSocket / MQTT / Custom 注解路由可注册")
    void multiProtocolHandlersRegistered() {
        GuiceApplicationContext context = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
            }
        });
        MessageHandlerRegistry multi = new MessageHandlerRegistry();
        multi.scanAndRegister(context.getInjector(), "com.dtc.core.messaging.fixture", multi.getClass().getClassLoader());

        assertNotNull(multi.findHandler("UDP", "ping"));
        assertNotNull(multi.findHandler("WebSocket", "game:heartbeat"));
        assertNotNull(multi.findMqttHandler("PUBLISH", "game/cmd"));
        assertNotNull(multi.findHandler("Custom", "HELLO"));
    }
}
