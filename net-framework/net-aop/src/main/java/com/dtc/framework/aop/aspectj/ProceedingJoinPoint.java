package com.dtc.framework.aop.aspectj;

/**
 * AspectJ ProceedingJoinPoint 接口
 * 用于 @Around 通知，允许控制方法执行流程
 * 
 * 参考 Spring Framework 的 ProceedingJoinPoint 设计
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
public interface ProceedingJoinPoint extends JoinPoint {
    
    /**
     * 继续执行目标方法
     * 
     * @return 方法返回值
     * @throws Throwable 执行异常
     */
    Object proceed() throws Throwable;
    
    /**
     * 使用新的参数继续执行目标方法
     * 
     * @param args 新的参数数组
     * @return 方法返回值
     * @throws Throwable 执行异常
     */
    Object proceed(Object[] args) throws Throwable;
}
