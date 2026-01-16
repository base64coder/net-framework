package com.dtc.framework.aop;

public interface ClassFilter {
    
    /**
     * 匹配所有类的过滤器
     */
    ClassFilter TRUE = clazz -> true;
    
    boolean matches(Class<?> clazz);
}

