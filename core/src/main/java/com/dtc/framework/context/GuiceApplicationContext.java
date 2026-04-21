package com.dtc.framework.context;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.beans.env.Environment;
import com.dtc.framework.context.env.StandardEnvironment;
import com.google.inject.Binding;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.TypeLiteral;
import com.google.inject.Provider;
import com.google.inject.name.Named;

/**
 * 包装 Guice {@link Injector} 的 {@link ApplicationContext}。
 */
public class GuiceApplicationContext implements ApplicationContext {

    private static final Logger log = LoggerFactory.getLogger(GuiceApplicationContext.class);

    private final Injector injector;
    private final Environment environment = new StandardEnvironment();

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
        Map<String, T> map = new LinkedHashMap<>();
        for (Map.Entry<Key<?>, Binding<?>> e : injector.getAllBindings().entrySet()) {
            Key<?> key = e.getKey();
            Class<?> raw = key.getTypeLiteral().getRawType();
            if (Provider.class.equals(raw)) {
                continue;
            }
            if (!type.isAssignableFrom(raw)) {
                continue;
            }
            try {
                T inst = type.cast(injector.getInstance(key));
                map.putIfAbsent(beanNameFor(key), inst);
            } catch (RuntimeException ex) {
                if (log.isTraceEnabled()) {
                    log.trace("Skip binding {}: {}", key, ex.toString());
                }
            }
        }
        return map;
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
                names.add(beanNameFor(key));
            }
        }
        return names.toArray(new String[0]);
    }

    @Override
    @NotNull
    public String[] getBeanDefinitionNames() {
        return getBeanNamesForType(Object.class);
    }

    @Override
    public boolean containsBean(@NotNull String name) {
        for (String n : getBeanDefinitionNames()) {
            if (name.equals(n)) {
                return true;
            }
        }
        return false;
    }

    @Override
    @NotNull
    public Environment getEnvironment() {
        return environment;
    }

    @Override
    public void register(Class<?>... componentClasses) {
        log.warn("Guice ApplicationContext does not support dynamic register(); ignored {} class(es)",
                componentClasses != null ? componentClasses.length : 0);
    }

    @NotNull
    public Injector getInjector() {
        return injector;
    }

    private static String beanNameFor(Key<?> key) {
        if (key.getAnnotation() instanceof Named named) {
            return named.value();
        }
        TypeLiteral<?> tl = key.getTypeLiteral();
        return tl.getRawType().getName();
    }
}
