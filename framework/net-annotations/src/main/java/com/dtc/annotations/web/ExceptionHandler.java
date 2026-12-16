package com.dtc.annotations.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 异常处理方法注解
 * 标识一个方法用于处理特定类型的异常，类似于 Spring 的 @ExceptionHandler
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ExceptionHandler {
    
    /**
     * 要处理的异常类型数组
     * 如果为空，则处理所有异常
     * @return 异常类型数组
     */
    Class<? extends Throwable>[] value() default {};
}
