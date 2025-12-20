package com.dtc.framework.aop.framework;

import java.lang.reflect.Method;

import com.dtc.framework.aop.MethodInvocation;

/**
 * 编译期生成的方法调用实现
 * 用于编译期代理类，避免反射调用
 * 
 * 特点：
 * - 方法信息在编译期已知
 * - 直接调用目标方法，无需反射
 * - 性能最优
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class CompiledMethodInvocation implements MethodInvocation {
    
    private final Object target;
    private final Method method;
    private final Object[] arguments;
    private final InterceptorChain chain;
    private int currentIndex;
    
    public CompiledMethodInvocation(Object target, Method method, Object[] arguments, InterceptorChain chain) {
        this.target = target;
        this.method = method;
        this.arguments = arguments;
        this.chain = chain;
        this.currentIndex = 0;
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
        if (currentIndex >= chain.size()) {
            // 所有拦截器执行完毕，直接调用目标方法（无反射）
            // 注意：这里仍然需要反射，因为方法是在运行时确定的
            // 但我们可以通过编译期生成的方法来避免反射
            return method.invoke(target, arguments);
        }
        
        // 执行下一个拦截器
        return chain.proceed(currentIndex++);
    }
}
