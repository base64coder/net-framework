package com.dtc.core.bootstrap.ioc;

import java.util.ArrayList;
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

/**
 * 从 Guice 模块构建 {@link GuiceApplicationContext}（在同一 {@link Injector} 内绑定 {@link ApplicationContext}）。
 * <p>
 * 不再使用「父 Injector + 子 Injector」拆分：避免双容器心智，且与阶段 B 门面收缩一致。
 * </p>
 */
public final class GuiceApplicationContexts {

    private GuiceApplicationContexts() {
    }

    public static GuiceApplicationContext create(Module... modules) {
        return create(Arrays.asList(modules));
    }

    public static GuiceApplicationContext create(List<Module> modules) {
        final GuiceApplicationContext[] holder = new GuiceApplicationContext[1];
        List<Module> all = new ArrayList<>(modules.size() + 1);
        all.addAll(modules);
        all.add(new AbstractModule() {
            @Override
            protected void configure() {
                // 不可对 ApplicationContext 使用 @Singleton；且须用 DEVELOPMENT 阶段，避免 PRODUCTION 在 holder 赋值前急切实例化依赖 ApplicationContext 的单例。
                bind(ApplicationContext.class).toProvider(new Provider<ApplicationContext>() {
                    @Override
                    public ApplicationContext get() {
                        GuiceApplicationContext ctx = holder[0];
                        if (ctx == null) {
                            throw new IllegalStateException(
                                    "ApplicationContext requested before GuiceApplicationContext is constructed");
                        }
                        return ctx;
                    }
                });
            }
        });
        Injector injector = Guice.createInjector(Stage.DEVELOPMENT, all);
        holder[0] = new GuiceApplicationContext(injector);
        return holder[0];
    }
}
