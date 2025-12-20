package com.dtc.framework.aop.aspectj.annotation;

import java.lang.reflect.Method;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.framework.aop.Advice;
import com.dtc.framework.aop.aspectj.AspectJExpressionPointcut;
import com.dtc.framework.aop.aspectj.JoinPoint;
import com.dtc.framework.aop.aspectj.ProceedingJoinPoint;
import com.dtc.framework.beans.factory.bytecode.ReflectionUtils;

/**
 * AspectJ Advice 基类
 * 
 * 参考 Spring Framework 的 AbstractAspectJAdvice 设计
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
public abstract class AbstractAspectJAdvice implements Advice {
    
    private static final Logger log = LoggerFactory.getLogger(AbstractAspectJAdvice.class);
    
    protected final Method aspectJAdviceMethod;
    protected final AspectJExpressionPointcut pointcut;
    protected final AspectInstanceFactory aspectInstanceFactory;
    
    private String aspectName = "";
    private int declarationOrder = 0;
    
    @Nullable
    protected String returningName;
    
    @Nullable
    protected String throwingName;
    
    private int joinPointArgumentIndex = -1;
    
    /**
     * 创建 AbstractAspectJAdvice
     * 
     * @param aspectJAdviceMethod 切面通知方法
     * @param pointcut 切点表达式
     * @param aspectInstanceFactory 切面实例工厂
     */
    public AbstractAspectJAdvice(
            @NotNull Method aspectJAdviceMethod,
            @NotNull AspectJExpressionPointcut pointcut,
            @NotNull AspectInstanceFactory aspectInstanceFactory) {
        this.aspectJAdviceMethod = aspectJAdviceMethod;
        this.pointcut = pointcut;
        this.aspectInstanceFactory = aspectInstanceFactory;
        calculateArgumentBindings();
    }
    
    /**
     * 计算参数绑定
     */
    protected void calculateArgumentBindings() {
        Class<?>[] paramTypes = aspectJAdviceMethod.getParameterTypes();
        for (int i = 0; i < paramTypes.length; i++) {
            Class<?> paramType = paramTypes[i];
            
            // 检查是否是 JoinPoint 或 ProceedingJoinPoint
            if (JoinPoint.class.isAssignableFrom(paramType) || ProceedingJoinPoint.class.isAssignableFrom(paramType)) {
                if (joinPointArgumentIndex == -1) {
                    joinPointArgumentIndex = i;
                } else {
                    throw new IllegalStateException(
                        "AspectJ advice method can only have one JoinPoint or ProceedingJoinPoint parameter");
                }
            }
        }
    }
    
    /**
     * 调用通知方法
     * 
     * @param joinPoint JoinPoint 对象
     * @param returnValue 返回值（用于 @AfterReturning）
     * @param throwable 异常（用于 @AfterThrowing）
     * @return 方法返回值
     * @throws Throwable 执行异常
     */
    @Nullable
    protected Object invokeAdviceMethod(
            @Nullable JoinPoint joinPoint,
            @Nullable Object returnValue,
            @Nullable Throwable throwable) throws Throwable {
        
        Object aspectInstance = aspectInstanceFactory.getAspectInstance();
        Object[] args = buildAdviceMethodArguments(joinPoint, returnValue, throwable);
        
        try {
            return ReflectionUtils.invokeMethod(aspectInstance, aspectJAdviceMethod, args);
        } catch (Exception e) {
            log.error("Failed to invoke aspect advice method: {}", aspectJAdviceMethod.getName(), e);
            throw e;
        }
    }
    
    /**
     * 构建通知方法参数
     */
    @NotNull
    private Object[] buildAdviceMethodArguments(
            @Nullable JoinPoint joinPoint,
            @Nullable Object returnValue,
            @Nullable Throwable throwable) {
        
        Class<?>[] paramTypes = aspectJAdviceMethod.getParameterTypes();
        Object[] args = new Object[paramTypes.length];
        
        for (int i = 0; i < paramTypes.length; i++) {
            Class<?> paramType = paramTypes[i];
            
            if (i == joinPointArgumentIndex) {
                args[i] = joinPoint;
            } else if (returnValue != null && paramType.isAssignableFrom(returnValue.getClass())) {
                args[i] = returnValue;
            } else if (throwable != null && paramType.isAssignableFrom(throwable.getClass())) {
                args[i] = throwable;
            } else {
                args[i] = null;
            }
        }
        
        return args;
    }
    
    /**
     * 是否支持 ProceedingJoinPoint
     */
    protected boolean supportsProceedingJoinPoint() {
        return false;
    }
    
    public void setAspectName(@NotNull String aspectName) {
        this.aspectName = aspectName;
    }
    
    public void setDeclarationOrder(int declarationOrder) {
        this.declarationOrder = declarationOrder;
    }
    
    public void setReturningName(@Nullable String returningName) {
        this.returningName = returningName;
    }
    
    public void setThrowingName(@Nullable String throwingName) {
        this.throwingName = throwingName;
    }
    
    @NotNull
    public Method getAspectJAdviceMethod() {
        return aspectJAdviceMethod;
    }
    
    @NotNull
    public AspectJExpressionPointcut getPointcut() {
        return pointcut;
    }
    
    @NotNull
    public String getAspectName() {
        return aspectName;
    }
    
    public int getDeclarationOrder() {
        return declarationOrder;
    }
}
