package com.dtc.core.aop.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.aop.After;
import com.dtc.annotations.aop.AfterReturning;
import com.dtc.annotations.aop.AfterThrowing;
import com.dtc.annotations.aop.Around;
import com.dtc.annotations.aop.Aspect;
import com.dtc.annotations.aop.Before;
import com.dtc.annotations.ioc.Component;
import com.dtc.framework.aop.aspectj.JoinPoint;
import com.dtc.framework.aop.aspectj.ProceedingJoinPoint;

/**
 * 日志切面示例
 * 演示如何使用 AspectJ 注解实现 AOP
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
@Aspect
@Component
public class LoggingAspect {
    
    private static final Logger log = LoggerFactory.getLogger(LoggingAspect.class);
    
    /**
     * 前置通知：在方法执行前记录日志
     */
    @Before("execution(* com.dtc.core.service.*.*(..))")
    public void logBefore(JoinPoint joinPoint) {
        log.info("Before method: {}", joinPoint.getSignature());
    }
    
    /**
     * 后置通知：在方法执行后记录日志（无论是否抛出异常）
     */
    @After("execution(* com.dtc.core.service.*.*(..))")
    public void logAfter(JoinPoint joinPoint) {
        log.info("After method: {}", joinPoint.getSignature());
    }
    
    /**
     * 返回后通知：在方法正常返回后记录日志
     */
    @AfterReturning(value = "execution(* com.dtc.core.service.*.*(..))", returning = "result")
    public void logAfterReturning(JoinPoint joinPoint, Object result) {
        log.info("After returning from method: {}, result: {}", joinPoint.getSignature(), result);
    }
    
    /**
     * 异常后通知：在方法抛出异常后记录日志
     */
    @AfterThrowing(value = "execution(* com.dtc.core.service.*.*(..))", throwing = "ex")
    public void logAfterThrowing(JoinPoint joinPoint, Throwable ex) {
        log.error("After throwing from method: {}, exception: {}", joinPoint.getSignature(), ex.getMessage(), ex);
    }
    
    /**
     * 环绕通知：在方法执行前后都可以执行逻辑
     */
    @Around("execution(* com.dtc.core.service.*.*(..))")
    public Object logAround(ProceedingJoinPoint pjp) throws Throwable {
        log.info("Around: Before method: {}", pjp.getSignature());
        try {
            Object result = pjp.proceed();
            log.info("Around: After method: {}, result: {}", pjp.getSignature(), result);
            return result;
        } catch (Throwable ex) {
            log.error("Around: Exception in method: {}", pjp.getSignature(), ex);
            throw ex;
        }
    }
}
