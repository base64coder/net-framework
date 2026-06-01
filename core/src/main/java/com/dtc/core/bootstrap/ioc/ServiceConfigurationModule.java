package com.dtc.core.bootstrap.ioc;

import com.dtc.core.bootstrap.config.ConfigurationPropertiesBinder;
import com.dtc.core.bootstrap.config.ConfigurationRefreshRegistry;
import com.dtc.core.bootstrap.config.ConfigurationService;
import com.dtc.core.bootstrap.config.CustomServiceConfiguration;
import com.dtc.core.bootstrap.config.MqttServiceConfiguration;
import com.dtc.core.bootstrap.config.TcpServiceConfiguration;
import com.dtc.core.bootstrap.config.UdpServiceConfiguration;
import com.dtc.core.bootstrap.config.WebSocketServiceConfiguration;
import com.dtc.framework.annotations.RefreshScope;
import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;

/**
 * 将 {@code @ConfigurationProperties} POJO 绑定到 {@link ConfigurationService}，并注册 {@link RefreshScope} 刷新任务。
 */
public class ServiceConfigurationModule extends AbstractModule {

    @Override
    protected void configure() {
    }

    @Provides
    @Singleton
    TcpServiceConfiguration tcpServiceConfiguration(ConfigurationService configurationService,
                                                      ConfigurationRefreshRegistry refreshRegistry) {
        return provideRefreshable(configurationService, refreshRegistry, TcpServiceConfiguration.class);
    }

    @Provides
    @Singleton
    UdpServiceConfiguration udpServiceConfiguration(ConfigurationService configurationService,
                                                    ConfigurationRefreshRegistry refreshRegistry) {
        return provideRefreshable(configurationService, refreshRegistry, UdpServiceConfiguration.class);
    }

    @Provides
    @Singleton
    MqttServiceConfiguration mqttServiceConfiguration(ConfigurationService configurationService,
                                                      ConfigurationRefreshRegistry refreshRegistry) {
        return provideRefreshable(configurationService, refreshRegistry, MqttServiceConfiguration.class);
    }

    @Provides
    @Singleton
    WebSocketServiceConfiguration webSocketServiceConfiguration(ConfigurationService configurationService,
                                                                ConfigurationRefreshRegistry refreshRegistry) {
        return provideRefreshable(configurationService, refreshRegistry, WebSocketServiceConfiguration.class);
    }

    @Provides
    @Singleton
    CustomServiceConfiguration customServiceConfiguration(ConfigurationService configurationService,
                                                            ConfigurationRefreshRegistry refreshRegistry) {
        return provideRefreshable(configurationService, refreshRegistry, CustomServiceConfiguration.class);
    }

    private static <T> T provideRefreshable(ConfigurationService configurationService,
                                              ConfigurationRefreshRegistry refreshRegistry,
                                              Class<T> type) {
        T instance = ConfigurationPropertiesBinder.bind(configurationService, type);
        if (type.isAnnotationPresent(RefreshScope.class)) {
            refreshRegistry.register(() -> ConfigurationPropertiesBinder.rebind(configurationService, instance, type));
        }
        return instance;
    }
}
