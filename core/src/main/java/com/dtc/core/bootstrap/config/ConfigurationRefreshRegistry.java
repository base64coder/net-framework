package com.dtc.core.bootstrap.config;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;

import jakarta.inject.Singleton;

/**
 * 配置刷新注册表：在 {@link ConfigurationService#reloadConfiguration()} 后重新绑定可刷新 Bean。
 */
@Singleton
public class ConfigurationRefreshRegistry {

    private static final Logger log = LoggerFactory.getLogger(ConfigurationRefreshRegistry.class);

    private final List<Runnable> refreshTasks = new CopyOnWriteArrayList<>();

    public void register(@NotNull Runnable refreshTask) {
        refreshTasks.add(refreshTask);
    }

    void refreshAll() {
        for (Runnable task : refreshTasks) {
            try {
                task.run();
            } catch (Exception e) {
                log.error("Configuration refresh task failed", e);
            }
        }
    }

    public int size() {
        return refreshTasks.size();
    }
}
