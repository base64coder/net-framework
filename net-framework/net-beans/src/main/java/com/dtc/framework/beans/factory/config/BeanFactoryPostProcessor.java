package com.dtc.framework.beans.factory.config;

import com.dtc.framework.beans.exception.BeansException;
import com.dtc.framework.beans.factory.support.ConfigurableListableBeanFactory;

/**
 * Bean 工厂后置处理器接口
 * 允许在 Bean 定义注册后、Bean 实例化前对 BeanFactory 进行后处理
 * 
 * 这是 Spring 的关键扩展点之一，用于：
 * - 修改已注册的 BeanDefinition
 * - 添加新的 BeanDefinition
 * - 修改 BeanFactory 的配置
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface BeanFactoryPostProcessor {
    
    /**
     * 在 Bean 定义注册后、Bean 实例化前调用
     * 可以修改 BeanDefinition 或添加新的 BeanDefinition
     * 
     * @param beanFactory Bean 工厂（可配置的）
     * @throws BeansException 如果处理失败
     */
    void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException;
}
