package com.dtc.framework.aop.aspectj.annotation;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.framework.aop.MethodInterceptor;
import com.dtc.framework.aop.MethodInvocation;
import com.dtc.framework.aop.aspectj.AspectJExpressionPointcut;
import com.dtc.framework.aop.aspectj.MethodInvocationProceedingJoinPoint;
import com.dtc.framework.aop.aspectj.ProceedingJoinPoint;

/**
 * AspectJ @Around 通知实现
 * 
 * 参考 Spring Framework 的 AspectJAroundAdvice 设计
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
public class AspectJAroundAdvice extends AbstractAspectJAdvice implements MethodInterceptor {
    
    public AspectJAroundAdvice(
            @NotNull java.lang.reflect.Method aspectJAroundAdviceMethod,
            @NotNull AspectJExpressionPointcut pointcut,
            @NotNull AspectInstanceFactory aspectInstanceFactory) {
        super(aspectJAroundAdviceMethod, pointcut, aspectInstanceFactory);
    }
    
    @Override
    protected boolean supportsProceedingJoinPoint() {
        return true;
    }
    
    @Override
    @Nullable
    public Object invoke(@NotNull MethodInvocation mi) throws Throwable {
        // 创建 ProceedingJoinPoint
        ProceedingJoinPoint pjp = new MethodInvocationProceedingJoinPoint(mi);
        
        // 调用通知方法
        return invokeAdviceMethod(pjp, null, null);
    }
}
