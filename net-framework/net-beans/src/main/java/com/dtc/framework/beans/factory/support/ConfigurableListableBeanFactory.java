package com.dtc.framework.beans.factory.support;

import com.dtc.framework.beans.factory.ListableBeanFactory;

/**
 * 可配置的可列表 Bean 工厂接口
 * 扩展了 ListableBeanFactory，添加了配置能力
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface ConfigurableListableBeanFactory extends ListableBeanFactory, BeanDefinitionRegistry {
    
    /**
     * 忽略指定类型的自动装配
     * 
     * @param type 要忽略的类型
     */
    void ignoreDependencyType(Class<?> type);
    
    /**
     * 忽略指定接口的自动装配
     * 
     * @param ifc 要忽略的接口
     */
    void ignoreDependencyInterface(Class<?> ifc);
    
    /**
     * 注册可解析的依赖
     * 
     * @param dependencyType 依赖类型
     * @param autowiredValue 自动装配的值
     */
    void registerResolvableDependency(Class<?> dependencyType, Object autowiredValue);
    
    /**
     * 预实例化所有非懒加载的单例 Bean
     */
    void preInstantiateSingletons();
}
