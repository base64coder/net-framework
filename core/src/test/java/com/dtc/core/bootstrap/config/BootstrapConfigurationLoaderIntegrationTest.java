package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BootstrapConfigurationLoaderIntegrationTest {

    @TempDir
    Path configDir;

    @Test
    void loadFlatIntoMergesConfFolderOverridesClasspath(@TempDir Path unused) throws Exception {
        Files.writeString(configDir.resolve("application.yml"), """
                dtc:
                  services:
                    tcp:
                      port: 5555
                """);

        Map<String, String> sink = new LinkedHashMap<>();
        BootstrapConfigurationLoader.loadFlatInto(
                ServerConfiguration.builder().serverName("loader").configFolder(configDir.toString()).build(),
                sink);

        assertTrue(sink.size() > 0);
        assertEquals("5555", sink.get("dtc.services.tcp.port"));
    }

    @Test
    void resolveActiveProfileFromSystemProperty() {
        String previous = System.getProperty("app.profile");
        try {
            System.setProperty("app.profile", "prod");
            assertEquals("prod", BootstrapConfigurationLoader.resolveActiveProfile());
        } finally {
            if (previous == null) {
                System.clearProperty("app.profile");
            } else {
                System.setProperty("app.profile", previous);
            }
        }
    }

    @Test
    void joinYamlListDelegatesToSupport() {
        assertEquals("1,2", BootstrapConfigurationLoader.joinYamlList(java.util.List.of(1, 2)));
    }
}
