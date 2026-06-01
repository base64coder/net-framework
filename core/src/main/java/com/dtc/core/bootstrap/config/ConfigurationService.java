package com.dtc.core.bootstrap.config;

import java.util.ArrayList;
import java.util.List;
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
 * 统一配置服务：仅 YAML（.yml / .yaml）、Profile、加密项解密、热刷新与 {@link RefreshScope} 重绑定。
 */
@Singleton
public class ConfigurationService {

    private static final Logger log = LoggerFactory.getLogger(ConfigurationService.class);

    private final @NotNull ServerConfiguration serverConfiguration;
    private final @NotNull Map<String, String> dynamicConfiguration;
    private final @NotNull List<ConfigurationChangeListener> changeListeners;
    private final @NotNull ConfigurationRefreshRegistry refreshRegistry;
    private final @NotNull String activeProfile;

    private volatile ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(Map.of());

    @Inject
    public ConfigurationService(@NotNull ServerConfiguration serverConfiguration,
                                @NotNull ConfigurationRefreshRegistry refreshRegistry) {
        this(serverConfiguration, refreshRegistry, true);
    }

    ConfigurationService(@NotNull ServerConfiguration serverConfiguration,
                         @NotNull ConfigurationRefreshRegistry refreshRegistry,
                         boolean loadConfigurationFiles) {
        this.serverConfiguration = serverConfiguration;
        this.refreshRegistry = refreshRegistry;
        this.dynamicConfiguration = new ConcurrentHashMap<>();
        this.changeListeners = new ArrayList<>();
        this.activeProfile = BootstrapConfigurationLoader.resolveActiveProfile();
        if (loadConfigurationFiles) {
            reloadConfiguration();
        } else {
            log.info("Configuration service initialized (no file load) for server: {}",
                    serverConfiguration.getServerName());
        }
    }

    @NotNull
    public ServerConfiguration getServerConfiguration() {
        return serverConfiguration;
    }

    @NotNull
    public String getActiveProfile() {
        return activeProfile;
    }

    public boolean isProfileActive(@NotNull String profile) {
        return activeProfile.equalsIgnoreCase(profile);
    }

    @Nullable
    public String getConfiguration(@NotNull String key) {
        String value = dynamicConfiguration.get(key);
        if (value != null) {
            return decryptor.decryptIfNeeded(value);
        }
        value = System.getProperty(key);
        if (value != null) {
            return decryptor.decryptIfNeeded(value);
        }
        value = System.getenv(toEnvironmentVariableName(key));
        return decryptor.decryptIfNeeded(value);
    }

    @Nullable
    public String getConfiguration(@NotNull String key, @Nullable String defaultValue) {
        String value = getConfiguration(key);
        return value != null ? value : defaultValue;
    }

    public void setConfiguration(@NotNull String key, @NotNull String value) {
        String oldValue = dynamicConfiguration.put(key, value);
        notifyConfigurationChange(key, oldValue, value);
    }

    public void removeConfiguration(@NotNull String key) {
        String oldValue = dynamicConfiguration.remove(key);
        if (oldValue != null) {
            notifyConfigurationChange(key, oldValue, null);
        }
    }

    @NotNull
    public Map<String, String> getAllConfiguration() {
        return Map.copyOf(dynamicConfiguration);
    }

    /**
     * 从磁盘重新加载 YAML，解密敏感项，刷新 {@link RefreshScope} 注册对象并通知监听器。
     */
    public synchronized void reloadConfiguration() {
        log.info("Reloading configuration (profile={})...", activeProfile);
        Map<String, String> previous = Map.copyOf(dynamicConfiguration);
        dynamicConfiguration.clear();
        BootstrapConfigurationLoader.loadFlatInto(serverConfiguration, dynamicConfiguration);
        decryptor = new ConfigurationValueDecryptor(dynamicConfiguration);
        applyDecryptionToStoredValues();
        refreshRegistry.refreshAll();
        dynamicConfiguration.forEach((key, value) -> {
            String oldValue = previous.get(key);
            if (oldValue == null || !oldValue.equals(value)) {
                notifyConfigurationChange(key, oldValue, value);
            }
        });
        log.info("Configuration reloaded: {} keys", dynamicConfiguration.size());
    }

    private void applyDecryptionToStoredValues() {
        for (String key : List.copyOf(dynamicConfiguration.keySet())) {
            if (isCryptoKey(key)) {
                continue;
            }
            String raw = dynamicConfiguration.get(key);
            if (raw == null) {
                continue;
            }
            String decrypted = decryptor.decryptIfNeeded(raw);
            if (decrypted != null && !decrypted.equals(raw)) {
                dynamicConfiguration.put(key, decrypted);
            }
        }
    }

    private static boolean isCryptoKey(@NotNull String key) {
        return ConfigurationValueDecryptor.appKeyProperty().equals(key)
                || ConfigurationValueDecryptor.appPublicKeyProperty().equals(key);
    }

    public void addChangeListener(@NotNull ConfigurationChangeListener listener) {
        changeListeners.add(listener);
    }

    private void notifyConfigurationChange(@Nullable String key, @Nullable String oldValue, @Nullable String newValue) {
        for (ConfigurationChangeListener listener : changeListeners) {
            try {
                listener.onConfigurationChange(key, oldValue, newValue);
            } catch (Exception e) {
                log.error("Error in configuration change listener", e);
            }
        }
    }

    @NotNull
    public static String toEnvironmentVariableName(@NotNull String propertyKey) {
        return propertyKey.replace(".", "_").replace("-", "_").toUpperCase(Locale.ROOT);
    }

    /**
     * 配置变更监听器。
     */
    public interface ConfigurationChangeListener {
        void onConfigurationChange(@Nullable String key, @Nullable String oldValue, @Nullable String newValue);
    }
}
