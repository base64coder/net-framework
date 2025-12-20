package com.dtc.annotations.ioc;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 自动装配注解
 * 标识需要自动注入的依赖
 * 自动注入注解，用于标记需要依赖注入的字段、构造方法或方法
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Target({ElementType.CONSTRUCTOR, ElementType.METHOD, ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface Autowired {
    
    /**
     * 是否必需
     * 如果为 true，则依赖必须存在，否则抛出异常
     * 如果为 false，则依赖可以为 null
     * 
     * @return 是否必需
     */
    boolean required() default true;
}
