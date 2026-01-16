package com.dtc.framework.aop.aspectj.annotation;

import com.dtc.api.annotations.NotNull;

/**
 * 切面实例工厂接口
 * 
 * 参考 Spring Framework 的 AspectInstanceFactory 设计
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
public interface AspectInstanceFactory {
    
    /**
     * 获取切面实例
     * 
     * @return 切面实例
     */
    @NotNull
    Object getAspectInstance();
    
    /**
     * 获取切面类
     * 
     * @return 切面类
     */
    @NotNull
    Class<?> getAspectClass();
}
