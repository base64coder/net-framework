package com.dtc.framework.beans.module.matcher;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;

/**
 * Matcher 接口
 * 用于匹配类和方法，兼容 Guice 的 Matcher API
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface Matcher {
    /**
     * 匹配类
     * 
     * @param clazz 要匹配的类
     * @return 如果匹配返回 true
     */
    boolean matches(Class<?> clazz);
    
    /**
     * 匹配方法
     * 
     * @param method 要匹配的方法
     * @param targetClass 目标类
     * @return 如果匹配返回 true
     */
    boolean matches(Method method, Class<?> targetClass);
}

