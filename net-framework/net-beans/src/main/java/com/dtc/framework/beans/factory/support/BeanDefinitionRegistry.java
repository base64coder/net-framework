package com.dtc.framework.beans.factory.support;

import com.dtc.framework.beans.factory.config.BeanDefinition;

/**
 * Bean 定义注册表接口
 * 用于注册和管理 BeanDefinition
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface BeanDefinitionRegistry {
    
    /**
     * 注册 BeanDefinition
     * 
     * @param beanName Bean 名称
     * @param beanDefinition Bean 定义
     */
    void registerBeanDefinition(String beanName, BeanDefinition beanDefinition);
    
    /**
     * 检查是否已注册指定名称的 BeanDefinition
     * 
     * @param beanName Bean 名称
     * @return 是否已注册
     */
    boolean containsBeanDefinition(String beanName);
    
    /**
     * 获取 BeanDefinition
     * 
     * @param beanName Bean 名称
     * @return BeanDefinition，如果不存在返回 null
     */
    BeanDefinition getBeanDefinition(String beanName);
    
    /**
     * 获取所有已注册的 Bean 名称
     * 
     * @return Bean 名称数组
     */
    String[] getBeanDefinitionNames();
    
    /**
     * 获取已注册的 BeanDefinition 数量
     * 
     * @return BeanDefinition 数量
     */
    int getBeanDefinitionCount();
}
