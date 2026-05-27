package com.dtc.core.bootstrap.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;

/**
 * 启动时从类路径与 {@link ServerConfiguration#getConfigFolder()} 加载 application*.yml / .properties，
 * 合并为与 {@link EnhancedConfigurationService} 一致的平面键（点分隔），后加载的条目覆盖先加载的条目。
 */
public final class BootstrapConfigurationLoader {

    private static final Logger log = LoggerFactory.getLogger(BootstrapConfigurationLoader.class);

    private BootstrapConfigurationLoader() {
    }

    /**
     * 将配置写入 {@code sink}（不清空 sink；由调用方决定是否在加载前清空）。
     */
    public static void loadFlatInto(@NotNull ServerConfiguration serverConfiguration,
                                    @NotNull Map<String, String> sink) {
        String profile = System.getProperty("app.profile",
                System.getenv().getOrDefault("APP_PROFILE", "dev"));
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        if (cl == null) {
            cl = BootstrapConfigurationLoader.class.getClassLoader();
        }

        Map<String, String> merged = new LinkedHashMap<>();
        mergeYamlFile("application.yml", serverConfiguration, cl, merged);
        mergeYamlFile("application-" + profile + ".yml", serverConfiguration, cl, merged);
        mergePropertiesFile("application.properties", serverConfiguration, cl, merged);
        mergePropertiesFile("application-" + profile + ".properties", serverConfiguration, cl, merged);
        sink.putAll(merged);
    }

    private static void mergeYamlFile(String fileName, ServerConfiguration serverConfiguration,
                                      ClassLoader classLoader, Map<String, String> sink) {
        Map<String, String> chunk = new LinkedHashMap<>();
        loadYamlFromClasspath(fileName, classLoader, chunk);
        loadYamlFromPath(serverConfiguration.getConfigFolder().resolve(fileName), chunk);
        sink.putAll(chunk);
    }

    private static void mergePropertiesFile(String fileName, ServerConfiguration serverConfiguration,
                                            ClassLoader classLoader, Map<String, String> sink) {
        Map<String, String> chunk = new LinkedHashMap<>();
        loadPropertiesFromClasspath(fileName, classLoader, chunk);
        loadPropertiesFromPath(serverConfiguration.getConfigFolder().resolve(fileName), chunk);
        sink.putAll(chunk);
    }

    private static void loadYamlFromClasspath(String fileName, ClassLoader classLoader, Map<String, String> sink) {
        try (InputStream is = classLoader.getResourceAsStream(fileName)) {
            if (is != null) {
                sink.putAll(flattenYaml(is));
                log.debug("Loaded YAML from classpath: {}", fileName);
            }
        } catch (Exception e) {
            log.warn("Failed to load YAML from classpath: {}", fileName, e);
        }
    }

    private static void loadYamlFromPath(Path path, Map<String, String> sink) {
        try {
            if (!Files.exists(path)) {
                return;
            }
            try (InputStream fis = Files.newInputStream(path)) {
                sink.putAll(flattenYaml(fis));
                log.debug("Loaded YAML from path: {}", path);
            }
        } catch (Exception e) {
            log.warn("Failed to load YAML from path: {}", path, e);
        }
    }

    private static void loadPropertiesFromClasspath(String fileName, ClassLoader classLoader, Map<String, String> sink) {
        try (InputStream is = classLoader.getResourceAsStream(fileName)) {
            if (is != null) {
                Properties props = new Properties();
                props.load(is);
                putAllStringProps(props, sink);
                log.debug("Loaded properties from classpath: {}", fileName);
            }
        } catch (Exception e) {
            log.warn("Failed to load properties from classpath: {}", fileName, e);
        }
    }

    private static void loadPropertiesFromPath(Path path, Map<String, String> sink) {
        try {
            if (!Files.exists(path)) {
                return;
            }
            try (InputStream fis = Files.newInputStream(path)) {
                Properties props = new Properties();
                props.load(fis);
                putAllStringProps(props, sink);
                log.debug("Loaded properties from path: {}", path);
            }
        } catch (Exception e) {
            log.warn("Failed to load properties from path: {}", path, e);
        }
    }

    private static void putAllStringProps(Properties props, Map<String, String> sink) {
        for (String key : props.stringPropertyNames()) {
            sink.put(key, props.getProperty(key));
        }
    }

    private static Map<String, String> flattenYaml(InputStream is) throws IOException {
        try {
            org.yaml.snakeyaml.Yaml yaml = new org.yaml.snakeyaml.Yaml();
            Object obj = yaml.load(is);
            if (obj == null) {
                return new HashMap<>();
            }
            if (obj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = (Map<String, Object>) obj;
                Map<String, String> out = new HashMap<>();
                flattenMapToStrings(map, "", out);
                return out;
            }
            log.warn("YAML root is not a map, got: {}", obj.getClass().getName());
            return new HashMap<>();
        } catch (Exception e) {
            log.error("Failed to parse YAML", e);
            return new HashMap<>();
        }
    }

    private static void flattenMapToStrings(Map<String, Object> map, String prefix, Map<String, String> result) {
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            String fullKey = prefix.isEmpty() ? key : prefix + "." + key;
            if (value instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nestedMap = (Map<String, Object>) value;
                flattenMapToStrings(nestedMap, fullKey, result);
            } else if (value instanceof List) {
                @SuppressWarnings("unchecked")
                List<Object> list = (List<Object>) value;
                result.put(fullKey, joinYamlList(list));
            } else if (value == null) {
                result.remove(fullKey);
            } else {
                result.put(fullKey, stringifyYamlScalar(value));
            }
        }
    }

    private static String stringifyYamlScalar(Object value) {
        if (value instanceof String s) {
            return s;
        }
        return value.toString();
    }

    /**
     * SnakeYAML 列表项可能为 null（YAML {@code ~} 或空位）；避免 {@code Object::toString} 触发 NPE。
     */
    static String joinYamlList(@NotNull List<Object> list) {
        return String.join(",",
                list.stream()
                        .map(element -> element == null ? "" : element.toString())
                        .toArray(String[]::new));
    }
}
