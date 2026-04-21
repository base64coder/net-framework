package com.dtc.framework.beans.context;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.beans.env.Environment;
import com.dtc.framework.beans.factory.BeanFactory;

/**
 * 条件装配上下文（与旧自研 IoC 包名对齐）。
 */
public interface ConditionContext {

    @NotNull
    BeanFactory getBeanFactory();

    @NotNull
    Environment getEnvironment();

    @NotNull
    ClassLoader getClassLoader();
}
