package com.dtc.framework.beans.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 基于 Bean 存在的条件注解
 * 
 * 只有当指定的 Bean 存在时，条件才为真。
 * 
 * 示例：
 * <pre>
 * &#64;ConditionalOnBean(DataSource.class)
 * public class JdbcTemplateConfiguration {
 *     // 只有当 DataSource Bean 存在时才生效
 * }
 * </pre>
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Conditional(OnBeanCondition.class)
public @interface ConditionalOnBean {
    
    /**
     * Bean 的类型
     * @return Bean 类型数组
     */
    Class<?>[] value() default {};
    
    /**
     * Bean 的类型名称（字符串形式）
     * @return Bean 类型名称数组
     */
    String[] type() default {};
    
    /**
     * Bean 的名称
     * @return Bean 名称数组
     */
    String[] name() default {};
}
