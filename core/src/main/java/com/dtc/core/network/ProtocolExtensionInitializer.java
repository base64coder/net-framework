package com.dtc.core.network;

import com.dtc.api.annotations.NotNull;
import com.google.inject.Injector;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 协议扩展初始化器：按运行时配置注册各协议的 Request/Response 扩展。
 */
@Singleton
public class ProtocolExtensionInitializer {

    private static final Logger log = LoggerFactory.getLogger(ProtocolExtensionInitializer.class);

    private final ProtocolExtensionRegistry registry;
    private final Injector injector;

    @Inject
    public ProtocolExtensionInitializer(
            @NotNull ProtocolExtensionRegistry registry,
            @NotNull Injector injector) {
        this.registry = registry;
        this.injector = injector;
        initialize();
    }

    private void initialize() {
        log.info("Initializing protocol extensions (game-gateway: HTTP stack omitted by default)...");
        // TCP / UDP / WebSocket / MQTT 等扩展可在后续通过 SPI 或显式注册接入
        log.info("Protocol extensions initialized");
    }
}
