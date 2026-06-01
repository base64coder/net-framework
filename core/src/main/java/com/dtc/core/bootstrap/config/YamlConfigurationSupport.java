package com.dtc.core.bootstrap.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.Yaml;

import com.dtc.api.annotations.NotNull;

/**
 * YAML（.yml / .yaml）解析与平面键展平。
 */
public final class YamlConfigurationSupport {

    private static final Logger log = LoggerFactory.getLogger(YamlConfigurationSupport.class);

    private YamlConfigurationSupport() {
    }

    @NotNull
    public static Map<String, String> flattenYaml(@NotNull InputStream input) throws IOException {
        try {
            Yaml yaml = new Yaml();
            Object root = yaml.load(input);
            if (root == null) {
                return new HashMap<>();
            }
            if (!(root instanceof Map)) {
                log.warn("YAML root is not a map, got: {}", root.getClass().getName());
                return new HashMap<>();
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) root;
            Map<String, String> flat = new HashMap<>();
            flattenMapToStrings(map, "", flat);
            return flat;
        } catch (RuntimeException e) {
            throw new IOException("Failed to parse YAML", e);
        }
    }

    static void flattenMapToStrings(@NotNull Map<String, Object> map,
                                    @NotNull String prefix,
                                    @NotNull Map<String, String> result) {
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            String fullKey = prefix.isEmpty() ? key : prefix + "." + key;
            if (value instanceof Map<?, ?> nested) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nestedMap = (Map<String, Object>) nested;
                flattenMapToStrings(nestedMap, fullKey, result);
            } else if (value instanceof List<?> list) {
                result.put(fullKey, joinYamlList(list));
            } else if (value == null) {
                result.remove(fullKey);
            } else {
                result.put(fullKey, stringifyScalar(value));
            }
        }
    }

    private static String stringifyScalar(@NotNull Object value) {
        if (value instanceof String s) {
            return s;
        }
        if (value instanceof Boolean || value instanceof Number) {
            return value.toString();
        }
        return value.toString();
    }

    /**
     * SnakeYAML 列表项可能为 null；避免 NPE。
     */
    @NotNull
    public static String joinYamlList(@NotNull List<?> list) {
        return String.join(",",
                list.stream()
                        .map(element -> element == null ? "" : element.toString())
                        .toArray(String[]::new));
    }

    public static boolean isYamlFile(@NotNull String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        return lower.endsWith(".yml") || lower.endsWith(".yaml");
    }
}
