package com.dtc.core.bootstrap.ioc;

import com.dtc.core.bootstrap.launcher.NetworkServiceLauncher;
import com.dtc.core.bootstrap.launcher.StartupBanner;
import com.dtc.core.extensions.ExtensionBootstrap;
import com.dtc.core.extensions.ExtensionManager;
import com.dtc.framework.beans.module.AbstractModule;

/**
 * 网络服务主模块
 * 绑定网络服务核心组件
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class NetworkServiceMainModule extends AbstractModule {

    @Override
    protected void configure() {
        // 绑定启动横幅显示
        bind(StartupBanner.class).asEagerSingleton();

        // 绑定网络服务启动器
        bind(NetworkServiceLauncher.class).asEagerSingleton();

        // 绑定扩展启动器
        bind(ExtensionBootstrap.class).asEagerSingleton();

        // 绑定扩展管理器
        bind(ExtensionManager.class).asEagerSingleton();
        
        // 注意：ApplicationContext 会在 AnnotationConfigApplicationContext.refresh() 时
        // 自动注册为单例 Bean，不需要在这里手动绑定
    }
}
