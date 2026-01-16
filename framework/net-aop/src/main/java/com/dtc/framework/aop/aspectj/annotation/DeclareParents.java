package com.dtc.framework.aop.aspectj.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明父类注解
 * 
 * 用于声明匹配的类型具有新的父类（接口）。
 * 这是 AspectJ 的 @DeclareParents 注解的实现。
 * 
 * 使用示例：
 * ```java
 * @Aspect
 * public class UsageTracking {
 *     @DeclareParents(value="com.xyz.service.*+", defaultImpl=DefaultUsageTracked.class)
 *     public static UsageTracked mixin;
 * }
 * ```
 * 
 * 参考 Spring Framework 的 @DeclareParents 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface DeclareParents {
    
    /**
     * 类型模式
     * 指定哪些类型应该实现引入的接口
     * 
     * 例如："com.xyz.service.*+" 表示 com.xyz.service 包及其子包下的所有类型
     * 
     * @return 类型模式
     */
    String value();
    
    /**
     * 默认实现类
     * 如果目标类型没有实现引入的接口，则使用此类的实例作为默认实现
     * 
     * @return 默认实现类
     */
    Class<?> defaultImpl() default DeclareParents.class;
}
