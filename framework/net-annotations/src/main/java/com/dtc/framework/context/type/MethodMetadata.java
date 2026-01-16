package com.dtc.framework.context.type;

import java.util.Map;
import java.util.Set;

/**
 * 方法元数据接口
 * 提供对方法级别注解和信息的访问，完全基于 ASM 读取，不加载类
 * 
 * 参考 Spring Framework 的 MethodMetadata 设计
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
     * 获取声明该方法的类的完全限定名
     * 
     * @return 类名
     */
    String getDeclaringClassName();
    
    /**
     * 获取返回类型名称
     * 
     * @return 返回类型名称
     */
    String getReturnTypeName();
    
    /**
     * 获取方法是否是抽象的
     * 
     * @return 是否是抽象方法
     */
    boolean isAbstract();
    
    /**
     * 获取方法是否是静态的
     * 
     * @return 是否是静态方法
     */
    boolean isStatic();
    
    /**
     * 获取方法是否是 final 的
     * 
     * @return 是否是 final 方法
     */
    boolean isFinal();
    
    /**
     * 获取方法是否是重写的
     * 
     * @return 是否是重写方法
     */
    boolean isOverridable();
    
    /**
     * 获取所有参数类型名称
     * 
     * @return 参数类型名称数组
     */
    String[] getParameterTypes();
    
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
     * 获取指定注解的属性值
     * 
     * @param annotationName 注解的完全限定名
     * @return 注解属性映射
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
}
