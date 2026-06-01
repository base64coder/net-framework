package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BootstrapConfigurationLoaderAdvancedTest {

    @TempDir
    Path configDir;

    @Test
    void profileYamlOverridesBaseInConfFolder() throws Exception {
        Files.writeString(configDir.resolve("application.yml"), "feature:\n  mode: base\n");
        Files.writeString(configDir.resolve("application-dev.yml"), "feature:\n  mode: dev\n");

        String previous = System.getProperty("app.profile");
        try {
            System.setProperty("app.profile", "dev");
            Map<String, String> sink = new LinkedHashMap<>();
            BootstrapConfigurationLoader.loadFlatInto(
                    ServerConfiguration.builder().serverName("p").configFolder(configDir.toString()).build(),
                    sink);
            assertEquals("dev", sink.get("feature.mode"));
        } finally {
            if (previous == null) {
                System.clearProperty("app.profile");
            } else {
                System.setProperty("app.profile", previous);
            }
        }
    }

    @Test
    void ignoresNonYamlFilesInConfFolder() throws Exception {
        Files.writeString(configDir.resolve("application.properties"), "ignored=true\n");
        Map<String, String> sink = new LinkedHashMap<>();
        BootstrapConfigurationLoader.loadFlatInto(
                ServerConfiguration.builder().serverName("p").configFolder(configDir.toString()).build(),
                sink);
        assertTrue(sink.isEmpty() || !sink.containsKey("ignored"));
    }

    @Test
    void corruptYamlInConfFolderDoesNotFailLoad() throws Exception {
        Files.writeString(configDir.resolve("application.yml"), "broken: [");
        Map<String, String> sink = new LinkedHashMap<>();
        BootstrapConfigurationLoader.loadFlatInto(
                ServerConfiguration.builder().serverName("p").configFolder(configDir.toString()).build(),
                sink);
        assertTrue(sink.isEmpty() || sink.containsKey("dtc.services.tcp.port"));
    }
}
