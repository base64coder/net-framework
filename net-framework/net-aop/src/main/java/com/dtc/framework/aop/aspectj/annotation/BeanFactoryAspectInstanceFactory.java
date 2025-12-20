package com.dtc.framework.aop.aspectj.annotation;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.beans.exception.BeansException;
import com.dtc.framework.beans.factory.BeanFactory;

/**
 * 基于 BeanFactory 的切面实例工厂
 * 
 * 参考 Spring Framework 的 BeanFactoryAspectInstanceFactory 设计
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
public class BeanFactoryAspectInstanceFactory implements AspectInstanceFactory {
    
    private final BeanFactory beanFactory;
    private final String beanName;
    private final Class<?> aspectClass;
    
    public BeanFactoryAspectInstanceFactory(
            @NotNull BeanFactory beanFactory,
            @NotNull String beanName,
            @NotNull Class<?> aspectClass) {
        this.beanFactory = beanFactory;
        this.beanName = beanName;
        this.aspectClass = aspectClass;
    }
    
    @Override
    @NotNull
    public Object getAspectInstance() {
        try {
            return beanFactory.getBean(beanName);
        } catch (BeansException e) {
            throw new IllegalStateException("Failed to get aspect instance: " + beanName, e);
        }
    }
    
    @Override
    @NotNull
    public Class<?> getAspectClass() {
        return aspectClass;
    }
}
