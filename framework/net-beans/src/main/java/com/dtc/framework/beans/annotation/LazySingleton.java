package com.dtc.framework.beans.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 延迟单例注解
 * 标记需要延迟初始化的单例类型
 * 
 * 使用此注解的 Bean 将在第一次请求时才创建实例，之后复用该实例。
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Target({ ElementType.TYPE, ElementType.METHOD })
@Retention(RetentionPolicy.RUNTIME)
public @interface LazySingleton {
}

