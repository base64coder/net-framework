package com.dtc.core.validation;

import java.lang.reflect.Method;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * 验证拦截器：通过 Guice AOP 拦截方法调用并执行参数与返回值校验。
 *
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ValidationInterceptor implements MethodInterceptor {

    private static final Logger log = LoggerFactory.getLogger(ValidationInterceptor.class);

    @Override
    @Nullable
    public Object invoke(@NotNull MethodInvocation invocation) throws Throwable {
        Method method = invocation.getMethod();
        Object[] arguments = invocation.getArguments();

        log.debug("Intercepting method call: {}.{}",
                method.getDeclaringClass().getSimpleName(), method.getName());

        try {
            if (AnnotationValidator.needsParameterValidation(method)) {
                AnnotationValidator.validateMethodParameters(method, arguments);
                log.debug("Parameter validation passed for method: {}", method.getName());
            }

            Object result = invocation.proceed();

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
    }
}
