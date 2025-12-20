package com.dtc.annotations.autoconfigure;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 启用自动配置
 * 
 * 在配置类上使用此注解以启用自动配置机制。
 * 框架会自动扫描并加载所有符合条件的自动配置类。
 * 
 * 自动配置类通过以下方式注册：
 * 1. META-INF/dtc/autoconfigure.imports 文件
 * 2. META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports 文件（兼容 Spring Boot）
 * 
 * 可以通过 exclude 或 excludeName 排除特定的自动配置类。
 * 
 * 示例：
 * <pre>
 * &#64;Configuration
 * &#64;EnableAutoConfiguration
 * public class Application {
 *     // 应用入口
 * }
 * </pre>
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
public @interface EnableAutoConfiguration {
    
    /**
     * 环境属性，用于控制是否启用自动配置
     */
    String ENABLED_OVERRIDE_PROPERTY = "dtc.autoconfigure.enabled";
    
    /**
     * 排除特定的自动配置类
     * @return 要排除的配置类数组
     */
    Class<?>[] exclude() default {};
    
    /**
     * 排除特定的自动配置类名称
     * @return 要排除的配置类名称数组
     */
    String[] excludeName() default {};
}
