package com.dtc.core.bootstrap.ioc;

import com.dtc.core.lifecycle.LifecycleManager;
import com.dtc.framework.beans.module.AbstractModule;

/**
 * 生命周期模块
 * 注册生命周期管理器
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class LifecycleModule extends AbstractModule {

    @Override
    protected void configure() {
        // 绑定生命周期管理器
        bind(LifecycleManager.class).asEagerSingleton();
    }
}
