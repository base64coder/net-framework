package com.dtc.framework.aop.support;

import java.lang.reflect.Constructor;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.dtc.framework.aop.IntroductionInterceptor;
import com.dtc.framework.aop.MethodInvocation;

/**
 * 每个目标对象一个委托实例的引入拦截器
 * 
 * 为每个目标对象创建一个独立的委托实例。
 * 这允许每个目标对象维护自己的状态。
 * 
 * 参考 Spring Framework 的 DelegatePerTargetObjectIntroductionInterceptor 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class DelegatePerTargetObjectIntroductionInterceptor 
    extends IntroductionInfoSupport implements IntroductionInterceptor {
    
    private final Class<?> delegateInterface;
    private final Class<?> defaultImplClass;
    private final Map<Object, Object> delegateMap = new ConcurrentHashMap<>();
    
    /**
     * 创建每个目标对象一个委托实例的引入拦截器
     * 
     * @param defaultImplClass 默认实现类
     * @param delegateInterface 委托接口
     */
    public DelegatePerTargetObjectIntroductionInterceptor(Class<?> defaultImplClass, 
                                                          Class<?> delegateInterface) {
        this.defaultImplClass = defaultImplClass;
        this.delegateInterface = delegateInterface;
        implementInterface(delegateInterface);
    }
    
    @Override
    public Object invoke(MethodInvocation mi) throws Throwable {
        if (implementsInterface(mi.getMethod().getDeclaringClass())) {
            // 如果方法属于引入的接口，则委托给委托对象
            Object delegate = getDelegate(mi.getThis());
            return invokeDelegateMethod(mi, delegate);
        }
        // 否则继续执行拦截器链
        return mi.proceed();
    }
    
    /**
     * 获取或创建委托对象
     */
    private Object getDelegate(Object target) {
        return delegateMap.computeIfAbsent(target, k -> {
            try {
                Constructor<?> constructor = defaultImplClass.getDeclaredConstructor();
                constructor.setAccessible(true);
                return constructor.newInstance();
            } catch (Exception e) {
                throw new RuntimeException("Failed to create delegate instance", e);
            }
        });
    }
    
    /**
     * 调用委托对象的方法
     */
    private Object invokeDelegateMethod(MethodInvocation mi, Object delegate) throws Throwable {
        try {
            java.lang.reflect.Method method = mi.getMethod();
            return method.invoke(delegate, mi.getArguments());
        } catch (java.lang.reflect.InvocationTargetException ex) {
            throw ex.getTargetException();
        }
    }
}
