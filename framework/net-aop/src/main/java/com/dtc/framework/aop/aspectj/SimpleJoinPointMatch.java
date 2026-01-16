package com.dtc.framework.aop.aspectj;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * 简单连接点匹配实现
 * 
 * 提供 JoinPointMatch 的基本实现
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class SimpleJoinPointMatch implements JoinPointMatch {
    
    private final String pointcutExpression;
    private final Map<String, Object> parameterBindings;
    private Object returnValue;
    private Throwable thrownException;
    private final Method method;
    private final Class<?> targetClass;
    
    /**
     * 创建连接点匹配
     * 
     * @param pointcutExpression 切点表达式
     * @param method 目标方法
     * @param targetClass 目标类
     */
    public SimpleJoinPointMatch(String pointcutExpression, Method method, Class<?> targetClass) {
        this.pointcutExpression = pointcutExpression;
        this.method = method;
        this.targetClass = targetClass;
        this.parameterBindings = new HashMap<>();
    }
    
    /**
     * 创建连接点匹配（带参数绑定）
     * 
     * @param pointcutExpression 切点表达式
     * @param method 目标方法
     * @param targetClass 目标类
     * @param parameterBindings 参数绑定映射
     */
    public SimpleJoinPointMatch(String pointcutExpression, Method method, Class<?> targetClass,
                                Map<String, Object> parameterBindings) {
        this.pointcutExpression = pointcutExpression;
        this.method = method;
        this.targetClass = targetClass;
        this.parameterBindings = parameterBindings != null ? 
            new HashMap<>(parameterBindings) : new HashMap<>();
    }
    
    @Override
    public String getPointcutExpression() {
        return pointcutExpression;
    }
    
    @Override
    public Map<String, Object> getParameterBindings() {
        return new HashMap<>(parameterBindings);
    }
    
    @Override
    public Object getParameterBinding(String parameterName) {
        return parameterBindings.get(parameterName);
    }
    
    @Override
    public Object getReturnValue() {
        return returnValue;
    }
    
    /**
     * 设置返回值
     */
    public void setReturnValue(Object returnValue) {
        this.returnValue = returnValue;
    }
    
    @Override
    public Throwable getThrownException() {
        return thrownException;
    }
    
    /**
     * 设置异常
     */
    public void setThrownException(Throwable thrownException) {
        this.thrownException = thrownException;
    }
    
    @Override
    public Method getMethod() {
        return method;
    }
    
    @Override
    public Class<?> getTargetClass() {
        return targetClass;
    }
    
    /**
     * 添加参数绑定
     */
    public void addParameterBinding(String parameterName, Object value) {
        parameterBindings.put(parameterName, value);
    }
}
