package com.dtc.core.bootstrap.ioc;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.bootstrap.config.ServerConfiguration;
import com.dtc.framework.beans.module.Module;
import com.dtc.framework.context.AnnotationConfigApplicationContext;
import com.dtc.framework.context.ApplicationContext;

/**
 * IoC 容器工厂
 * 负责创建和配置依赖注入容器
 * 使用自研框架实现
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class IoCContainerFactory {

    private static final Logger log = LoggerFactory.getLogger(IoCContainerFactory.class);

    /**
     * 创建网络服务主容器
     *
     * @param configuration 服务器配置
     * @return 应用上下文
     */
    @Nullable
    public static ApplicationContext bootstrapInjector(@NotNull ServerConfiguration configuration) {
        log.info("Bootstrapping Network Service IoC container...");

        try {
            List<Module> modules = new ArrayList<>();
            
            // 注册核心模块
            modules.add(new SystemInformationModule(configuration));
            modules.add(new LazySingletonModule());
            modules.add(new LifecycleModule());
            modules.add(new ConfigurationModule(configuration));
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

            // 动态加载外部模块
            java.util.ServiceLoader.load(ModuleProvider.class).forEach(provider -> {
                log.info("Loading modules from provider: {}", provider.getClass().getName());
                modules.addAll(provider.getModules());
            });

            // 创建应用上下文（不自动刷新）
            AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
            
            // 注册模块（必须在 refresh() 之前）
            for (Module module : modules) {
                context.registerModule(module);
            }
            
            // 注意：不再手动注册配置类
            // 现在支持从 @ComponentScan 自动提取包路径，或者可以显式调用 scan() 方法
            // 如果配置类有 @ComponentScan 注解，会在 refresh() 时自动提取并扫描
            
            // 刷新上下文以应用所有配置（包括模块和扫描的类）
            // refresh() 方法会自动从 @ComponentScan 提取包路径并扫描
            context.refresh();
            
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
    
    /**
     * 创建扩展系统容器
     */
    @NotNull
    public static ApplicationContext extensionInjector(@NotNull ServerConfiguration configuration) {
        log.info("Bootstrapping Extension System IoC container...");
        
        List<Module> modules = new ArrayList<>();
        modules.add(new SystemInformationModule(configuration));
        modules.add(new ConfigurationModule(configuration));
        modules.add(new LazySingletonModule());
        modules.add(new LifecycleModule());
        modules.add(new ExtensionModule());
        
        // 使用无参构造函数，手动注册模块和刷新
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        for (Module module : modules) {
            context.registerModule(module);
        }
        context.refresh();
        
        log.info("Extension System IoC container bootstrapped successfully");
        return context;
    }

    /**
     * 创建持久化系统容器
     */
    @NotNull
    public static ApplicationContext persistenceInjector(@NotNull ServerConfiguration configuration) {
        log.info("Bootstrapping Persistence System IoC container...");

        List<Module> modules = new ArrayList<>();
        modules.add(new SystemInformationModule(configuration));
        modules.add(new ConfigurationModule(configuration));
        modules.add(new LazySingletonModule());
        modules.add(new LifecycleModule());
        modules.add(new PersistenceModule());
        
        // 使用无参构造函数，手动注册模块和刷新
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        for (Module module : modules) {
            context.registerModule(module);
        }
        context.refresh();
        
        log.info("Persistence System IoC container bootstrapped successfully");
        return context;
    }
}
