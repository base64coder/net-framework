package com.dtc.framework.beans.module;

import jakarta.inject.Provider;

public interface AnnotatedBindingBuilder<T> extends ScopedBindingBuilder {
    ScopedBindingBuilder to(Class<? extends T> implementation);
    void toInstance(T instance);
    
    /**
     * Guice 兼容：绑定到 Provider
     * 
     * @param provider Provider 实例
     */
    ScopedBindingBuilder toProvider(Provider<? extends T> provider);
    
    /**
     * Guice 兼容：绑定到 Provider 类
     * 
     * @param providerType Provider 类型
     */
    ScopedBindingBuilder toProvider(Class<? extends Provider<? extends T>> providerType);
}

