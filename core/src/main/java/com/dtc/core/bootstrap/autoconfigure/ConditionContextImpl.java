package com.dtc.core.bootstrap.autoconfigure;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.beans.context.ConditionContext;
import com.dtc.framework.beans.env.Environment;
import com.dtc.framework.beans.factory.BeanFactory;
import com.dtc.framework.context.ApplicationContext;

/**
 * {@link ConditionContext} 的默认实现。
 */
public class ConditionContextImpl implements ConditionContext {

    private final ApplicationContext applicationContext;
    private final BeanFactory beanFactory;
    private final Environment environment;
    private final ClassLoader classLoader;

    public ConditionContextImpl(@NotNull ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
        this.beanFactory = applicationContext;
        this.environment = applicationContext.getEnvironment();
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
