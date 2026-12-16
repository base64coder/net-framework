package com.dtc.core.bootstrap.ioc;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.bootstrap.config.ServerConfiguration;
import com.dtc.core.bootstrap.config.ServerInformationImpl;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

/**
 * 系统信息模块（{@link ServerConfiguration} 由 {@link ConfigurationModule} 绑定）。
 */
public class SystemInformationModule extends AbstractModule {

    public SystemInformationModule(@SuppressWarnings("unused") @NotNull ServerConfiguration configuration) {
        // ServerConfiguration 由 ConfigurationModule 绑定；此处保留构造参数以保持调用方 API 稳定
    }

    @Override
    protected void configure() {
        bind(com.dtc.api.parameter.ServerInformation.class)
                .to(ServerInformationImpl.class)
                .in(Singleton.class);
    }
}
