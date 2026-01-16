package com.dtc.framework.aop.aspectj;

import java.lang.reflect.Method;

/**
 * AspectJ JoinPoint 接口
 * 表示程序执行中的连接点（方法调用）
 * 
 * 参考 Spring Framework 的 JoinPoint 设计
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
public interface JoinPoint {
    
    /**
     * 获取目标方法
     * 
     * @return 方法对象
     */
    Method getMethod();
    
    /**
     * 获取方法参数
     * 
     * @return 参数数组
     */
    Object[] getArgs();
    
    /**
     * 获取目标对象（代理对象）
     * 
     * @return 代理对象
     */
    Object getThis();
    
    /**
     * 获取被代理的目标对象
     * 
     * @return 目标对象
     */
    Object getTarget();
    
    /**
     * 获取方法签名（字符串形式）
     * 
     * @return 方法签名
     */
    String getSignature();
    
    /**
     * 获取连接点类型
     * 
     * @return 连接点类型（如 "method-execution"）
     */
    String getKind();
}
