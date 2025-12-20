package com.dtc.framework.beans.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 基于类不存在的条件注解
 * 
 * 只有当指定的类不存在于类路径中时，条件才为真。
 * 
 * 示例：
 * <pre>
 * &#64;ConditionalOnMissingClass("com.example.ExternalLibrary")
 * public class FallbackConfiguration {
 *     // 只有当 ExternalLibrary 不存在时才生效
 * }
 * </pre>
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Conditional(OnMissingClassCondition.class)
public @interface ConditionalOnMissingClass {
    
    /**
     * 不应该存在的类名
     * @return 类名数组
     */
    String[] value();
}
