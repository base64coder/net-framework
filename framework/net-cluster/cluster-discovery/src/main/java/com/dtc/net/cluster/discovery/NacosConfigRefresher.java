package com.dtc.net.cluster.discovery;

import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.Listener;
import com.alibaba.nacos.api.exception.NacosException;
import com.dtc.core.bootstrap.config.ConfigurationService;
import com.dtc.core.bootstrap.config.YamlConfigurationSupport;
import com.dtc.core.cluster.registry.RegistryConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/**
 * 基于 Nacos ConfigService 的动态 YAML 配置监听器
 * 监听指定 {@code dataId/group} 的 YAML 变更，自动合并键值并联动触发 {@link ConfigurationService#reloadConfiguration()} 实现 {@code @RefreshScope} 热刷新。
 */
public class NacosConfigRefresher implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(NacosConfigRefresher.class);
    public static final String DEFAULT_GROUP = "DEFAULT_GROUP";
    public static final long DEFAULT_TIMEOUT_MS = 5000L;

    private final ConfigService configService;
    private final ConfigurationService configurationService;
    private final Map<String, Listener> activeListeners = new ConcurrentHashMap<>();

    public NacosConfigRefresher(RegistryConfig config, ConfigurationService configurationService) {
        Objects.requireNonNull(config, "RegistryConfig must not be null");
        this.configurationService = Objects.requireNonNull(configurationService, "ConfigurationService must not be null");
        Properties properties = NacosServiceRegistry.buildNacosProperties(config);
        try {
            this.configService = NacosFactory.createConfigService(properties);
        } catch (NacosException e) {
            throw new IllegalStateException("Failed to create Nacos ConfigService for address=" + config.getAddress(), e);
        }
    }

    public NacosConfigRefresher(ConfigService configService, ConfigurationService configurationService) {
        this.configService = Objects.requireNonNull(configService, "configService must not be null");
        this.configurationService = Objects.requireNonNull(configurationService, "configurationService must not be null");
    }

    /**
     * 订阅指定 dataId 与 group 的 YAML 配置并立即拉取初始快照
     */
    public void watch(String dataId, String group) {
        if (dataId == null || dataId.isBlank()) {
            throw new IllegalArgumentException("dataId must not be blank");
        }
        String effectiveGroup = (group == null || group.isBlank()) ? DEFAULT_GROUP : group.trim();
        String watchKey = effectiveGroup + "@@" + dataId.trim();

        activeListeners.computeIfAbsent(watchKey, k -> {
            try {
                String initialContent = configService.getConfig(dataId.trim(), effectiveGroup, DEFAULT_TIMEOUT_MS);
                if (initialContent != null && !initialContent.isBlank()) {
                    applyYamlConfig(dataId.trim(), effectiveGroup, initialContent, false);
                }
            } catch (NacosException e) {
                log.warn("Failed to fetch initial Nacos config for dataId={}, group={}", dataId, effectiveGroup, e);
            }

            Listener listener = new Listener() {
                @Override
                public Executor getExecutor() {
                    return null;
                }

                @Override
                public void receiveConfigInfo(String configInfo) {
                    applyYamlConfig(dataId.trim(), effectiveGroup, configInfo, true);
                }
            };

            try {
                configService.addListener(dataId.trim(), effectiveGroup, listener);
                log.info("Subscribed Nacos dynamic config: dataId={}, group={}", dataId, effectiveGroup);
            } catch (NacosException e) {
                throw new IllegalStateException("Failed to add Nacos config listener for " + watchKey, e);
            }
            return listener;
        });
    }

    public void unwatch(String dataId, String group) {
        if (dataId == null || dataId.isBlank()) {
            return;
        }
        String effectiveGroup = (group == null || group.isBlank()) ? DEFAULT_GROUP : group.trim();
        String watchKey = effectiveGroup + "@@" + dataId.trim();
        Listener listener = activeListeners.remove(watchKey);
        if (listener != null) {
            configService.removeListener(dataId.trim(), effectiveGroup, listener);
        }
    }

    void applyYamlConfig(String dataId, String group, String yamlContent, boolean reloadRefreshScope) {
        if (yamlContent == null || yamlContent.isBlank()) {
            return;
        }
        try {
            Map<String, String> flattened = YamlConfigurationSupport.flattenYaml(
                    new ByteArrayInputStream(yamlContent.getBytes(StandardCharsets.UTF_8))
            );
            if (reloadRefreshScope) {
                configurationService.reloadConfiguration();
            }
            for (Map.Entry<String, String> entry : flattened.entrySet()) {
                configurationService.setConfiguration(entry.getKey(), entry.getValue());
            }
            log.info("Applied Nacos YAML configuration (dataId={}, group={}, keys={}, refreshed={})",
                    dataId, group, flattened.size(), reloadRefreshScope);
        } catch (IOException e) {
            log.error("Failed to parse YAML config from Nacos (dataId={}, group={})", dataId, group, e);
        }
    }

    @Override
    public void close() {
        activeListeners.forEach((watchKey, listener) -> {
            int sep = watchKey.indexOf("@@");
            if (sep > 0) {
                String group = watchKey.substring(0, sep);
                String dataId = watchKey.substring(sep + 2);
                configService.removeListener(dataId, group, listener);
            }
        });
        activeListeners.clear();
        try {
            configService.shutDown();
        } catch (NacosException e) {
            log.warn("Error shutting down Nacos ConfigService", e);
        }
    }
}
