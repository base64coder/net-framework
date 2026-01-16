package com.dtc.framework.beans.module;

import com.dtc.framework.beans.module.matcher.Matcher;
import java.lang.annotation.Annotation;
// 使用反射加载，避免直接依赖
// import org.aopalliance.intercept.MethodInterceptor;

/**
 * 抽象模块基类，用于兼容 Guice 的 AbstractModule 用法
 * 提供与 Google Guice AbstractModule 完全兼容的 API
 */
public abstract class AbstractModule implements Module {
    
    private Binder binder;

    @Override
    public final void configure(Binder binder) {
        this.binder = binder;
        try {
            configure();
        } finally {
            this.binder = null;
        }
    }

    /**
     * 子类实现此方法进行配置
     */
    protected abstract void configure();

    protected <T> AnnotatedBindingBuilder<T> bind(Class<T> type) {
        if (binder == null) {
            throw new IllegalStateException("Binder is not active. bind() can only be used inside configure()");
        }
        return binder.bind(type);
    }
    
    protected void install(Module module) {
        if (binder == null) {
            throw new IllegalStateException("Binder is not active");
        }
        binder.install(module);
    }
    
    /**
     * Guice 兼容：绑定方法拦截器
     * 
     * @param classMatcher 类匹配器
     * @param methodMatcher 方法匹配器
     * @param interceptors 拦截器数组（使用 Object 避免直接依赖）
     */
    protected void bindInterceptor(Matcher classMatcher, Matcher methodMatcher, Object... interceptors) {
        if (binder == null) {
            throw new IllegalStateException("Binder is not active");
        }
        binder.bindInterceptor(classMatcher, methodMatcher, interceptors);
    }
    
    /**
     * Guice 兼容：请求注入依赖到指定对象
     * 
     * @param instance 需要注入依赖的对象实例
     */
    protected void requestInjection(Object instance) {
        if (binder == null) {
            throw new IllegalStateException("Binder is not active");
        }
        binder.requestInjection(instance);
    }
    
    /**
     * Guice 兼容：绑定 Scope 注解到 Scope 实现
     * 
     * @param scopeAnnotation Scope 注解类型
     * @param scope Scope 实现
     */
    protected void bindScope(Class<? extends Annotation> scopeAnnotation, com.dtc.framework.beans.scope.Scope scope) {
        if (binder == null) {
            throw new IllegalStateException("Binder is not active");
        }
        binder.bindScope(scopeAnnotation, scope);
    }
}

