package com.dtc.core.bootstrap.ioc;

import java.util.Arrays;
import java.util.List;

import com.dtc.framework.context.ApplicationContext;
import com.dtc.framework.context.GuiceApplicationContext;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;
import com.google.inject.Provider;
import com.google.inject.Stage;
import com.google.inject.Singleton;

/**
 * 从 Guice 模块构建 {@link GuiceApplicationContext}（含 {@link ApplicationContext} 自注入）。
 */
public final class GuiceApplicationContexts {

    private GuiceApplicationContexts() {
    }

    public static GuiceApplicationContext create(Module... modules) {
        return create(Arrays.asList(modules));
    }

    public static GuiceApplicationContext create(List<Module> modules) {
        Injector parent = Guice.createInjector(Stage.PRODUCTION, modules);
        GuiceApplicationContext[] holder = new GuiceApplicationContext[1];
        Injector child = parent.createChildInjector(new AbstractModule() {
            @Override
            protected void configure() {
                bind(ApplicationContext.class).toProvider(new Provider<ApplicationContext>() {
                    @Override
                    public ApplicationContext get() {
                        return holder[0];
                    }
                }).in(Singleton.class);
            }
        });
        holder[0] = new GuiceApplicationContext(child);
        return holder[0];
    }
}
