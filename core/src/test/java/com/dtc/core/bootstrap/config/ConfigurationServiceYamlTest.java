package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConfigurationServiceYamlTest {

    private ConfigurationService configurationService;

    @BeforeEach
    void setUp() {
        ServerConfiguration serverConfig = ServerConfiguration.builder()
                .serverName("test-server")
                .configFolder("target/test-config")
                .build();
        configurationService = new ConfigurationService(serverConfig, new ConfigurationRefreshRegistry(), true);
    }

    @Test
    void getActiveProfileIsNotBlank() {
        assertNotNull(configurationService.getActiveProfile());
    }

    @Test
    void isProfileActive() {
        String activeProfile = configurationService.getActiveProfile();
        assertTrue(configurationService.isProfileActive(activeProfile));
        assertFalse(configurationService.isProfileActive("nonexistent-profile"));
    }
}
