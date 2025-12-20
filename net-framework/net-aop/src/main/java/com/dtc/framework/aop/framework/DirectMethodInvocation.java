package com.dtc.framework.aop.framework;

import java.lang.reflect.Method;

import com.dtc.framework.aop.MethodInvocation;

/**
 * 直接方法调用实现
 * 用于编译期生成的代理类，支持完全无反射的方法调用
 * 
 * 特点：
 * - 方法调用通过函数式接口实现，避免反射
 * - 方法信息在编译期已知，运行时直接调用
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class DirectMethodInvocation implements MethodInvocation {
    
    private final Object target;
    private final Method method;
    private final Object[] arguments;
    private final java.util.function.Function<Object[], Object> directInvoker;
    private final int interceptorIndex;
    private final java.util.List<com.dtc.framework.aop.MethodInterceptor> interceptors;
    
    /**
     * 创建直接方法调用
     * 
     * @param target 目标对象
     * @param method 目标方法（用于查找拦截器，实际调用不使用）
     * @param arguments 方法参数
     * @param directInvoker 直接调用器（无反射的方法调用）
     * @param interceptors 拦截器列表
     * @param interceptorIndex 当前拦截器索引
     */
    public DirectMethodInvocation(Object target, 
                                  Method method, 
                                  Object[] arguments,
                                  java.util.function.Function<Object[], Object> directInvoker,
                                  java.util.List<com.dtc.framework.aop.MethodInterceptor> interceptors,
                                  int interceptorIndex) {
        this.target = target;
        this.method = method;
        this.arguments = arguments;
        this.directInvoker = directInvoker;
        this.interceptors = interceptors;
        this.interceptorIndex = interceptorIndex;
    }
    
    @Override
    public Method getMethod() {
        return method;
    }
    
    @Override
    public Object[] getArguments() {
        return arguments;
    }
    
    @Override
    public Object getThis() {
        return target;
    }
    
    @Override
    public Object proceed() throws Throwable {
        if (interceptorIndex >= interceptors.size()) {
            // 所有拦截器执行完毕，直接调用目标方法（完全无反射）
            Object result = directInvoker.apply(arguments);
            return result;
        }
        
        // 执行下一个拦截器
        com.dtc.framework.aop.MethodInterceptor interceptor = interceptors.get(interceptorIndex);
        DirectMethodInvocation nextInvocation = new DirectMethodInvocation(
            target, method, arguments, directInvoker, interceptors, interceptorIndex + 1);
        return interceptor.invoke(nextInvocation);
    }
    
    /**
     * 获取拦截器列表
     */
    public java.util.List<com.dtc.framework.aop.MethodInterceptor> getInterceptors() {
        return interceptors;
    }
    
    /**
     * 获取当前拦截器索引
     */
    public int getInterceptorIndex() {
        return interceptorIndex;
    }
}
