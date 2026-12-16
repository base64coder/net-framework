package com.dtc.core.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.bootstrap.ioc.GuiceApplicationContexts;
import com.dtc.core.messaging.fixture.scan.ScanTestTcpHandler;
import com.dtc.framework.context.GuiceApplicationContext;
import com.google.inject.AbstractModule;

@DisplayName("MessageHandlerRegistry 扫描与路由")
class MessageHandlerRegistryScanTest {

    @Test
    @DisplayName("扫描 @MessageHandler 并精确匹配 ping")
    void scanAndFindPingHandler() {
        GuiceApplicationContext context = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
            }
        });

        MessageHandlerRegistry registry = new MessageHandlerRegistry();
        ClassLoader classLoader = MessageHandlerRegistryScanTest.class.getClassLoader();
        registry.scanAndRegister(
                context.getInjector(),
                ScanTestTcpHandler.class.getPackageName(),
                classLoader);

        assertEquals(1, registry.getProtocolCount());

        MessageHandlerRegistry.HandlerMethod handler = registry.findHandler("TCP", "ping");
        assertNotNull(handler, "ping handler should be registered");
    }
}
