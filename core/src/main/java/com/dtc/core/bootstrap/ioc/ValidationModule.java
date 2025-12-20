package com.dtc.core.bootstrap.ioc;

import com.dtc.core.aop.ReflectiveMethodInvocationAdapter;
import com.dtc.core.validation.ValidationInterceptor;
import com.dtc.framework.beans.module.AbstractModule;
import com.dtc.framework.beans.module.matcher.Matchers;

/**
 * 验证模块
 * 配置验证拦截器
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ValidationModule extends AbstractModule {

    @Override
    protected void configure() {
        // 创建验证拦截器（使用反射适配器）
        ValidationInterceptor validationInterceptor = new ValidationInterceptor();
        
        // 创建反射代理，适配 aopalliance 接口
        Object interceptorProxy = ReflectiveMethodInvocationAdapter.createInterceptorProxy(validationInterceptor);
        if (interceptorProxy == null) {
            // aopalliance 不可用，跳过拦截器配置
            return;
        }

        // 配置拦截器
        // 拦截所有带有 @NotNull 或 @Nullable 注解的方法
        bindInterceptor(
                Matchers.any(), // 所有类
                Matchers.any(), // 所有方法
                interceptorProxy);

        // 可以限制拦截范围，例如只拦截特定包下的方法
        // bindInterceptor(
        // Matchers.inSubpackage("com.dtc.core"),
        // Matchers.any(),
        // interceptorProxy
        // );
    }
}
