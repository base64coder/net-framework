package com.dtc.core.bootstrap.config;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.extensions.model.ExtensionMetadata;

/**
 * 从扩展目录读取 {@code extension.yml} / {@code extension.yaml} 描述文件。
 */
public final class ExtensionDescriptorLoader {

    private static final Logger log = LoggerFactory.getLogger(ExtensionDescriptorLoader.class);

    private static final String[] DESCRIPTOR_FILES = {"extension.yml", "extension.yaml"};

    private ExtensionDescriptorLoader() {
    }

    @Nullable
    public static ExtensionMetadata load(@NotNull Path extensionFolder) {
        for (String fileName : DESCRIPTOR_FILES) {
            Path path = extensionFolder.resolve(fileName);
            if (!Files.exists(path)) {
                continue;
            }
            try (InputStream in = Files.newInputStream(path)) {
                Map<String, String> flat = YamlConfigurationSupport.flattenYaml(in);
                return toMetadata(flat, path);
            } catch (Exception e) {
                log.error("Failed to parse extension descriptor: {}", path, e);
                return null;
            }
        }
        log.warn("Extension descriptor not found in {} (expected extension.yml or extension.yaml)", extensionFolder);
        return null;
    }

    @Nullable
    private static ExtensionMetadata toMetadata(@NotNull Map<String, String> flat, @NotNull Path source) {
        String id = first(flat, "id", "extension.id");
        String name = first(flat, "name", "extension.name");
        String version = first(flat, "version", "extension.version");
        if (id == null || name == null || version == null) {
            log.error("Missing id/name/version in extension descriptor: {}", source);
            return null;
        }

        Map<String, String> configuration = extractConfiguration(flat);
        boolean enabled = true;
        String enabledValue = configuration.remove("enabled");
        if (enabledValue != null) {
            enabled = Boolean.parseBoolean(enabledValue.trim());
        }

        return ExtensionMetadata.builder()
                .id(id)
                .name(name)
                .version(version)
                .author(first(flat, "author", "extension.author"))
                .description(first(flat, "description", "extension.description"))
                .priority(parseInt(first(flat, "priority", "extension.priority"), 100))
                .startPriority(parseInt(first(flat, "start-priority", "extension.start-priority",
                        "startPriority", "extension.startPriority"), 1000))
                .mainClass(first(flat, "main-class", "mainClass", "extension.main-class", "extension.mainClass"))
                .enabled(enabled)
                .configuration(configuration)
                .build();
    }

    @NotNull
    private static Map<String, String> extractConfiguration(@NotNull Map<String, String> flat) {
        Map<String, String> configuration = new HashMap<>();
        String prefix = "configuration.";
        for (Map.Entry<String, String> entry : flat.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith(prefix)) {
                configuration.put(key.substring(prefix.length()), entry.getValue());
            } else if (key.startsWith("extension.configuration.")) {
                configuration.put(key.substring("extension.configuration.".length()), entry.getValue());
            }
        }
        return configuration;
    }

    @Nullable
    private static String first(@NotNull Map<String, String> flat, String... keys) {
        for (String key : keys) {
            String value = flat.get(key);
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private static int parseInt(@Nullable String raw, int defaultValue) {
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            log.warn("Invalid integer '{}', using default {}", raw, defaultValue);
            return defaultValue;
        }
    }
}
