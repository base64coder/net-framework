package com.dtc.framework.context;

import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.beans.env.Environment;
import com.dtc.framework.beans.factory.BeanFactory;

/**
 * 应用上下文抽象；Guice 模式下由 {@link GuiceApplicationContext} 实现。
 */
public interface ApplicationContext extends BeanFactory {

    @Override
    @NotNull
    <T> T getBean(@NotNull Class<T> requiredType);

    /**
     * 按类型枚举已绑定实例。Guice 实现下会对每个匹配绑定调用 {@code getInstance}，慎用 {@code Object.class} 等过宽类型。
     */
    @NotNull
    <T> Map<String, T> getBeansOfType(@NotNull Class<T> type);

    @NotNull
    String[] getBeanNamesForType(@NotNull Class<?> type);

    @NotNull
    String[] getBeanDefinitionNames();

    boolean containsBean(@NotNull String name);

    @NotNull
    Environment getEnvironment();
}
