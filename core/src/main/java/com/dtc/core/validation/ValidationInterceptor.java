package com.dtc.core.validation;

import java.lang.reflect.Method;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.aop.ReflectiveMethodInvocationAdapter;

/**
 * 验证拦截器
 * 通过 AOP 拦截方法调用并执行参数和返回值的验证
 * 使用反射加载 aopalliance 接口，避免直接依赖
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ValidationInterceptor {

    private static final Logger log = LoggerFactory.getLogger(ValidationInterceptor.class);

    /**
     * 调用拦截器（通过反射适配 aopalliance 接口）
     */
    @Nullable
    public Object invoke(@NotNull Object invocation) throws Throwable {
        try {
            // 通过反射获取方法和方法参数
            Method method = ReflectiveMethodInvocationAdapter.getMethod(invocation);
            Object[] arguments = ReflectiveMethodInvocationAdapter.getArguments(invocation);

            // 记录方法调用
            log.debug("Intercepting method call: {}.{}",
                    method.getDeclaringClass().getSimpleName(), method.getName());

            try {
                // 验证参数
                if (AnnotationValidator.needsParameterValidation(method)) {
                    AnnotationValidator.validateMethodParameters(method, arguments);
                    log.debug("Parameter validation passed for method: {}", method.getName());
                }

                // 执行目标方法
                Object result = ReflectiveMethodInvocationAdapter.proceed(invocation);

                // 验证返回值
                AnnotationValidator.validateMethodReturnValue(method, result);

                log.debug("Method execution completed successfully: {}", method.getName());
                return result;

            } catch (IllegalArgumentException e) {
                log.error("Validation failed for method {}: {}", method.getName(), e.getMessage());
                throw e;
            } catch (Exception e) {
                log.error("Method execution failed: {}", method.getName(), e);
                throw e;
            }
        } catch (ClassNotFoundException e) {
            log.debug("aopalliance not available, skipping validation");
            // 如果 aopalliance 不可用，直接执行 proceed
            return ReflectiveMethodInvocationAdapter.proceed(invocation);
        }
    }
}
