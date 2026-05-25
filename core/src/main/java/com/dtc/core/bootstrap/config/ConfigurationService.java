package com.dtc.core.bootstrap.config;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 配置服务：合并 {@link ServerConfiguration}、类路径与配置目录下的 application*.yml / .properties，
 * 以及系统属性、环境变量（与 YAML 平面键一致）。
 */
@Singleton
public class ConfigurationService {

    private static final Logger log = LoggerFactory.getLogger(ConfigurationService.class);

    private final @NotNull ServerConfiguration serverConfiguration;
    private final @NotNull Map<String, String> dynamicConfiguration;

    @Inject
    public ConfigurationService(@NotNull ServerConfiguration serverConfiguration) {
        this(serverConfiguration, true);
    }

    /**
     * @param loadConfigurationFiles {@code true} 时从类路径与 {@link ServerConfiguration#getConfigFolder()} 装载配置
     */
    ConfigurationService(@NotNull ServerConfiguration serverConfiguration, boolean loadConfigurationFiles) {
        this.serverConfiguration = serverConfiguration;
        this.dynamicConfiguration = new ConcurrentHashMap<>();
        if (loadConfigurationFiles) {
            BootstrapConfigurationLoader.loadFlatInto(serverConfiguration, dynamicConfiguration);
            log.info("Configuration service loaded {} entries for server: {}",
                    dynamicConfiguration.size(), serverConfiguration.getServerName());
        } else {
            log.info("Configuration service initialized (no file load) for server: {}",
                    serverConfiguration.getServerName());
        }
    }

    @NotNull
    public ServerConfiguration getServerConfiguration() {
        return serverConfiguration;
    }

    @Nullable
    public String getConfiguration(@NotNull String key) {
        String value = dynamicConfiguration.get(key);
        if (value != null) {
            return value;
        }
        value = System.getProperty(key);
        if (value != null) {
            return value;
        }
        return System.getenv(toEnvironmentVariableName(key));
    }

    @Nullable
    public String getConfiguration(@NotNull String key, @Nullable String defaultValue) {
        String value = getConfiguration(key);
        return value != null ? value : defaultValue;
    }

    public void setConfiguration(@NotNull String key, @NotNull String value) {
        dynamicConfiguration.put(key, value);
        log.debug("Configuration updated: {} = {}", key, value);
    }

    public void removeConfiguration(@NotNull String key) {
        dynamicConfiguration.remove(key);
        log.debug("Configuration removed: {}", key);
    }

    @NotNull
    public Map<String, String> getAllConfiguration() {
        return Map.copyOf(dynamicConfiguration);
    }

    /**
     * 将平面配置键转为环境变量名（{@code .} 与 {@code -} → {@code _}，再转大写）。
     */
    @NotNull
    public static String toEnvironmentVariableName(@NotNull String propertyKey) {
        return propertyKey.replace(".", "_").replace("-", "_").toUpperCase(Locale.ROOT);
    }
}
