package com.dtc.framework.beans.scope;

import jakarta.inject.Provider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 延迟单例作用域实现
 * 
 * 参照 Google Guice 的 LazySingletonScope 设计
 * 延迟单例：只有在第一次请求时才创建实例，之后复用该实例
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class LazySingletonScope implements Scope {
    
    private static final Logger log = LoggerFactory.getLogger(LazySingletonScope.class);
    
    // 存储每个 Bean 名称对应的实例
    private final ConcurrentMap<String, Object> instances = new ConcurrentHashMap<>();
    
    @Override
    public <T> Provider<T> scope(String beanName, Provider<T> unscoped) {
        return new LazySingletonProvider<>(beanName, unscoped);
    }
    
    /**
     * 延迟单例 Provider
     */
    private class LazySingletonProvider<T> implements Provider<T> {
        private final String beanName;
        private final Provider<T> unscoped;
        
        public LazySingletonProvider(String beanName, Provider<T> unscoped) {
            this.beanName = beanName;
            this.unscoped = unscoped;
        }
        
        @Override
        public T get() {
            @SuppressWarnings("unchecked")
            T instance = (T) instances.get(beanName);
            if (instance == null) {
                synchronized (instances) {
                    // 双重检查锁定
                    @SuppressWarnings("unchecked")
                    T doubleChecked = (T) instances.get(beanName);
                    if (doubleChecked == null) {
                        log.trace("Creating lazy singleton instance for bean: {}", beanName);
                        instance = unscoped.get();
                        instances.put(beanName, instance);
                    } else {
                        instance = doubleChecked;
                    }
                }
            }
            return instance;
        }
        
        @Override
        public String toString() {
            return "LazySingletonProvider(" + beanName + ")";
        }
    }
    
    @Override
    public String toString() {
        return "LazySingleton";
    }
}

