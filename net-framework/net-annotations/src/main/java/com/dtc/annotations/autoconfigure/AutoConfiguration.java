package com.dtc.annotations.autoconfigure;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 自动配置注解
 * 
 * 标记一个类为自动配置类。自动配置类会在应用启动时根据条件自动加载。
 * 
 * 自动配置类应该：
 * 1. 同时使用 @Configuration 注解（在 net-beans 模块中）
 * 2. 使用 @Conditional 注解来控制是否生效
 * 3. 使用 @ConditionalOnClass 检查类路径中是否存在特定类
 * 4. 使用 @ConditionalOnMissingBean 避免重复配置
 * 
 * 自动配置类通过 META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
 * 或 META-INF/dtc/autoconfigure.imports 文件注册。
 * 
 * 示例：
 * <pre>
 * &#64;Configuration
 * &#64;AutoConfiguration
 * &#64;ConditionalOnClass("com.example.SomeClass")
 * public class MyAutoConfiguration {
 *     // 配置代码
 * }
 * </pre>
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AutoConfiguration {
    
    /**
     * 自动配置类的名称（可选）
     * @return 配置类名称
     */
    String value() default "";
    
    /**
     * 在此配置类之前应该应用的自动配置类
     * @return 配置类数组
     */
    Class<?>[] before() default {};
    
    /**
     * 在此配置类之后应该应用的自动配置类
     * @return 配置类数组
     */
    Class<?>[] after() default {};
    
    /**
     * 在此配置类之前应该应用的自动配置类名称
     * @return 类名数组
     */
    String[] beforeName() default {};
    
    /**
     * 在此配置类之后应该应用的自动配置类名称
     * @return 类名数组
     */
    String[] afterName() default {};
}
