package com.dtc.annotations.ioc;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 后构造注解
 * 标识 Bean 初始化后调用的方法
 * 初始化后回调注解，用于标记 Bean 初始化后执行的方法
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PostConstruct {
}
