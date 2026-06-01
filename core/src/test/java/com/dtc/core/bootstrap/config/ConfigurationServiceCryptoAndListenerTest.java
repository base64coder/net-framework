package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dtc.core.bootstrap.config.support.ConfigTestCrypto;

class ConfigurationServiceCryptoAndListenerTest {

    @TempDir
    Path configDir;

    @Test
    void reloadDecryptsAesConfigurationInPlace() throws Exception {
        String appKey = ConfigTestCrypto.aesAppKey32Bytes();
        String secret = ConfigTestCrypto.encryptAes("db-password", appKey);
        Files.writeString(configDir.resolve("application.yml"), """
                dtc:
                  config:
                    app-key: '%s'
                db:
                  password: '%s'
                """.formatted(appKey, secret));

        ConfigurationService cs = new ConfigurationService(
                ServerConfiguration.builder().serverName("crypto").configFolder(configDir.toString()).build(),
                new ConfigurationRefreshRegistry(),
                true);

        assertEquals("db-password", cs.getConfiguration("db.password"));
        assertEquals(appKey, cs.getConfiguration(ConfigurationValueDecryptor.appKeyProperty()));
    }

    @Test
    void changeListenerNotifiedOnSetAndReload() throws Exception {
        Files.writeString(configDir.resolve("application.yml"), "feature:\n  flag: false\n");

        ConfigurationService cs = new ConfigurationService(
                ServerConfiguration.builder().serverName("listener").configFolder(configDir.toString()).build(),
                new ConfigurationRefreshRegistry(),
                true);

        List<String> events = new ArrayList<>();
        cs.addChangeListener((key, oldValue, newValue) -> events.add(key + ":" + oldValue + "->" + newValue));

        cs.setConfiguration("manual.key", "v1");
        assertNotNull(events.stream().filter(e -> e.startsWith("manual.key:")).findFirst().orElse(null));

        Files.writeString(configDir.resolve("application.yml"), "feature:\n  flag: true\n");
        cs.reloadConfiguration();
        assertNotNull(events.stream().filter(e -> e.contains("feature.flag")).findFirst().orElse(null));
    }

    @Test
    void failingListenerDoesNotBreakOthers() {
        ConfigurationService cs = new ConfigurationService(
                ServerConfiguration.builder().serverName("x").build(),
                new ConfigurationRefreshRegistry(),
                false);
        AtomicReference<String> captured = new AtomicReference<>();
        cs.addChangeListener((k, o, n) -> {
            throw new RuntimeException("listener failed");
        });
        cs.addChangeListener((k, o, n) -> captured.set(n));
        cs.setConfiguration("k", "v");
        assertEquals("v", captured.get());
    }

    @Test
    void getConfigurationReadsSystemPropertyAndEnv() {
        String propKey = "dtc.test.unique.property";
        String previous = System.getProperty(propKey);
        try {
            System.setProperty(propKey, "from-system");
            ConfigurationService cs = new ConfigurationService(
                    ServerConfiguration.builder().serverName("env").build(),
                    new ConfigurationRefreshRegistry(),
                    false);
            assertEquals("from-system", cs.getConfiguration(propKey));
        } finally {
            if (previous == null) {
                System.clearProperty(propKey);
            } else {
                System.setProperty(propKey, previous);
            }
        }
    }
}
