package com.dtc.framework.aop.aspectj;

import java.lang.reflect.Method;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.framework.aop.MethodInvocation;

/**
 * MethodInvocation 到 ProceedingJoinPoint 的适配器
 * 
 * 参考 Spring Framework 的 MethodInvocationProceedingJoinPoint 设计
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
public class MethodInvocationProceedingJoinPoint implements ProceedingJoinPoint {
    
    private final MethodInvocation methodInvocation;
    
    public MethodInvocationProceedingJoinPoint(@NotNull MethodInvocation methodInvocation) {
        this.methodInvocation = methodInvocation;
    }
    
    @Override
    @NotNull
    public Method getMethod() {
        return methodInvocation.getMethod();
    }
    
    @Override
    @Nullable
    public Object[] getArgs() {
        return methodInvocation.getArguments();
    }
    
    @Override
    @NotNull
    public Object getThis() {
        // 返回代理对象
        return methodInvocation.getThis();
    }
    
    @Override
    @NotNull
    public Object getTarget() {
        // 返回目标对象（实际被代理的对象）
        return methodInvocation.getThis();
    }
    
    @Override
    @NotNull
    public String getSignature() {
        Method method = getMethod();
        return method.getDeclaringClass().getName() + "." + method.getName();
    }
    
    @Override
    @NotNull
    public String getKind() {
        return "method-execution";
    }
    
    @Override
    @Nullable
    public Object proceed() throws Throwable {
        return methodInvocation.proceed();
    }
    
    @Override
    @Nullable
    public Object proceed(@Nullable Object[] args) throws Throwable {
        // 注意：我们的 MethodInvocation 接口不支持动态修改参数
        // 如果需要支持，需要扩展 MethodInvocation 接口
        // 这里先使用原始参数
        return methodInvocation.proceed();
    }
}
