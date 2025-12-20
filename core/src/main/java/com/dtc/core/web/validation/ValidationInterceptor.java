package com.dtc.core.web.validation;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.HashSet;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;

import jakarta.inject.Singleton;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validator;

/**
 * 验证拦截器
 * 使用 Bean Validation 验证方法参数
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class ValidationInterceptor {
    
    private static final Logger log = LoggerFactory.getLogger(ValidationInterceptor.class);
    
    private final @NotNull Validator validator;
    
    public ValidationInterceptor() {
        // 创建验证器工厂
        jakarta.validation.ValidatorFactory factory = 
            jakarta.validation.Validation.buildDefaultValidatorFactory();
        this.validator = factory.getValidator();
    }
    
    /**
     * 验证方法参数
     * 
     * @param method 方法
     * @param args 参数值数组
     * @throws ConstraintViolationException 如果验证失败
     */
    public void validate(@NotNull Method method, @NotNull Object[] args) {
        Parameter[] parameters = method.getParameters();
        Set<ConstraintViolation<?>> violations = new HashSet<>();
        
        for (int i = 0; i < parameters.length; i++) {
            Parameter parameter = parameters[i];
            Object arg = args[i];
            
            if (arg == null) {
                continue;
            }
            
            // 检查是否有 @Valid 注解
            if (parameter.isAnnotationPresent(Valid.class)) {
                Set<ConstraintViolation<Object>> paramViolations = validator.validate(arg);
                violations.addAll(paramViolations);
            }
            
            // 验证参数本身（如果有验证注解）
            Set<ConstraintViolation<Object>> paramViolations = validator.validate(arg);
            violations.addAll(paramViolations);
        }
        
        if (!violations.isEmpty()) {
            log.debug("Validation failed for method: {} with {} violations", 
                method.getName(), violations.size());
            throw new ConstraintViolationException(violations);
        }
    }
}
