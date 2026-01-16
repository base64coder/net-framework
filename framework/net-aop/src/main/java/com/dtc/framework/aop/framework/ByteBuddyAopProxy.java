package com.dtc.framework.aop.framework;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.Callable;

import net.bytebuddy.ByteBuddy;
import net.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import net.bytebuddy.implementation.MethodDelegation;
import net.bytebuddy.implementation.bind.annotation.AllArguments;
import net.bytebuddy.implementation.bind.annotation.Origin;
import net.bytebuddy.implementation.bind.annotation.RuntimeType;
import net.bytebuddy.implementation.bind.annotation.SuperCall;
import net.bytebuddy.matcher.ElementMatchers;

/**
 * ByteBuddy AOP 代理实现（修复版）
 * 
 * 修复问题：
 * 1. ✅ 所有方法调用都委托到目标对象，而不是代理对象的新实例
 * 2. ✅ 确保使用目标对象的字段和依赖注入的值
 * 3. ✅ 支持 AOP 拦截器链
 * 
 * 实现原理：
 * - 使用 ByteBuddy 创建目标类的子类作为代理
 * - 所有方法调用都通过拦截器委托到原始目标对象
 * - 代理对象本身不持有任何状态，所有逻辑都在目标对象中执行
 */
public class ByteBuddyAopProxy implements AopProxy {
    private final AdvisedSupport advised;
    
    // 缓存生成的代理类，避免重复生成
    private static final java.util.Map<Class<?>, Class<?>> proxyClassCache = 
        new java.util.concurrent.ConcurrentHashMap<>();

    public ByteBuddyAopProxy(AdvisedSupport advised) {
        this.advised = advised;
    }

    @Override
    public Object getProxy() {
        return getProxy(advised.getTargetSource().getTargetClass().getClassLoader());
    }

    @Override
    public Object getProxy(ClassLoader classLoader) {
        Class<?> targetClass = advised.getTargetSource().getTargetClass();
        
        try {
            // 1. 检查缓存
            Class<?> proxyClass = proxyClassCache.get(targetClass);
            if (proxyClass == null) {
                // 2. 生成代理类
                proxyClass = new ByteBuddy()
                        .subclass(targetClass)
                        // 拦截所有非 Object 类的方法
                        .method(ElementMatchers.any()
                                .and(ElementMatchers.not(ElementMatchers.isDeclaredBy(Object.class)))
                                .and(ElementMatchers.not(ElementMatchers.isDeclaredBy(Class.class))))
                        .intercept(MethodDelegation.to(new AopInterceptor(advised)))
                        .make()
                        .load(classLoader, ClassLoadingStrategy.Default.INJECTION)
                        .getLoaded();
                
                // 3. 缓存生成的类
                proxyClassCache.put(targetClass, proxyClass);
            }
            
            // 4. 创建代理实例
            return proxyClass.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new RuntimeException("Failed to create AOP proxy for class: " + targetClass.getName(), e);
        }
    }
    
    /**
     * AOP 拦截器
     * 负责处理方法拦截和委托到目标对象
     * 
     * 关键修复：所有方法调用都委托到原始目标对象，而不是代理对象的新实例
     */
    public static class AopInterceptor {
        private final AdvisedSupport advised;
        
        public AopInterceptor(AdvisedSupport advised) {
            this.advised = advised;
        }
        
        /**
         * 拦截方法调用
         * 
         * @param args 方法参数
         * @param method 被调用的方法
         * @param callable 调用 super 方法的 Callable（不使用，因为我们要委托到目标对象）
         * @return 方法返回值
         */
        @RuntimeType
        public Object intercept(@AllArguments Object[] args,
                                @Origin Method method,
                                @SuperCall Callable<?> callable) throws Throwable {
            // 跳过 Object 类的方法（如 equals, hashCode, toString）
            // 这些方法让代理对象自己处理
            if (method.getDeclaringClass() == Object.class) {
                return callable.call();
            }
            
            // ✅ 从 TargetSource 获取原始目标对象（已初始化的 Bean）
            Object target = advised.getTargetSource().getTarget();
            
            Method targetMethod = method;
            // 如果方法不是在目标类中声明的，尝试查找目标类中的对应方法
            if (method.getDeclaringClass() != advised.getTargetClass()) {
                 try {
                     targetMethod = advised.getTargetClass().getMethod(method.getName(), method.getParameterTypes());
                 } catch (NoSuchMethodException e) {
                     // 如果找不到，使用原方法
                     targetMethod = method;
                 }
            }
            
            // 获取拦截器链
            List<Object> chain = advised.getInterceptorsAndDynamicInterceptionAdvice(targetMethod, advised.getTargetClass());
            
            // 如果没有拦截器，直接调用目标对象的方法
            // ✅ 关键：调用目标对象的方法，而不是代理对象的方法
            if (chain.isEmpty()) {
                return targetMethod.invoke(target, args);
            }
            
            // 转换为 MethodInterceptor 列表
            List<com.dtc.framework.aop.MethodInterceptor> interceptors = new java.util.ArrayList<>();
            for (Object interceptor : chain) {
                if (interceptor instanceof com.dtc.framework.aop.MethodInterceptor) {
                    interceptors.add((com.dtc.framework.aop.MethodInterceptor) interceptor);
                }
            }
            
            // 使用新的 InterceptorChain
            InterceptorChain interceptorChain = new InterceptorChain(interceptors, target, targetMethod, args);
            return interceptorChain.proceed(0);
        }
    }
}

