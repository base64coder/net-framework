package com.dtc.annotations.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import com.dtc.annotations.ioc.Component;

/**
 * 控制器增强注解
 * 标识一个类为全局异常处理器，类似于 Spring 的 @ControllerAdvice
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Component
public @interface ControllerAdvice {
    
    /**
     * 指定要处理的控制器包路径
     * 如果为空，则处理所有控制器
     * @return 包路径数组
     */
    String[] basePackages() default {};
    
    /**
     * 指定要处理的控制器类
     * @return 控制器类数组
     */
    Class<?>[] basePackageClasses() default {};
}
