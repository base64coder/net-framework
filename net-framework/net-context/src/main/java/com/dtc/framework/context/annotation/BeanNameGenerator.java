package com.dtc.framework.context.annotation;

import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.support.BeanDefinitionRegistry;

/**
 * Bean 名称生成器接口
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface BeanNameGenerator {
    
    /**
     * 为给定的 BeanDefinition 生成 Bean 名称
     * 
     * @param definition Bean 定义
     * @param registry Bean 定义注册表
     * @return Bean 名称
     */
    String generateBeanName(BeanDefinition definition, BeanDefinitionRegistry registry);
}
