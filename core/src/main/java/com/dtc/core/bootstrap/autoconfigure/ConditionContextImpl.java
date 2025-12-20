package com.dtc.core.bootstrap.autoconfigure;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.beans.context.ConditionContext;
import com.dtc.framework.beans.env.Environment;
import com.dtc.framework.beans.factory.BeanFactory;
import com.dtc.framework.context.ApplicationContext;

/**
 * ConditionContext 的默认实现
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class ConditionContextImpl implements ConditionContext {
    
    private final ApplicationContext applicationContext;
    private final BeanFactory beanFactory;
    private final Environment environment;
    private final ClassLoader classLoader;
    
    public ConditionContextImpl(@NotNull ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
        this.beanFactory = applicationContext;
        
        // 使用 ByteBuddy 优化的反射获取 Environment（避免直接依赖）
        Environment env = null;
        try {
            java.lang.reflect.Method getEnvMethod = applicationContext.getClass().getMethod("getEnvironment");
            Object envObj = com.dtc.framework.beans.factory.bytecode.ReflectionUtils.invokeMethod(
                applicationContext, getEnvMethod);
            if (envObj instanceof Environment) {
                env = (Environment) envObj;
            }
        } catch (Throwable e) {
            // 如果获取失败，使用默认环境
        }
        this.environment = env != null ? env : new com.dtc.framework.context.env.StandardEnvironment();
        
        ClassLoader cl = applicationContext.getClass().getClassLoader();
        this.classLoader = cl != null ? cl : Thread.currentThread().getContextClassLoader();
    }
    
    @Override
    @NotNull
    public BeanFactory getBeanFactory() {
        return beanFactory;
    }
    
    @Override
    @NotNull
    public Environment getEnvironment() {
        return environment;
    }
    
    @Override
    @NotNull
    public ClassLoader getClassLoader() {
        return classLoader;
    }
}
