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
        assertEquals("a,,c", YamlConfigurationSupport.joinYamlList(Arrays.asList("a", null, "c")));
        assertEquals("", YamlConfigurationSupport.joinYamlList(List.of()));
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
        return YamlConfigurationSupport.flattenYaml(in);
    }
}
