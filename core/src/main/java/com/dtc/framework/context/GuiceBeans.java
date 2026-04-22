package com.dtc.framework.context;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.google.inject.Binding;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.TypeLiteral;
import com.google.inject.Provider;
import com.google.inject.name.Named;

/**
 * 基于 {@link Injector} 的 Bean 枚举（供不依赖 {@link ApplicationContext} 门面的代码使用）。
 */
public final class GuiceBeans {

    private static final Logger log = LoggerFactory.getLogger(GuiceBeans.class);

    private GuiceBeans() {
    }

    /**
     * 对每个可赋值绑定调用 {@link Injector#getInstance(Key)}；{@code Object.class} 会尝试实例化几乎所有单例，仅用于扫描等必要路径。
     */
    @NotNull
    public static <T> Map<String, T> getBeansOfType(@NotNull Injector injector, @NotNull Class<T> type) {
        Map<String, T> map = new LinkedHashMap<>();
        for (Map.Entry<Key<?>, Binding<?>> e : injector.getAllBindings().entrySet()) {
            Key<?> key = e.getKey();
            Class<?> raw = key.getTypeLiteral().getRawType();
            if (Provider.class.equals(raw)) {
                continue;
            }
            // ApplicationContext 在 GuiceApplicationContexts 中于 Injector 构建完成后才可用；
            // getBeansOfType(Object.class) 会遍历到该绑定，若在 loadEagerSingletons 阶段解析会失败。
            if (ApplicationContext.class.equals(raw)) {
                continue;
            }
            if (!type.isAssignableFrom(raw)) {
                continue;
            }
            try {
                T inst = type.cast(injector.getInstance(key));
                map.putIfAbsent(beanNameForKey(key), inst);
            } catch (RuntimeException ex) {
                if (log.isTraceEnabled()) {
                    log.trace("Skip binding {}: {}", key, ex.toString());
                }
            }
        }
        return map;
    }

    @NotNull
    public static String beanNameForKey(@NotNull Key<?> key) {
        if (key.getAnnotation() instanceof Named named) {
            return named.value();
        }
        TypeLiteral<?> tl = key.getTypeLiteral();
        return tl.getRawType().getName();
    }
}
