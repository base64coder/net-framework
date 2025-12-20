package com.dtc.core.bootstrap.autoconfigure;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.autoconfigure.EnableAutoConfiguration;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.framework.context.ApplicationContext;

/**
 * 自动配置处理器
 * 
 * 负责处理 @EnableAutoConfiguration 注解，加载并注册自动配置类。
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class AutoConfigurationProcessor {
    
    private static final Logger log = LoggerFactory.getLogger(AutoConfigurationProcessor.class);
    
    private final ApplicationContext applicationContext;
    
    public AutoConfigurationProcessor(@NotNull ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }
    
    /**
     * 处理自动配置
     * 
     * @param enableAutoConfiguration 启用自动配置的注解（如果存在）
     */
    public void processAutoConfiguration(@Nullable EnableAutoConfiguration enableAutoConfiguration) {
        // 检查是否启用自动配置
        if (!isAutoConfigurationEnabled(enableAutoConfiguration)) {
            log.debug("Auto-configuration is disabled");
            return;
        }
        
        // 加载所有自动配置类
        List<String> allConfigurations = AutoConfigurationLoader.loadAutoConfigurationClasses(
            applicationContext.getClass().getClassLoader());
        
        // 过滤排除的配置类
        Class<?>[] excludes = enableAutoConfiguration != null ? enableAutoConfiguration.exclude() : null;
        String[] excludeNames = enableAutoConfiguration != null ? enableAutoConfiguration.excludeName() : null;
        List<String> configurations = AutoConfigurationLoader.filterExclusions(
            allConfigurations, excludes, excludeNames);
        
        // 根据条件选择配置类
        AutoConfigurationSelector selector = new AutoConfigurationSelector(applicationContext);
        List<String> selectedConfigurations = selector.selectAutoConfigurations(configurations);
        
        // 注册选中的配置类
        registerAutoConfigurations(selectedConfigurations);
    }
    
    /**
     * 检查是否启用自动配置
     */
    private boolean isAutoConfigurationEnabled(@Nullable EnableAutoConfiguration annotation) {
        // 如果注解不存在，默认启用
        if (annotation == null) {
            return true;
        }
        
        // 检查环境变量（使用 ByteBuddy 优化的反射避免直接依赖）
        try {
            java.lang.reflect.Method getEnvMethod = applicationContext.getClass().getMethod("getEnvironment");
            Object environment = com.dtc.framework.beans.factory.bytecode.ReflectionUtils.invokeMethod(
                applicationContext, getEnvMethod);
            if (environment != null) {
                java.lang.reflect.Method getPropertyMethod = environment.getClass()
                    .getMethod("getProperty", String.class);
                String enabled = (String) com.dtc.framework.beans.factory.bytecode.ReflectionUtils.invokeMethod(
                    environment, getPropertyMethod, EnableAutoConfiguration.ENABLED_OVERRIDE_PROPERTY);
                if (enabled != null) {
                    return Boolean.parseBoolean(enabled);
                }
            }
        } catch (Throwable e) {
            // 如果反射失败，使用默认值
        }
        
        // 默认启用
        return true;
    }
    
    /**
     * 注册自动配置类
     */
    private void registerAutoConfigurations(@NotNull List<String> configurationClassNames) {
        for (String className : configurationClassNames) {
            try {
                ClassLoader classLoader = applicationContext.getClass().getClassLoader();
                if (classLoader == null) {
                    classLoader = Thread.currentThread().getContextClassLoader();
                }
                Class<?> clazz = Class.forName(className, false, classLoader);
                
                // 检查是否已经有 @AutoConfiguration 注解
                if (clazz.isAnnotationPresent(com.dtc.annotations.autoconfigure.AutoConfiguration.class)) {
                    // 使用 ByteBuddy 优化的反射调用 register 方法（避免直接依赖）
                    try {
                        java.lang.reflect.Method registerMethod = applicationContext.getClass()
                            .getMethod("register", Class[].class);
                        // 对于可变参数方法，需要将参数数组作为单个 Object 传递
                        // register(Class<?>... componentClasses) 在反射中需要 Class[].class
                        // 传递时，需要将 Class<?>[] 数组作为单个参数传递
                        Class<?>[] classes = new Class<?>[]{clazz};
                        // 使用 Method.invoke 直接调用，避免 ReflectionUtils 的参数包装问题
                        registerMethod.invoke(applicationContext, (Object) classes);
                        log.info("Registered auto-configuration class: {}", className);
                    } catch (NoSuchMethodException e) {
                        // 如果 register 方法不存在，尝试其他方式
                        log.warn("ApplicationContext does not have register method, cannot register: {}", className);
                    } catch (Throwable e) {
                        log.error("Failed to invoke register method", e);
                    }
                } else {
                    log.warn("Class {} is not annotated with @AutoConfiguration, skipping", className);
                }
            } catch (ClassNotFoundException e) {
                log.warn("Failed to load auto-configuration class: {}", className, e);
            } catch (Exception e) {
                log.error("Failed to register auto-configuration class: {}", className, e);
            }
        }
    }
}
