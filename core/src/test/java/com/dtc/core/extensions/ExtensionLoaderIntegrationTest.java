package com.dtc.core.extensions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.dtc.core.bootstrap.config.ExtensionDescriptorLoader;
import com.dtc.core.extensions.model.ExtensionEvent;
import com.dtc.core.extensions.model.ExtensionMetadata;

/** 验证仓库各扩展目录下的 {@code extension.yml} 能被 {@link ExtensionLoader} 正确解析。 */
class ExtensionLoaderIntegrationTest {

    private static Path extensionsRoot;

    @BeforeAll
    static void resolveExtensionsRoot() {
        Path cwd = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Path candidate = cwd.resolve("extensions");
        if (!Files.isDirectory(candidate)) {
            candidate = cwd.getParent().resolve("extensions");
        }
        assertTrue(Files.isDirectory(candidate), "extensions folder not found from cwd: " + cwd);
        extensionsRoot = candidate;
    }

    @Test
    void loadAllEnabledExtensionsFromRepository() {
        ExtensionLoader loader = new ExtensionLoader();
        Collection<ExtensionEvent> events = loader.loadExtensions(extensionsRoot);

        Set<String> loadedIds = events.stream().map(ExtensionEvent::getExtensionId).collect(Collectors.toSet());
        assertEquals(
                Set.of("tcp-extension", "mqtt-extension", "websocket-extension", "udp-extension", "custom-extension"),
                loadedIds);
    }

    @ParameterizedTest
    @CsvSource({
            "tcp-extension, com.dtc.tcp.TcpExtension, 9999, TCP",
            "mqtt-extension, com.dtc.mqtt.MqttExtension, 1883, MQTT",
            "websocket-extension, com.dtc.ws.WebSocketExtension, 8082, WebSocket",
            "udp-extension, com.dtc.udp.UdpExtension, 9997, UDP",
            "custom-extension, com.dtc.custom.CustomProtocolExtension, 9999, CustomProtocol"
    })
    void extensionYmlProvidesExpectedMetadata(String folder, String mainClass, String port, String protocolName) {
        Path folderPath = extensionsRoot.resolve(folder);
        assertTrue(Files.isDirectory(folderPath), "missing extension dir: " + folderPath);
        assertTrue(Files.exists(folderPath.resolve("extension.yml")),
                "extension.yml missing in " + folderPath);

        ExtensionMetadata metadata = ExtensionDescriptorLoader.load(folderPath);
        assertNotNull(metadata, "failed to parse extension.yml in " + folder);
        assertEquals(folder, metadata.getId());
        assertEquals(mainClass, metadata.getMainClass());
        assertTrue(metadata.isEnabled());
        assertEquals(port, metadata.getConfigurationProperty("port"));
        assertEquals(protocolName, metadata.getConfigurationProperty("protocol-name"));

        ExtensionEvent event = new ExtensionLoader().loadSingleExtension(folderPath);
        assertNotNull(event, "ExtensionLoader should enable " + folder);
        assertEquals(metadata.getId(), event.getMetadata().getId());
        assertEquals(mainClass, event.getMetadata().getMainClass());
    }

    @Test
    void tcpExtensionYmlBooleanOptionsAreStrings() {
        ExtensionMetadata metadata = ExtensionDescriptorLoader.load(extensionsRoot.resolve("tcp-extension"));
        assertNotNull(metadata);
        Map<String, String> config = metadata.getConfiguration();
        assertEquals("true", config.get("keep-alive"));
        assertEquals("true", config.get("tcp-nodelay"));
    }

    @Test
    void disabledExtensionYmlIsSkippedByLoader() throws Exception {
        Path temp = Files.createTempDirectory("ext-disabled");
        try {
            Path folder = temp.resolve("tcp-extension");
            Files.createDirectories(folder);
            Files.writeString(folder.resolve("extension.yml"), """
                    id: tcp-extension
                    name: TCP
                    version: 1.0.0
                    main-class: com.dtc.tcp.TcpExtension
                    configuration:
                      enabled: false
                      port: "1"
                    """);
            assertNotNull(ExtensionDescriptorLoader.load(folder));
            org.junit.jupiter.api.Assertions.assertNull(new ExtensionLoader().loadSingleExtension(folder));
        } finally {
            Files.walk(temp)
                    .sorted(java.util.Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (Exception ignored) {
                        }
                    });
        }
    }
}
