package com.dtc.framework.context.type;

import java.util.Set;

/**
 * 方法元数据接口
 * 用于存储方法级别的注解信息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface MethodMetadata {
    
    /**
     * 获取方法名称
     * 
     * @return 方法名称
     */
    String getMethodName();
    
    /**
     * 获取返回类型名称
     * 
     * @return 返回类型名称
     */
    String getReturnTypeName();
    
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
