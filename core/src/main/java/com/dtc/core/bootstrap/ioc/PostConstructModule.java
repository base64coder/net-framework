package com.dtc.core.bootstrap.ioc;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.google.inject.AbstractModule;
import com.google.inject.TypeLiteral;
import com.google.inject.matcher.Matchers;
import com.google.inject.spi.InjectionListener;
import com.google.inject.spi.TypeEncounter;
import com.google.inject.spi.TypeListener;

import jakarta.annotation.PostConstruct;

/**
 * 在 Guice 注入完成后调用 {@link PostConstruct} 方法。
 */
public class PostConstructModule extends AbstractModule {

    @Override
    protected void configure() {
        bindListener(Matchers.any(), new TypeListener() {
            @Override
            public <I> void hear(TypeLiteral<I> type, TypeEncounter<I> encounter) {
                encounter.register((InjectionListener<I>) injectee -> invokePostConstruct(injectee));
            }
        });
    }

    private static void invokePostConstruct(Object injectee) {
        List<Class<?>> hierarchy = new ArrayList<>();
        for (Class<?> type = injectee.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            hierarchy.add(type);
        }
        // 仅反转类型层次（子→父 变为 父→子），各类内部的 @PostConstruct 保持 getDeclaredMethods 顺序
        Collections.reverse(hierarchy);

        List<Method> postConstructMethods = new ArrayList<>();
        for (Class<?> type : hierarchy) {
            for (Method m : type.getDeclaredMethods()) {
                if (m.isAnnotationPresent(PostConstruct.class)) {
                    postConstructMethods.add(m);
                }
            }
        }
        for (Method m : postConstructMethods) {
            try {
                m.setAccessible(true);
                m.invoke(injectee);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException("@PostConstruct failed: " + injectee.getClass().getName() + "." + m.getName(),
                        e);
            }
        }
    }
}
