package com.dtc.core.bootstrap.ioc;

import java.lang.reflect.Method;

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
        Class<?> c = injectee.getClass();
        for (Method m : c.getMethods()) {
            if (m.isAnnotationPresent(PostConstruct.class)) {
                try {
                    m.setAccessible(true);
                    m.invoke(injectee);
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException("@PostConstruct failed: " + c.getName() + "." + m.getName(), e);
                }
            }
        }
    }
}
