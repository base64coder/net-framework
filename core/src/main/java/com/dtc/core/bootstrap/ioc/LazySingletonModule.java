package com.dtc.core.bootstrap.ioc;

import com.dtc.framework.beans.annotation.LazySingleton;
import com.dtc.framework.beans.module.AbstractModule;
import com.dtc.framework.beans.scope.LazySingletonScope;

/**
 * 延迟单例模块
 * 注册延迟单例作用域
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class LazySingletonModule extends AbstractModule {

    @Override
    protected void configure() {
        // 绑定延迟单例作用域
        bindScope(LazySingleton.class, new LazySingletonScope());
    }
}
