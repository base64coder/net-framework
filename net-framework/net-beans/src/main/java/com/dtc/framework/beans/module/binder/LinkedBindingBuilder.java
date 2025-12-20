package com.dtc.framework.beans.module.binder;

import com.dtc.framework.beans.module.ScopedBindingBuilder;

/**
 * 链接绑定构建器
 * 用于 Multibinder 的 addBinding() 返回
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface LinkedBindingBuilder<T> extends ScopedBindingBuilder {
    /**
     * 绑定到实现类
     */
    void to(Class<? extends T> implementation);
    
    /**
     * 绑定到实例
     */
    void toInstance(T instance);
    
    /**
     * 绑定到 Provider
     */
    void toProvider(jakarta.inject.Provider<? extends T> provider);
}

