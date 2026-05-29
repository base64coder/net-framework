package com.dtc.core.bootstrap.config;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class BootstrapConfigurationLoaderTest {

    @Test
    void joinYamlListTreatsNullElementsAsEmpty() {
        assertEquals("a,,c", BootstrapConfigurationLoader.joinYamlList(Arrays.asList("a", null, "c")));
        assertEquals("", BootstrapConfigurationLoader.joinYamlList(List.of()));
    }

    @Test
    void flattenYamlKeepsOtherKeysWhenListContainsNull() throws Exception {
        String yaml = """
                server:
                  name: app
                tags:
                  - one
                  -
                  - three
                """;
        Map<String, String> sink = new LinkedHashMap<>();
        try (ByteArrayInputStream in = new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8))) {
            sink.putAll(loadFlattenedYaml(in));
        }
        assertEquals("app", sink.get("server.name"));
        assertEquals("one,,three", sink.get("tags"));
        assertFalse(sink.isEmpty());
    }

    private static Map<String, String> loadFlattenedYaml(ByteArrayInputStream in) throws Exception {
        org.yaml.snakeyaml.Yaml yaml = new org.yaml.snakeyaml.Yaml();
        @SuppressWarnings("unchecked")
        Map<String, Object> root = yaml.load(in);
        Map<String, String> out = new LinkedHashMap<>();
        invokeFlatten(root, out);
        return out;
    }

    @SuppressWarnings("unchecked")
    private static void invokeFlatten(Map<String, Object> root, Map<String, String> out) throws Exception {
        var method = BootstrapConfigurationLoader.class.getDeclaredMethod(
                "flattenMapToStrings", Map.class, String.class, Map.class);
        method.setAccessible(true);
        method.invoke(null, root, "", out);
    }
}
