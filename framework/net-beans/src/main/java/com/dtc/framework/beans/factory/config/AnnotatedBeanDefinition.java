package com.dtc.framework.beans.factory.config;

import java.util.Map;
import java.util.Set;

import com.dtc.framework.context.type.AnnotationMetadata;
import com.dtc.framework.context.type.MethodMetadata;

/**
 * 带注解的 Bean 定义
 * 扩展了 BeanDefinition，包含完整的注解元数据和方法元数据
 * 
 * 用于存储通过注解扫描或注册的 Bean 的完整元数据信息
 * 完全基于 ASM 读取，不加载类，提升性能和避免副作用
 * 
 * 参考 Spring Framework 的 AnnotatedBeanDefinition 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class AnnotatedBeanDefinition extends BeanDefinition {
    
    private AnnotationMetadata metadata;
    private MethodMetadata factoryMethodMetadata;
    
    public AnnotatedBeanDefinition() {
        super();
    }
    
    public AnnotatedBeanDefinition(Class<?> beanClass) {
        super();
        setBeanClass(beanClass);
    }
    
    /**
     * 获取注解元数据
     * 
     * @return 注解元数据
     */
    public AnnotationMetadata getMetadata() {
        return metadata;
    }
    
    /**
     * 设置注解元数据
     * 
     * @param metadata 注解元数据
     */
    public void setMetadata(AnnotationMetadata metadata) {
        this.metadata = metadata;
    }
    
    /**
     * 获取工厂方法元数据（用于 @Bean 方法）
     * 
     * @return 工厂方法元数据
     */
    public MethodMetadata getFactoryMethodMetadata() {
        return factoryMethodMetadata;
    }
    
    /**
     * 设置工厂方法元数据
     * 
     * @param factoryMethodMetadata 工厂方法元数据
     */
    public void setFactoryMethodMetadata(MethodMetadata factoryMethodMetadata) {
        this.factoryMethodMetadata = factoryMethodMetadata;
    }
    
    /**
     * 检查是否有指定的注解
     * 
     * @param annotationName 注解名称
     * @return 是否有该注解
     */
    public boolean hasAnnotation(String annotationName) {
        return metadata != null && metadata.hasAnnotation(annotationName);
    }
    
    /**
     * 检查是否有指定的元注解
     * 
     * @param metaAnnotationName 元注解名称
     * @return 是否有该元注解
     */
    public boolean hasMetaAnnotation(String metaAnnotationName) {
        return metadata != null && metadata.hasMetaAnnotation(metaAnnotationName);
    }
    
    /**
     * 获取指定注解的属性值
     * 
     * @param annotationName 注解名称
     * @return 注解属性映射
     */
    public Map<String, Object> getAnnotationAttributes(String annotationName) {
        return metadata != null ? metadata.getAnnotationAttributes(annotationName) : null;
    }
    
    /**
     * 获取所有注解类型
     * 
     * @return 注解类型集合
     */
    public Set<String> getAnnotationTypes() {
        return metadata != null ? metadata.getAnnotationTypes() : null;
    }
}
