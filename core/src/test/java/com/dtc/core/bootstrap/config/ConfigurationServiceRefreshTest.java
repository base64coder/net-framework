package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationServiceRefreshTest {

    @TempDir
    Path configDir;

    @Test
    void reloadConfigurationRefreshesRefreshScopeBeans() throws Exception {
        Path yaml = configDir.resolve("application.yml");
        Files.writeString(yaml, """
                dtc:
                  services:
                    tcp:
                      port: 1111
                """);

        ConfigurationRefreshRegistry refreshRegistry = new ConfigurationRefreshRegistry();
        ConfigurationService configurationService = new ConfigurationService(
                ServerConfiguration.builder().serverName("test").configFolder(configDir.toString()).build(),
                refreshRegistry,
                true);
        TcpServiceConfiguration tcp = ConfigurationPropertiesBinder.bind(configurationService, TcpServiceConfiguration.class);
        refreshRegistry.register(() -> ConfigurationPropertiesBinder.rebind(configurationService, tcp, TcpServiceConfiguration.class));

        assertEquals(1111, tcp.getPort());

        Files.writeString(yaml, """
                dtc:
                  services:
                    tcp:
                      port: 2222
                """);
        configurationService.reloadConfiguration();
        assertEquals(2222, tcp.getPort());
    }
}
