package com.dtc.framework.context.type;

import java.util.Map;
import java.util.Set;

/**
 * 注解元数据接口
 * 提供对类级别注解的访问，完全基于 ASM 读取，不加载类
 * 
 * 参考 Spring Framework 的 AnnotationMetadata 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface AnnotationMetadata extends ClassMetadata {
    
    /**
     * 获取所有注解类型名称
     * 
     * @return 注解类型名称集合
     */
    Set<String> getAnnotationTypes();
    
    /**
     * 检查是否有指定的注解
     * 
     * @param annotationName 注解的完全限定名
     * @return 是否有该注解
     */
    boolean hasAnnotation(String annotationName);
    
    /**
     * 检查是否有指定的元注解（注解上的注解）
     * 
     * @param metaAnnotationName 元注解的完全限定名
     * @return 是否有该元注解
     */
    boolean hasMetaAnnotation(String metaAnnotationName);
    
    /**
     * 获取指定注解的属性值
     * 
     * @param annotationName 注解的完全限定名
     * @return 注解属性映射，键为属性名，值为属性值
     */
    Map<String, Object> getAnnotationAttributes(String annotationName);
    
    /**
     * 获取指定注解的属性值（支持合并默认值）
     * 
     * @param annotationName 注解的完全限定名
     * @param classValuesAsString 是否将类值转换为字符串
     * @return 注解属性映射
     */
    Map<String, Object> getAnnotationAttributes(String annotationName, boolean classValuesAsString);
    
    /**
     * 获取所有注解的属性值
     * 
     * @return 所有注解的属性值映射，键为注解名称
     */
    Map<String, Map<String, Object>> getAllAnnotationAttributes();
    
    /**
     * 检查是否有任何匹配的注解（包括元注解）
     * 
     * @param annotationNames 注解名称集合
     * @return 是否有任何匹配的注解
     */
    boolean hasAnyAnnotation(String... annotationNames);
    
    /**
     * 检查是否有所有指定的注解
     * 
     * @param annotationNames 注解名称集合
     * @return 是否所有注解都存在
     */
    boolean hasAllAnnotations(String... annotationNames);
}
