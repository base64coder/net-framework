package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class YamlConfigurationSupportTest {

    @Test
    void flattenYamlNestedScalarsAndNumbers() throws Exception {
        String yaml = """
                app:
                  name: demo
                  count: 42
                  active: true
                """;
        Map<String, String> flat = load(yaml);
        assertEquals("demo", flat.get("app.name"));
        assertEquals("42", flat.get("app.count"));
        assertEquals("true", flat.get("app.active"));
    }

    @Test
    void flattenYamlEmptyRootReturnsEmptyMap() throws Exception {
        assertTrue(load("").isEmpty());
    }

    @Test
    void flattenYamlNonMapRootReturnsEmptyMap() throws Exception {
        assertTrue(load("just-a-string").isEmpty());
    }

    @Test
    void flattenYamlInvalidYamlThrowsIOException() {
        byte[] broken = "key: [\n  - bad".getBytes(StandardCharsets.UTF_8);
        assertThrows(IOException.class, () -> YamlConfigurationSupport.flattenYaml(new ByteArrayInputStream(broken)));
    }

    @Test
    void flattenYamlRemovesNullLeaf() throws Exception {
        String yaml = """
                keep: value
                drop:
                """;
        Map<String, String> flat = load(yaml);
        assertEquals("value", flat.get("keep"));
        assertFalse(flat.containsKey("drop"));
    }

    @Test
    void isYamlFileRecognizesExtensions() {
        assertTrue(YamlConfigurationSupport.isYamlFile("application.yml"));
        assertTrue(YamlConfigurationSupport.isYamlFile("application.YAML"));
        assertFalse(YamlConfigurationSupport.isYamlFile("application.properties"));
    }

    @Test
    void joinYamlListHandlesNullElements() {
        assertEquals("a,,c", YamlConfigurationSupport.joinYamlList(java.util.Arrays.asList("a", null, "c")));
    }

    private static Map<String, String> load(String yaml) throws Exception {
        try (ByteArrayInputStream in = new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8))) {
            return YamlConfigurationSupport.flattenYaml(in);
        }
    }
}
