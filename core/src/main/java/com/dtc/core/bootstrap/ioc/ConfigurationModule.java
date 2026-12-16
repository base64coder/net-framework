package com.dtc.core.bootstrap.ioc;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.bootstrap.config.ConfigurationRefreshRegistry;
import com.dtc.core.bootstrap.config.ConfigurationService;
import com.dtc.core.bootstrap.config.ServerConfiguration;
import com.dtc.core.bootstrap.config.ServerId;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

/**
 * 配置模块。
 */
public class ConfigurationModule extends AbstractModule {

    private final @NotNull ServerConfiguration configuration;

    public ConfigurationModule(@NotNull ServerConfiguration configuration) {
        this.configuration = configuration;
    }

    @Override
    protected void configure() {
        bind(ServerConfiguration.class).toInstance(configuration);
        bind(ServerId.class).toInstance(new ServerId(configuration.getServerId()));
        bind(ConfigurationRefreshRegistry.class).in(Singleton.class);
        bind(ConfigurationService.class).in(Singleton.class);
    }
}
