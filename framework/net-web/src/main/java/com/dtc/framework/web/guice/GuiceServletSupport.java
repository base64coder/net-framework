package com.dtc.framework.web.guice;

import com.google.inject.Binding;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.TypeLiteral;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 从 Guice {@link Injector} 中收集已绑定且可赋值为某类型的实例（占位实现，供 {@code DispatcherServlet} 使用）。
 * <p>后续可改为显式 {@code Multibinder} 注册 {@code HandlerMapping} / {@code HandlerAdapter}，避免全量扫描绑定。</p>
 */
public final class GuiceServletSupport {

    private GuiceServletSupport() {
    }

    /**
     * 遍历当前 Injector 的绑定，返回类型可赋值为 {@code type} 的实例列表（可能包含重复逻辑类型，占位阶段可接受）。
     */
    public static <T> List<T> instancesAssignableFrom(Injector injector, Class<T> type) {
        List<T> out = new ArrayList<>();
        if (injector == null || type == null) {
            return out;
        }
        for (Map.Entry<Key<?>, Binding<?>> entry : injector.getBindings().entrySet()) {
            Key<?> key = entry.getKey();
            if (key.getTypeLiteral().equals(TypeLiteral.get(Injector.class))) {
                continue;
            }
            Class<?> raw = key.getTypeLiteral().getRawType();
            if (raw == null || !type.isAssignableFrom(raw)) {
                continue;
            }
            try {
                @SuppressWarnings("unchecked")
                T instance = (T) injector.getInstance(key);
                if (instance != null) {
                    out.add(instance);
                }
            } catch (RuntimeException ignored) {
                // 占位：部分绑定无法直接 materialize 时跳过
            }
        }
        return out;
    }
}
