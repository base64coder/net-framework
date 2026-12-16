package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class ConfigurationRefreshRegistryTest {

    @Test
    void refreshAllRunsRegisteredTasks() {
        ConfigurationRefreshRegistry registry = new ConfigurationRefreshRegistry();
        AtomicInteger counter = new AtomicInteger();
        registry.register(counter::incrementAndGet);
        registry.register(counter::incrementAndGet);
        registry.refreshAll();
        assertEquals(2, counter.get());
        assertEquals(2, registry.size());
    }

    @Test
    void refreshAllContinuesWhenTaskFails() {
        ConfigurationRefreshRegistry registry = new ConfigurationRefreshRegistry();
        AtomicInteger counter = new AtomicInteger();
        registry.register(() -> {
            throw new RuntimeException("boom");
        });
        registry.register(counter::incrementAndGet);
        registry.refreshAll();
        assertEquals(1, counter.get());
    }
}
