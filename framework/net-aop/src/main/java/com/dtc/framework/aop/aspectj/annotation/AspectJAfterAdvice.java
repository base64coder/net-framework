package com.dtc.framework.aop.aspectj.annotation;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.framework.aop.MethodInterceptor;
import com.dtc.framework.aop.MethodInvocation;
import com.dtc.framework.aop.aspectj.AspectJExpressionPointcut;
import com.dtc.framework.aop.aspectj.JoinPoint;

/**
 * AspectJ @After 通知实现
 * 
 * 参考 Spring Framework 的 AspectJAfterAdvice 设计
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
public class AspectJAfterAdvice extends AbstractAspectJAdvice implements MethodInterceptor {
    
    public AspectJAfterAdvice(
            @NotNull java.lang.reflect.Method aspectJAfterAdviceMethod,
            @NotNull AspectJExpressionPointcut pointcut,
            @NotNull AspectInstanceFactory aspectInstanceFactory) {
        super(aspectJAfterAdviceMethod, pointcut, aspectInstanceFactory);
    }
    
    @Override
    @Nullable
    public Object invoke(@NotNull MethodInvocation mi) throws Throwable {
        try {
            return mi.proceed();
        } finally {
            // 无论是否抛出异常，都会执行
            JoinPoint joinPoint = createJoinPoint(mi);
            invokeAdviceMethod(joinPoint, null, null);
        }
    }
    
    /**
     * 创建 JoinPoint 对象
     */
    @NotNull
    private JoinPoint createJoinPoint(@NotNull MethodInvocation mi) {
        return new SimpleJoinPoint(mi.getMethod(), mi.getArguments(), mi.getThis());
    }
    
    /**
     * 简单的 JoinPoint 实现
     */
    private static class SimpleJoinPoint implements JoinPoint {
        private final java.lang.reflect.Method method;
        private final Object[] args;
        private final Object target;
        
        public SimpleJoinPoint(@NotNull java.lang.reflect.Method method, @Nullable Object[] args, @Nullable Object target) {
            this.method = method;
            this.args = args != null ? args : new Object[0];
            this.target = target;
        }
        
        @Override
        @NotNull
        public java.lang.reflect.Method getMethod() {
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
