package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dtc.core.extensions.model.ExtensionMetadata;

class ExtensionDescriptorLoaderTest {

    @TempDir
    Path extensionDir;

    @Test
    void loadExtensionYaml() throws Exception {
        Files.writeString(extensionDir.resolve("extension.yml"), """
                id: tcp-extension
                name: TCP Protocol Extension
                version: 1.0.0
                priority: 80
                start-priority: 800
                main-class: com.dtc.tcp.TcpExtension
                configuration:
                  enabled: true
                  port: "9999"
                """);

        ExtensionMetadata metadata = ExtensionDescriptorLoader.load(extensionDir);
        assertNotNull(metadata);
        assertEquals("tcp-extension", metadata.getId());
        assertEquals("9999", metadata.getConfigurationProperty("port"));
        assertEquals(800, metadata.getStartPriority());
    }

    @Test
    void loadExtensionYamlWhenDisabled() throws Exception {
        Files.writeString(extensionDir.resolve("extension.yml"), """
                id: x
                name: X
                version: 1.0.0
                configuration:
                  enabled: false
                """);
        ExtensionMetadata metadata = ExtensionDescriptorLoader.load(extensionDir);
        assertNotNull(metadata);
        assertFalse(metadata.isEnabled());
    }

    @Test
    void loadReturnsNullWhenDescriptorMissing() {
        assertNull(ExtensionDescriptorLoader.load(extensionDir));
    }

    @Test
    void loadReturnsNullWhenRequiredFieldsMissing() throws Exception {
        Files.writeString(extensionDir.resolve("extension.yml"), "name: only-name\n");
        assertNull(ExtensionDescriptorLoader.load(extensionDir));
    }

    @Test
    void loadPrefersExtensionYamlOverYamlVariant() throws Exception {
        Files.writeString(extensionDir.resolve("extension.yaml"), """
                id: from-yaml
                name: Y
                version: 1.0.0
                """);
        Files.writeString(extensionDir.resolve("extension.yml"), """
                id: from-yml
                name: Y
                version: 1.0.0
                """);
        ExtensionMetadata metadata = ExtensionDescriptorLoader.load(extensionDir);
        assertNotNull(metadata);
        assertEquals("from-yml", metadata.getId());
    }

    @Test
    void loadExtensionConfigurationNestedKeys() throws Exception {
        Files.writeString(extensionDir.resolve("extension.yml"), """
                id: mqtt
                name: MQTT
                version: 2.0.0
                extension.configuration.broker: localhost
                priority: not-a-number
                """);
        ExtensionMetadata metadata = ExtensionDescriptorLoader.load(extensionDir);
        assertNotNull(metadata);
        assertEquals("localhost", metadata.getConfigurationProperty("broker"));
        assertEquals(100, metadata.getPriority());
    }

    @Test
    void loadReturnsNullOnInvalidYaml() throws Exception {
        Files.writeString(extensionDir.resolve("extension.yml"), "id: [\n  broken");
        assertNull(ExtensionDescriptorLoader.load(extensionDir));
    }
}
