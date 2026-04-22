package com.dtc.framework.context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.beans.env.Environment;
import com.dtc.framework.context.env.StandardEnvironment;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.Provider;

/**
 * 包装 Guice {@link Injector} 的 {@link ApplicationContext}（薄门面：无动态 {@code register}）。
 */
public class GuiceApplicationContext implements ApplicationContext {

    private final Injector injector;
    private final Environment environment = new StandardEnvironment();

    /** 绑定名缓存（{@link #getBeanNamesForType(Class)} 结果，不含实例化）。 */
    private volatile String[] beanDefinitionNameCache;

    private volatile Set<String> beanNameSetCache;

    public GuiceApplicationContext(@NotNull Injector injector) {
        this.injector = injector;
    }

    @SuppressWarnings("unchecked")
    @Override
    @NotNull
    public <T> T getBean(@NotNull Class<T> requiredType) {
        if (ApplicationContext.class.equals(requiredType)) {
            return (T) this;
        }
        return injector.getInstance(requiredType);
    }

    @Override
    @NotNull
    public <T> Map<String, T> getBeansOfType(@NotNull Class<T> type) {
        return GuiceBeans.getBeansOfType(injector, type);
    }

    @Override
    @NotNull
    public String[] getBeanNamesForType(@NotNull Class<?> type) {
        List<String> names = new ArrayList<>();
        for (Key<?> key : injector.getAllBindings().keySet()) {
            Class<?> raw = key.getTypeLiteral().getRawType();
            if (Provider.class.equals(raw)) {
                continue;
            }
            if (type.isAssignableFrom(raw)) {
                names.add(GuiceBeans.beanNameForKey(key));
            }
        }
        return names.toArray(new String[0]);
    }

    @Override
    @NotNull
    public String[] getBeanDefinitionNames() {
        String[] cached = beanDefinitionNameCache;
        if (cached != null) {
            return Arrays.copyOf(cached, cached.length);
        }
        synchronized (this) {
            if (beanDefinitionNameCache == null) {
                beanDefinitionNameCache = getBeanNamesForType(Object.class);
            }
            return Arrays.copyOf(beanDefinitionNameCache, beanDefinitionNameCache.length);
        }
    }

    @Override
    public boolean containsBean(@NotNull String name) {
        Set<String> set = beanNameSetCache;
        if (set == null) {
            synchronized (this) {
                if (beanNameSetCache == null) {
                    beanNameSetCache = new HashSet<>(Arrays.asList(getBeanDefinitionNames()));
                }
                set = beanNameSetCache;
            }
        }
        return set.contains(name);
    }

    @Override
    @NotNull
    public Environment getEnvironment() {
        return environment;
    }

    @NotNull
    public Injector getInjector() {
        return injector;
    }
}
