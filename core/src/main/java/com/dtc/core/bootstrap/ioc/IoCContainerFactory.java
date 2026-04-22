package com.dtc.core.bootstrap.ioc;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.bootstrap.config.ServerConfiguration;
import com.dtc.framework.context.ApplicationContext;
import com.google.inject.Guice;
import com.google.inject.Module;

/**
 * IoC 容器工厂：使用 Guice {@link com.google.inject.AbstractModule} 与 {@link Guice#createInjector(Module...)}。
 */
public class IoCContainerFactory {

    private static final Logger log = LoggerFactory.getLogger(IoCContainerFactory.class);

    @Nullable
    public static ApplicationContext bootstrapInjector(@NotNull ServerConfiguration configuration) {
        log.info("Bootstrapping Network Service IoC container (Guice)...");

        try {
            List<Module> modules = new ArrayList<>();

            modules.add(new SystemInformationModule(configuration));
            modules.add(new PostConstructModule());
            modules.add(new LifecycleModule());
            modules.add(new ConfigurationModule(configuration));
            modules.add(new ServiceConfigurationModule());
            modules.add(new PersistenceModule());
            modules.add(new NettyModule());
            modules.add(new NetworkServiceMainModule());
            modules.add(new ExtensionModule());
            modules.add(new ExtensionDependencyModule());
            modules.add(new MetricsModule());
            modules.add(new SecurityModule());
            modules.add(new DiagnosticModule());
            modules.add(new SerializationModule());
            modules.add(new QueueModule());
            modules.add(new CodecModule());
            modules.add(new ValidationModule());
            modules.add(new WebModule());
            modules.add(new AopModule());

            ServiceLoader.load(ModuleProvider.class).forEach(provider -> {
                log.info("Loading Guice modules from provider: {}", provider.getClass().getName());
                modules.addAll(provider.getModules());
            });

            for (Module m : ServiceLoader.load(Module.class)) {
                log.info("Loading Guice module from META-INF/services: {}", m.getClass().getName());
                modules.add(m);
            }

            ApplicationContext context = GuiceApplicationContexts.create(modules);
            log.info("Network Service IoC container bootstrapped successfully");
            return context;

        } catch (Exception e) {
            log.error("Failed to bootstrap Network Service IoC container", e);
            if (log.isDebugEnabled()) {
                log.debug("Original Exception: ", e);
            }
            return null;
        }
    }

    @NotNull
    public static ApplicationContext extensionInjector(@NotNull ServerConfiguration configuration) {
        log.info("Bootstrapping Extension System IoC container (Guice)...");

        List<Module> modules = new ArrayList<>();
        modules.add(new SystemInformationModule(configuration));
        modules.add(new ConfigurationModule(configuration));
        modules.add(new ServiceConfigurationModule());
        modules.add(new PostConstructModule());
        modules.add(new LifecycleModule());
        modules.add(new ExtensionModule());

        ApplicationContext context = GuiceApplicationContexts.create(modules);
        log.info("Extension System IoC container bootstrapped successfully");
        return context;
    }

    @NotNull
    public static ApplicationContext persistenceInjector(@NotNull ServerConfiguration configuration) {
        log.info("Bootstrapping Persistence System IoC container (Guice)...");

        List<Module> modules = new ArrayList<>();
        modules.add(new SystemInformationModule(configuration));
        modules.add(new ConfigurationModule(configuration));
        modules.add(new PostConstructModule());
        modules.add(new LifecycleModule());
        modules.add(new PersistenceModule());

        ApplicationContext context = GuiceApplicationContexts.create(modules);
        log.info("Persistence System IoC container bootstrapped successfully");
        return context;
    }
}
