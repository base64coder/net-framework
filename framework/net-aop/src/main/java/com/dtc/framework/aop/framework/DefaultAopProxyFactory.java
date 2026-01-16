package com.dtc.framework.aop.framework;

import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;

/**
 * AOP 代理工厂
 * 
 * 优先级：
 * 1. 编译期生成的代理类（最优，无反射、无动态代理）
 * 2. ByteBuddy 字节码增强（兜底方案）
 * 3. JDK 动态代理（接口代理）
 * 
 * @author Jun Liu
 * @date 2025.12.15
 */
public class DefaultAopProxyFactory implements AopProxyFactory {
    
    // 缓存编译期代理类的构造函数
    private static final java.util.Map<Class<?>, Constructor<?>> compiledProxyCache = 
        new java.util.concurrent.ConcurrentHashMap<>();
    
    @Override
    public AopProxy createAopProxy(AdvisedSupport config) throws Exception {
        Class<?> targetClass = config.getTargetClass();
        
        // 1. 优先使用编译期生成的代理类
        Class<?> compiledProxy = findCompiledProxy(targetClass);
        if (compiledProxy != null) {
            return new CompiledAopProxy(compiledProxy, config);
        }
        
        // 2. 兜底：使用运行期代理
        if (config.isProxyTargetClass()) {
            if (targetClass.isInterface() || Proxy.isProxyClass(targetClass)) {
                return new JdkDynamicAopProxy(config);
            }
            return new ByteBuddyAopProxy(config);
        } else {
            if (targetClass.isInterface() || Proxy.isProxyClass(targetClass)) {
                return new JdkDynamicAopProxy(config);
            }
            // If class and not interface, fallback to ByteBuddy
            return new ByteBuddyAopProxy(config);
        }
    }
    
    /**
     * 查找编译期生成的代理类
     */
    private Class<?> findCompiledProxy(Class<?> targetClass) {
        String proxyClassName = targetClass.getName() + "$Proxy";
        try {
            return targetClass.getClassLoader().loadClass(proxyClassName);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }
    
    /**
     * 编译期 AOP 代理实现
     */
    private static class CompiledAopProxy implements AopProxy {
        private final Class<?> proxyClass;
        private final AdvisedSupport config;
        
        public CompiledAopProxy(Class<?> proxyClass, AdvisedSupport config) {
            this.proxyClass = proxyClass;
            this.config = config;
        }
        
        @Override
        public Object getProxy() {
            return getProxy(config.getTargetSource().getTargetClass().getClassLoader());
        }
        
        @Override
        public Object getProxy(ClassLoader classLoader) {
            try {
                // 获取 InterceptorRegistry
                // 注意：编译期生成的代理类需要 InterceptorRegistry 来查找拦截器
                // 这里需要从 BeanFactory 获取，但 AdvisedSupport 没有直接引用
                // 简化处理：通过 ThreadLocal 或其他方式传递
                com.dtc.framework.aop.framework.InterceptorRegistry registry = 
                    getInterceptorRegistry();
                
                if (registry == null) {
                    throw new RuntimeException("InterceptorRegistry not available. " +
                        "Compiled proxy requires InterceptorRegistry to be registered as a bean.");
                }
                
                // 使用编译期生成的代理类
                Constructor<?> constructor = getConstructor(proxyClass, config.getTargetClass());
                return constructor.newInstance(
                    config.getTargetSource().getTarget(),
                    registry
                );
            } catch (Exception e) {
                throw new RuntimeException("Failed to create compiled proxy for " + 
                    config.getTargetClass().getName(), e);
            }
        }
        
        /**
         * 获取或创建构造函数
         */
        private Constructor<?> getConstructor(Class<?> proxyClass, Class<?> targetClass) {
            return compiledProxyCache.computeIfAbsent(proxyClass, k -> {
                try {
                    return proxyClass.getDeclaredConstructor(targetClass, 
                        com.dtc.framework.aop.framework.InterceptorRegistry.class);
                } catch (NoSuchMethodException e) {
                    throw new RuntimeException("Compiled proxy class does not have expected constructor", e);
                }
            });
        }
        
        /**
         * 获取 InterceptorRegistry
         * 
         * 从 AdvisedSupport 获取 InterceptorRegistry（由 AopProxyPostProcessor 设置）
         */
        private com.dtc.framework.aop.framework.InterceptorRegistry getInterceptorRegistry() {
            return config.getInterceptorRegistry();
        }
    }
}

