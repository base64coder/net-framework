package com.dtc.framework.aop;

/**
 * 方法拦截器
 * 
 * 统一的方法拦截器接口，继承自 Interceptor 以支持优先级控制
 * 
 * @author Jun Liu
 * @date 2025.12.15
 */
public interface MethodInterceptor extends Interceptor {
    
    /**
     * 拦截方法调用
     * 
     * @param invocation 方法调用上下文
     * @return 方法返回值
     * @throws Throwable 方法执行异常
     */
    Object invoke(MethodInvocation invocation) throws Throwable;
}

