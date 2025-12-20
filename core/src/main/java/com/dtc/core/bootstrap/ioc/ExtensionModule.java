package com.dtc.core.bootstrap.ioc;

import com.dtc.core.extensions.ExtensionBootstrap;
import com.dtc.core.extensions.ExtensionCreationManager;
import com.dtc.core.extensions.ExtensionLifecycleHandler;
import com.dtc.core.extensions.ExtensionLoader;
import com.dtc.core.extensions.ExtensionManager;
import com.dtc.core.extensions.ExtensionShutdownManager;
import com.dtc.framework.beans.module.AbstractModule;

/**
 * 扩展系统模块
 * 配置扩展系统相关的依赖注入
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ExtensionModule extends AbstractModule {

    @Override
    protected void configure() {
        // 绑定扩展启动器
        bind(ExtensionBootstrap.class).asEagerSingleton();

        // 绑定扩展加载器
        bind(ExtensionLoader.class).asEagerSingleton();

        // 绑定扩展管理器
        bind(ExtensionManager.class).asEagerSingleton();

        // 绑定扩展关闭管理器
        bind(ExtensionShutdownManager.class).asEagerSingleton();

        // 绑定扩展创建管理器
        bind(ExtensionCreationManager.class).asEagerSingleton();

        // 绑定扩展生命周期处理器（依赖上面的组件）
        bind(ExtensionLifecycleHandler.class).asEagerSingleton();
    }
}
