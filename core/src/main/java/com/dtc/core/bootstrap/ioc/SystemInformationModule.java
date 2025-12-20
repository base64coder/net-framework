package com.dtc.core.bootstrap.ioc;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.bootstrap.config.ServerConfiguration;
import com.dtc.core.bootstrap.config.ServerInformationImpl;
import com.dtc.framework.beans.module.AbstractModule;

/**
 * 系统信息模块
 * 配置系统信息相关的依赖注入
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class SystemInformationModule extends AbstractModule {

    private final @NotNull ServerConfiguration configuration;

    public SystemInformationModule(@NotNull ServerConfiguration configuration) {
        this.configuration = configuration;
    }

    @Override
    protected void configure() {
        // 绑定服务器配置实例
        bind(ServerConfiguration.class).toInstance(configuration);

        // 绑定系统信息实现
        bind(com.dtc.api.parameter.ServerInformation.class)
                .to(ServerInformationImpl.class)
                .asEagerSingleton();
    }
}
