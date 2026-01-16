package com.dtc.framework.aop.aspectj.annotation;

import java.lang.reflect.Method;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.framework.aop.AfterReturningAdvice;
import com.dtc.framework.aop.aspectj.AspectJExpressionPointcut;
import com.dtc.framework.aop.aspectj.JoinPoint;

/**
 * AspectJ @AfterReturning 通知实现
 * 
 * 参考 Spring Framework 的 AspectJAfterReturningAdvice 设计
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
public class AspectJAfterReturningAdvice extends AbstractAspectJAdvice implements AfterReturningAdvice {
    
    public AspectJAfterReturningAdvice(
            @NotNull Method aspectJAfterReturningAdviceMethod,
            @NotNull AspectJExpressionPointcut pointcut,
            @NotNull AspectInstanceFactory aspectInstanceFactory) {
        super(aspectJAfterReturningAdviceMethod, pointcut, aspectInstanceFactory);
    }
    
    @Override
    public void afterReturning(
            @Nullable Object returnValue,
            @NotNull Method method,
            @Nullable Object[] args,
            @Nullable Object target) throws Throwable {
        
        // 创建 JoinPoint
        JoinPoint joinPoint = createJoinPoint(method, args, target);
        invokeAdviceMethod(joinPoint, returnValue, null);
    }
    
    /**
     * 创建 JoinPoint 对象
     */
    @NotNull
    private JoinPoint createJoinPoint(@NotNull Method method, @Nullable Object[] args, @Nullable Object target) {
        return new SimpleJoinPoint(method, args, target);
    }
    
    /**
     * 简单的 JoinPoint 实现
     */
    private static class SimpleJoinPoint implements JoinPoint {
        private final Method method;
        private final Object[] args;
        private final Object target;
        
        public SimpleJoinPoint(@NotNull Method method, @Nullable Object[] args, @Nullable Object target) {
            this.method = method;
            this.args = args != null ? args : new Object[0];
            this.target = target;
        }
        
        @Override
        @NotNull
        public Method getMethod() {
            return method;
        }
        
        @Override
        @Nullable
        public Object[] getArgs() {
            return args;
        }
        
        @Override
        @NotNull
        public Object getThis() {
            return target != null ? target : method.getDeclaringClass();
        }
        
        @Override
        @NotNull
        public Object getTarget() {
            return target != null ? target : method.getDeclaringClass();
        }
        
        @Override
        @NotNull
        public String getSignature() {
            return method.getDeclaringClass().getName() + "." + method.getName();
        }
        
        @Override
        @NotNull
        public String getKind() {
            return "method-execution";
        }
    }
}
