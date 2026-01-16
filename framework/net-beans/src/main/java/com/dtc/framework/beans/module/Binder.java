package com.dtc.framework.beans.module;

import com.dtc.framework.beans.module.matcher.Matcher;
import java.lang.annotation.Annotation;
// 使用反射加载，避免直接依赖
// import org.aopalliance.intercept.MethodInterceptor;

public interface Binder {
    <T> AnnotatedBindingBuilder<T> bind(Class<T> type);
    void install(Module module);
    
    /**
     * Guice 兼容：绑定方法拦截器
     * 
     * @param classMatcher 类匹配器
     * @param methodMatcher 方法匹配器
     * @param interceptors 拦截器数组（使用 Object 避免直接依赖）
     */
    void bindInterceptor(Matcher classMatcher, Matcher methodMatcher, Object... interceptors);
    
    /**
     * Guice 兼容：请求注入依赖到指定对象
     * 
     * @param instance 需要注入依赖的对象实例
     */
    void requestInjection(Object instance);
    
    /**
     * Guice 兼容：绑定 Scope 注解到 Scope 实现
     * 
     * 将 Scope 注解（如 @LazySingleton）与 Scope 实现关联起来。
     * 当 Bean 使用该注解时，将使用对应的 Scope 实现来管理实例。
     * 
     * @param scopeAnnotation Scope 注解类型（必须使用 @ScopeAnnotation 元注解）
     * @param scope Scope 实现
     */
    void bindScope(Class<? extends Annotation> scopeAnnotation, com.dtc.framework.beans.scope.Scope scope);
}

