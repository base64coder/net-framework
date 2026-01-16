package com.dtc.framework.aop.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import com.dtc.framework.aop.Ordered;

/**
 * 拦截器顺序注解
 * 
 * 数字越小，优先级越高
 * 
 * @author Jun Liu
 * @date 2025.12.15
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface Order {
    
    /**
     * 优先级值（数字越小，优先级越高）
     */
    int value() default Ordered.LOWEST_PRECEDENCE;
}
