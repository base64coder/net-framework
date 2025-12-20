package com.dtc.framework.beans.module;

import com.dtc.framework.beans.annotation.LazySingleton;
import com.dtc.framework.beans.scope.LazySingletonScope;

/**
 * 延迟单例模块
 * 注册延迟单例作用域
 * 
 * 参照 Google Guice 的 LazySingletonModule 设计
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class LazySingletonModule extends AbstractModule {
    
    private static final com.dtc.framework.beans.scope.Scope LAZY_SINGLETON_SCOPE = new LazySingletonScope();

    @Override
    protected void configure() {
        // 绑定延迟单例作用域
        bindScope(LazySingleton.class, LAZY_SINGLETON_SCOPE);
    }
}

