package com.dtc.framework.aop.framework;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import com.dtc.framework.aop.MethodInterceptor;
import com.dtc.framework.aop.MethodInvocation;

/**
 * 拦截器链
 * 
 * 管理多个拦截器的执行顺序和调用链
 * 
 * @author Jun Liu
 * @date 2025.12.15
 */
public class InterceptorChain {
    
    private final List<MethodInterceptor> interceptors;
    private final Object target;
    private final Method method;
    private final Object[] arguments;
    
    /**
     * 创建拦截器链
     * 
     * @param interceptors 拦截器列表（会自动按优先级排序）
     * @param target 目标对象
     * @param method 目标方法（可以为 null，运行时查找）
     * @param arguments 方法参数（可以为 null，运行时提供）
     */
    public InterceptorChain(List<MethodInterceptor> interceptors, 
                           Object target, 
                           Method method, 
                           Object[] arguments) {
        // 按优先级排序（数字越小，优先级越高）
        List<MethodInterceptor> sorted = new ArrayList<>(interceptors);
        sorted.sort(Comparator.comparingInt(MethodInterceptor::getOrder));
        
        this.interceptors = Collections.unmodifiableList(sorted);
        this.target = target;
        this.method = method;
        this.arguments = arguments;
    }
    
    /**
     * 创建拦截器链（用于编译期代理，方法在运行时确定）
     */
    public InterceptorChain(List<MethodInterceptor> interceptors, Object target) {
        this(interceptors, target, null, null);
    }
    
    /**
     * 为特定方法查找拦截器（运行时调用）
     */
    public List<MethodInterceptor> findInterceptors(Class<?> targetClass, Method method) {
        // 如果已经有拦截器列表，直接返回
        if (!interceptors.isEmpty()) {
            return interceptors;
        }
        
        // 否则从 InterceptorRegistry 查找
        // 注意：这需要在运行时访问 BeanFactory
        return Collections.emptyList();
    }
    
    /**
     * 执行拦截器链
     * 
     * @param index 当前拦截器索引
     * @return 方法返回值
     * @throws Throwable 方法执行异常
     */
    public Object proceed(int index) throws Throwable {
        if (index >= interceptors.size()) {
            // 所有拦截器执行完毕，调用目标方法
            if (method == null || arguments == null) {
                throw new IllegalStateException("Method and arguments must be set before calling proceed");
            }
            return method.invoke(target, arguments);
        }
        
        MethodInterceptor interceptor = interceptors.get(index);
        ChainMethodInvocation invocation = new ChainMethodInvocation(this, index);
        return interceptor.invoke(invocation);
    }
    
    /**
     * 为特定方法执行拦截器链（运行时调用）
     */
    public Object proceed(Method method, Object[] arguments, int index) throws Throwable {
        // 创建新的拦截器链实例，包含方法信息
        InterceptorChain methodChain = new InterceptorChain(interceptors, target, method, arguments);
        return methodChain.proceed(index);
    }
    
    /**
     * 获取拦截器数量
     */
    public int size() {
        return interceptors.size();
    }
    
    /**
     * 链式方法调用实现
     */
    private static class ChainMethodInvocation implements MethodInvocation {
        private final InterceptorChain chain;
        private final int index;
        
        public ChainMethodInvocation(InterceptorChain chain, int index) {
            this.chain = chain;
            this.index = index;
        }
        
        @Override
        public Method getMethod() {
            return chain.method;
        }
        
        @Override
        public Object[] getArguments() {
            return chain.arguments;
        }
        
        @Override
        public Object getThis() {
            return chain.target;
        }
        
        @Override
        public Object proceed() throws Throwable {
            return chain.proceed(index + 1);
        }
    }
}
