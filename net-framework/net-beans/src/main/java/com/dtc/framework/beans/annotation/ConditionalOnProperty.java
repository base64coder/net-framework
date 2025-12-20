package com.dtc.framework.beans.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 基于配置属性的条件注解
 * 
 * 只有当指定的配置属性存在且值匹配时，条件才为真。
 * 
 * 示例：
 * <pre>
 * &#64;ConditionalOnProperty(name = "app.feature.enabled", havingValue = "true")
 * public class FeatureConfiguration {
 *     // 只有当 app.feature.enabled=true 时才生效
 * }
 * </pre>
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Conditional(OnPropertyCondition.class)
public @interface ConditionalOnProperty {
    
    /**
     * 配置属性的名称（别名，等同于 name）
     * @return 属性名称数组
     */
    String[] value() default {};
    
    /**
     * 配置属性的前缀
     * 如果指定了前缀，会自动添加到每个属性名前面
     * @return 前缀
     */
    String prefix() default "";
    
    /**
     * 配置属性的名称
     * 如果指定了 prefix，会与 prefix 组合成完整的属性名
     * @return 属性名称数组
     */
    String[] name() default {};
    
    /**
     * 期望的属性值
     * 如果未指定，只要属性存在且不等于 "false" 即可
     * @return 期望的值
     */
    String havingValue() default "";
    
    /**
     * 如果属性不存在时是否匹配
     * 默认为 false，即属性不存在时不匹配
     * @return 是否在属性缺失时匹配
     */
    boolean matchIfMissing() default false;
}
