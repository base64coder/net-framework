package com.dtc.annotations.ioc;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 组件注解
 * 标识一个类为容器管理的组件
 * 组件注解，用于标记可被 IoC 容器管理的组件类
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Component {
    
    /**
     * Bean 名称
     * 如果为空，则使用类名（首字母小写）
     * 
     * @return Bean 名称
     */
    String value() default "";
}
