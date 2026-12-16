package com.dtc.core.bootstrap.config;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;

/**
 * 从类路径与 {@link ServerConfiguration#getConfigFolder()} 加载 application YAML（.yml / .yaml），
 * 合并为平面键；后加载文件覆盖先加载文件。
 */
public final class BootstrapConfigurationLoader {

    private static final Logger log = LoggerFactory.getLogger(BootstrapConfigurationLoader.class);

    private static final String[] BASE_FILES = {"application.yml", "application.yaml"};

    private BootstrapConfigurationLoader() {
    }

    public static void loadFlatInto(@NotNull ServerConfiguration serverConfiguration,
                                    @NotNull Map<String, String> sink) {
        String profile = resolveActiveProfile();
        ClassLoader classLoader = resolveClassLoader();

        Map<String, String> merged = new LinkedHashMap<>();
        for (String base : BASE_FILES) {
            mergeYamlFile(base, serverConfiguration, classLoader, merged);
        }
        mergeYamlFile("application-" + profile + ".yml", serverConfiguration, classLoader, merged);
        mergeYamlFile("application-" + profile + ".yaml", serverConfiguration, classLoader, merged);
        sink.putAll(merged);
    }

    @NotNull
    public static String resolveActiveProfile() {
        return System.getProperty("app.profile",
                System.getenv().getOrDefault("APP_PROFILE", "dev"));
    }

    private static ClassLoader resolveClassLoader() {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        if (cl == null) {
            cl = BootstrapConfigurationLoader.class.getClassLoader();
        }
        return cl;
    }

    private static void mergeYamlFile(String fileName,
                                      ServerConfiguration serverConfiguration,
                                      ClassLoader classLoader,
                                      Map<String, String> sink) {
        Map<String, String> chunk = new LinkedHashMap<>();
        loadYamlFromClasspath(fileName, classLoader, chunk);
        loadYamlFromPath(serverConfiguration.getConfigFolder().resolve(fileName), chunk);
        sink.putAll(chunk);
    }

    private static void loadYamlFromClasspath(String fileName, ClassLoader classLoader, Map<String, String> sink) {
        if (!YamlConfigurationSupport.isYamlFile(fileName)) {
            return;
        }
        try (InputStream is = classLoader.getResourceAsStream(fileName)) {
            if (is != null) {
                sink.putAll(YamlConfigurationSupport.flattenYaml(is));
                log.debug("Loaded YAML from classpath: {}", fileName);
            }
        } catch (Exception e) {
            log.warn("Failed to load YAML from classpath: {}", fileName, e);
        }
    }

    private static void loadYamlFromPath(Path path, Map<String, String> sink) {
        if (!YamlConfigurationSupport.isYamlFile(path.getFileName().toString())) {
            return;
        }
        try {
            if (!Files.exists(path)) {
                return;
            }
            try (InputStream fis = Files.newInputStream(path)) {
                sink.putAll(YamlConfigurationSupport.flattenYaml(fis));
                log.debug("Loaded YAML from path: {}", path);
            }
        } catch (Exception e) {
            log.warn("Failed to load YAML from path: {}", path, e);
        }
    }

    /** @deprecated 使用 {@link YamlConfigurationSupport#joinYamlList} */
    @NotNull
    public static String joinYamlList(@NotNull java.util.List<Object> list) {
        return YamlConfigurationSupport.joinYamlList(list);
    }
}
