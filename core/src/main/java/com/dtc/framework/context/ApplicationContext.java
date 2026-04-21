package com.dtc.framework.context;

import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.framework.beans.env.Environment;
import com.dtc.framework.beans.factory.BeanFactory;

/**
 * 应用上下文抽象；Guice 模式下由 {@link GuiceApplicationContext} 实现。
 */
public interface ApplicationContext extends BeanFactory {

    @Override
    @NotNull
    <T> T getBean(@NotNull Class<T> requiredType);

    @NotNull
    <T> Map<String, T> getBeansOfType(@NotNull Class<T> type);

    @NotNull
    String[] getBeanNamesForType(@NotNull Class<?> type);

    @NotNull
    String[] getBeanDefinitionNames();

    boolean containsBean(@NotNull String name);

    @NotNull
    Environment getEnvironment();

    /**
     * 旧容器中的动态注册入口；Guice 模式下不支持运行时追加绑定。
     */
    void register(Class<?>... componentClasses);
}
