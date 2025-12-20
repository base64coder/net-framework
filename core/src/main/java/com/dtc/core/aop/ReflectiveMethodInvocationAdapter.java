package com.dtc.core.aop;

import java.lang.reflect.Method;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * 反射方法调用适配器
 * 通过反射调用 aopalliance 的 MethodInvocation 接口，避免直接依赖
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ReflectiveMethodInvocationAdapter {
    
    private static final Logger log = LoggerFactory.getLogger(ReflectiveMethodInvocationAdapter.class);
    
    /**
     * 获取方法
     */
    @NotNull
    public static Method getMethod(@NotNull Object invocation) throws Exception {
        Class<?> invocationClass = Class.forName("org.aopalliance.intercept.MethodInvocation");
        Method getMethod = invocationClass.getMethod("getMethod");
        return (Method) getMethod.invoke(invocation);
    }
    
    /**
     * 获取参数
     */
    @NotNull
    public static Object[] getArguments(@NotNull Object invocation) throws Exception {
        Class<?> invocationClass = Class.forName("org.aopalliance.intercept.MethodInvocation");
        Method getArguments = invocationClass.getMethod("getArguments");
        return (Object[]) getArguments.invoke(invocation);
    }
    
    /**
     * 执行 proceed
     */
    @Nullable
    public static Object proceed(@NotNull Object invocation) throws Throwable {
        Class<?> invocationClass = Class.forName("org.aopalliance.intercept.MethodInvocation");
        Method proceed = invocationClass.getMethod("proceed");
        return proceed.invoke(invocation);
    }
    
    /**
     * 创建拦截器代理
     */
    @Nullable
    public static Object createInterceptorProxy(@NotNull Object interceptor) {
        try {
            Class<?> interceptorClass = Class.forName("org.aopalliance.intercept.MethodInterceptor");
            return java.lang.reflect.Proxy.newProxyInstance(
                interceptorClass.getClassLoader(),
                new Class<?>[]{interceptorClass},
                (proxy, method, args) -> {
                    if ("invoke".equals(method.getName()) && args.length == 1) {
                        try {
                            // 调用拦截器的 invoke 方法
                            Method invokeMethod = interceptor.getClass().getMethod("invoke", Object.class);
                            return invokeMethod.invoke(interceptor, args[0]);
                        } catch (Exception e) {
                            throw new RuntimeException("Failed to invoke interceptor", e);
                        }
                    }
                    return null;
                }
            );
        } catch (ClassNotFoundException e) {
            log.debug("aopalliance not available, interceptor proxy creation skipped");
            return null;
        }
    }
}
