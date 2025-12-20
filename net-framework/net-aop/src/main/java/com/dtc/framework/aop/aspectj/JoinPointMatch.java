package com.dtc.framework.aop.aspectj;

import java.lang.reflect.Method;
import java.util.Map;

/**
 * 连接点匹配信息
 * 
 * 提供切点匹配的详细信息，包括绑定的参数值等。
 * 用于在通知方法中获取切点匹配的详细信息。
 * 
 * 参考 Spring Framework 的 JoinPointMatch 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface JoinPointMatch {
    
    /**
     * 获取匹配的切点表达式
     * 
     * @return 切点表达式
     */
    String getPointcutExpression();
    
    /**
     * 获取绑定的参数值
     * 
     * @return 参数绑定映射，键为参数名，值为参数值
     */
    Map<String, Object> getParameterBindings();
    
    /**
     * 获取绑定的参数值
     * 
     * @param parameterName 参数名
     * @return 参数值，如果不存在则返回 null
     */
    Object getParameterBinding(String parameterName);
    
    /**
     * 获取绑定的返回值
     * 
     * @return 返回值，如果不存在则返回 null
     */
    Object getReturnValue();
    
    /**
     * 获取绑定的异常
     * 
     * @return 异常，如果不存在则返回 null
     */
    Throwable getThrownException();
    
    /**
     * 获取目标方法
     * 
     * @return 目标方法
     */
    Method getMethod();
    
    /**
     * 获取目标类
     * 
     * @return 目标类
     */
    Class<?> getTargetClass();
}
