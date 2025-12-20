package com.dtc.framework.context.type;

import java.util.Set;

/**
 * 带注解的类型元数据接口
 * 用于条件评估，支持类和方法的元数据
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface AnnotatedTypeMetadata {
    
    /**
     * 获取所有注解类型
     * 
     * @return 注解类型集合
     */
    Set<String> getAnnotationTypes();
    
    /**
     * 检查是否有指定的注解
     * 
     * @param annotationName 注解名称
     * @return 是否有该注解
     */
    boolean hasAnnotation(String annotationName);
    
    /**
     * 检查是否有指定的元注解
     * 
     * @param metaAnnotationName 元注解名称
     * @return 是否有该元注解
     */
    boolean hasMetaAnnotation(String metaAnnotationName);
}
