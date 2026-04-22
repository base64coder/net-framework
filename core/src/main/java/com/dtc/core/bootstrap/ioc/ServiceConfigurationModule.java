package com.dtc.core.bootstrap.ioc;

import com.dtc.core.bootstrap.config.ConfigurationPropertiesBinder;
import com.dtc.core.bootstrap.config.ConfigurationService;
import com.dtc.core.bootstrap.config.CustomServiceConfiguration;
import com.dtc.core.bootstrap.config.HttpServiceConfiguration;
import com.dtc.core.bootstrap.config.MqttServiceConfiguration;
import com.dtc.core.bootstrap.config.TcpServiceConfiguration;
import com.dtc.core.bootstrap.config.UdpServiceConfiguration;
import com.dtc.core.bootstrap.config.WebSocketServiceConfiguration;
import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;

/**
 * 将 {@code @ConfigurationProperties} POJO 以 Guice {@link Provides} 方式绑定到 {@link ConfigurationService} / YAML 平面键。
 */
public class ServiceConfigurationModule extends AbstractModule {

    @Override
    protected void configure() {
    }

    @Provides
    @Singleton
    HttpServiceConfiguration httpServiceConfiguration(ConfigurationService configurationService) {
        return ConfigurationPropertiesBinder.bind(configurationService, HttpServiceConfiguration.class);
    }

    @Provides
    @Singleton
    TcpServiceConfiguration tcpServiceConfiguration(ConfigurationService configurationService) {
        return ConfigurationPropertiesBinder.bind(configurationService, TcpServiceConfiguration.class);
    }

    @Provides
    @Singleton
    UdpServiceConfiguration udpServiceConfiguration(ConfigurationService configurationService) {
        return ConfigurationPropertiesBinder.bind(configurationService, UdpServiceConfiguration.class);
    }

    @Provides
    @Singleton
    MqttServiceConfiguration mqttServiceConfiguration(ConfigurationService configurationService) {
        return ConfigurationPropertiesBinder.bind(configurationService, MqttServiceConfiguration.class);
    }

    @Provides
    @Singleton
    WebSocketServiceConfiguration webSocketServiceConfiguration(ConfigurationService configurationService) {
        return ConfigurationPropertiesBinder.bind(configurationService, WebSocketServiceConfiguration.class);
    }

    @Provides
    @Singleton
    CustomServiceConfiguration customServiceConfiguration(ConfigurationService configurationService) {
        return ConfigurationPropertiesBinder.bind(configurationService, CustomServiceConfiguration.class);
    }
}
