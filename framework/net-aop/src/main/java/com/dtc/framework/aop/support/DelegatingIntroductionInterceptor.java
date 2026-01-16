package com.dtc.framework.aop.support;

import java.lang.reflect.Method;

import com.dtc.framework.aop.IntroductionInterceptor;
import com.dtc.framework.aop.MethodInvocation;

/**
 * 委托引入拦截器
 * 
 * 将方法调用委托给指定的委托对象。
 * 这是实现引入功能的一种简单方式。
 * 
 * 参考 Spring Framework 的 DelegatingIntroductionInterceptor 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class DelegatingIntroductionInterceptor extends IntroductionInfoSupport 
    implements IntroductionInterceptor {
    
    private final Object delegate;
    
    /**
     * 创建委托引入拦截器
     * 
     * @param delegate 委托对象（必须实现要引入的接口）
     */
    public DelegatingIntroductionInterceptor(Object delegate) {
        this.delegate = delegate;
        implementInterfaces(delegate.getClass());
    }
    
    /**
     * 实现接口
     * 从委托对象的类中提取所有接口
     */
    private void implementInterfaces(Class<?> delegateClass) {
        Class<?>[] interfaces = delegateClass.getInterfaces();
        for (Class<?> intf : interfaces) {
            implementInterface(intf);
        }
    }
    
    @Override
    public Object invoke(MethodInvocation mi) throws Throwable {
        if (implementsInterface(mi.getMethod().getDeclaringClass())) {
            // 如果方法属于引入的接口，则委托给委托对象
            return invokeDelegateMethod(mi);
        }
        // 否则继续执行拦截器链
        return mi.proceed();
    }
    
    /**
     * 调用委托对象的方法
     */
    private Object invokeDelegateMethod(MethodInvocation mi) throws Throwable {
        Method method = mi.getMethod();
        try {
            return method.invoke(delegate, mi.getArguments());
        } catch (java.lang.reflect.InvocationTargetException ex) {
            throw ex.getTargetException();
        }
    }
    
    /**
     * 获取委托对象
     */
    protected Object getDelegate() {
        return delegate;
    }
}
