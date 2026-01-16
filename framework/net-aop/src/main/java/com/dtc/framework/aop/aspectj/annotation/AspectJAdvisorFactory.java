package com.dtc.framework.aop.aspectj.annotation;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.aop.After;
import com.dtc.annotations.aop.AfterReturning;
import com.dtc.annotations.aop.AfterThrowing;
import com.dtc.annotations.aop.Around;
import com.dtc.annotations.aop.Before;
import com.dtc.annotations.aop.Pointcut;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.framework.aop.Advice;
import com.dtc.framework.aop.Advisor;
import com.dtc.framework.aop.aspectj.AspectJExpressionPointcut;
import com.dtc.framework.aop.support.DefaultPointcutAdvisor;

/**
 * AspectJ Advisor 工厂
 * 解析 @Aspect 类并创建 Advisor
 * 
 * 参考 Spring Framework 的 ReflectiveAspectJAdvisorFactory 设计
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
public class AspectJAdvisorFactory {
    
    private static final Logger log = LoggerFactory.getLogger(AspectJAdvisorFactory.class);
    
    // 通知方法排序器（按执行顺序）
    private static final Comparator<Method> ADVICE_METHOD_COMPARATOR = Comparator
        .comparing((Method m) -> {
            // @Around 优先级最高，然后是 @Before, @After, @AfterReturning, @AfterThrowing
            if (m.isAnnotationPresent(Around.class)) return 0;
            if (m.isAnnotationPresent(Before.class)) return 1;
            if (m.isAnnotationPresent(After.class)) return 2;
            if (m.isAnnotationPresent(AfterReturning.class)) return 3;
            if (m.isAnnotationPresent(AfterThrowing.class)) return 4;
            return 5;
        })
        .thenComparing(Method::getName);
    
    /**
     * 判断类是否是切面类
     */
    public boolean isAspect(@NotNull Class<?> clazz) {
        return clazz.isAnnotationPresent(com.dtc.annotations.aop.Aspect.class);
    }
    
    /**
     * 验证切面类
     */
    public void validate(@NotNull Class<?> aspectClass) {
        if (!isAspect(aspectClass)) {
            throw new IllegalArgumentException("Class " + aspectClass.getName() + " is not annotated with @Aspect");
        }
    }
    
    /**
     * 获取切面类的所有 Advisor
     * 
     * @param aspectInstanceFactory 切面实例工厂
     * @return Advisor 列表
     */
    @NotNull
    public List<Advisor> getAdvisors(@NotNull AspectInstanceFactory aspectInstanceFactory) {
        Class<?> aspectClass = aspectInstanceFactory.getAspectClass();
        validate(aspectClass);
        
        List<Advisor> advisors = new ArrayList<>();
        
        // 获取所有通知方法（排除 @Pointcut 方法）
        List<Method> adviceMethods = getAdviceMethods(aspectClass);
        
        for (Method method : adviceMethods) {
            Advisor advisor = getAdvisor(method, aspectInstanceFactory, 0, aspectClass.getSimpleName());
            if (advisor != null) {
                advisors.add(advisor);
            }
        }
        
        return advisors;
    }
    
    /**
     * 获取单个方法的 Advisor
     */
    @Nullable
    public Advisor getAdvisor(
            @NotNull Method candidateAdviceMethod,
            @NotNull AspectInstanceFactory aspectInstanceFactory,
            int declarationOrder,
            @NotNull String aspectName) {
        
        // 获取切点表达式
        AspectJExpressionPointcut pointcut = getPointcut(candidateAdviceMethod, aspectInstanceFactory.getAspectClass());
        if (pointcut == null) {
            return null;
        }
        
        // 创建 Advice
        Advice advice = getAdvice(candidateAdviceMethod, pointcut, aspectInstanceFactory, declarationOrder, aspectName);
        if (advice == null) {
            return null;
        }
        
        return new DefaultPointcutAdvisor(pointcut, advice);
    }
    
    /**
     * 获取 Advice
     */
    @Nullable
    public Advice getAdvice(
            @NotNull Method candidateAdviceMethod,
            @NotNull AspectJExpressionPointcut pointcut,
            @NotNull AspectInstanceFactory aspectInstanceFactory,
            int declarationOrder,
            @NotNull String aspectName) {
        
        Class<?> aspectClass = aspectInstanceFactory.getAspectClass();
        validate(aspectClass);
        
        // 根据注解类型创建不同的 Advice
        if (candidateAdviceMethod.isAnnotationPresent(Around.class)) {
            AspectJAroundAdvice advice = new AspectJAroundAdvice(candidateAdviceMethod, pointcut, aspectInstanceFactory);
            advice.setAspectName(aspectName);
            advice.setDeclarationOrder(declarationOrder);
            return advice;
        } else if (candidateAdviceMethod.isAnnotationPresent(Before.class)) {
            AspectJMethodBeforeAdvice advice = new AspectJMethodBeforeAdvice(candidateAdviceMethod, pointcut, aspectInstanceFactory);
            advice.setAspectName(aspectName);
            advice.setDeclarationOrder(declarationOrder);
            return advice;
        } else if (candidateAdviceMethod.isAnnotationPresent(After.class)) {
            AspectJAfterAdvice advice = new AspectJAfterAdvice(candidateAdviceMethod, pointcut, aspectInstanceFactory);
            advice.setAspectName(aspectName);
            advice.setDeclarationOrder(declarationOrder);
            return advice;
        } else if (candidateAdviceMethod.isAnnotationPresent(AfterReturning.class)) {
            AspectJAfterReturningAdvice advice = new AspectJAfterReturningAdvice(candidateAdviceMethod, pointcut, aspectInstanceFactory);
            AfterReturning afterReturning = candidateAdviceMethod.getAnnotation(AfterReturning.class);
            if (afterReturning != null && !afterReturning.returning().isEmpty()) {
                advice.setReturningName(afterReturning.returning());
            }
            advice.setAspectName(aspectName);
            advice.setDeclarationOrder(declarationOrder);
            return advice;
        } else if (candidateAdviceMethod.isAnnotationPresent(AfterThrowing.class)) {
            AspectJAfterThrowingAdvice advice = new AspectJAfterThrowingAdvice(candidateAdviceMethod, pointcut, aspectInstanceFactory);
            AfterThrowing afterThrowing = candidateAdviceMethod.getAnnotation(AfterThrowing.class);
            if (afterThrowing != null && !afterThrowing.throwing().isEmpty()) {
                advice.setThrowingName(afterThrowing.throwing());
            }
            advice.setAspectName(aspectName);
            advice.setDeclarationOrder(declarationOrder);
            return advice;
        }
        
        return null;
    }
    
    /**
     * 获取切点表达式
     */
    @Nullable
    private AspectJExpressionPointcut getPointcut(@NotNull Method candidateAdviceMethod, @NotNull Class<?> aspectClass) {
        String pointcutExpression = extractPointcutExpression(candidateAdviceMethod);
        if (pointcutExpression == null || pointcutExpression.isEmpty()) {
            return null;
        }
        
        AspectJExpressionPointcut pointcut = new AspectJExpressionPointcut();
        try {
            pointcut.setExpression(pointcutExpression);
            return pointcut;
        } catch (Exception e) {
            log.warn("Failed to parse pointcut expression: {}", pointcutExpression, e);
            return null;
        }
    }
    
    /**
     * 提取切点表达式
     */
    @Nullable
    private String extractPointcutExpression(@NotNull Method method) {
        // 检查各种通知注解
        java.lang.annotation.Annotation[] annotations = method.getAnnotations();
        for (java.lang.annotation.Annotation ann : annotations) {
            if (ann instanceof Before) {
                return ((Before) ann).value();
            } else if (ann instanceof After) {
                return ((After) ann).value();
            } else if (ann instanceof Around) {
                return ((Around) ann).value();
            } else if (ann instanceof AfterReturning) {
                return ((AfterReturning) ann).value();
            } else if (ann instanceof AfterThrowing) {
                return ((AfterThrowing) ann).value();
            } else if (ann instanceof Pointcut) {
                // @Pointcut 方法不创建 Advisor，但可以用于引用
                return ((Pointcut) ann).value();
            }
        }
        return null;
    }
    
    /**
     * 获取所有通知方法（排除 @Pointcut 方法）
     */
    @NotNull
    private List<Method> getAdviceMethods(@NotNull Class<?> aspectClass) {
        List<Method> methods = new ArrayList<>();
        
        for (Method method : aspectClass.getDeclaredMethods()) {
            // 排除 @Pointcut 方法
            if (method.isAnnotationPresent(Pointcut.class)) {
                continue;
            }
            
            // 检查是否是通知方法
            if (method.isAnnotationPresent(Before.class) ||
                method.isAnnotationPresent(After.class) ||
                method.isAnnotationPresent(Around.class) ||
                method.isAnnotationPresent(AfterReturning.class) ||
                method.isAnnotationPresent(AfterThrowing.class)) {
                methods.add(method);
            }
        }
        
        // 按执行顺序排序
        methods.sort(ADVICE_METHOD_COMPARATOR);
        
        return methods;
    }
}
