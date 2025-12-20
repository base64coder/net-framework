package com.dtc.framework.expression.dsl.integration;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;

import com.dtc.framework.beans.factory.config.BeanPostProcessor;
import com.dtc.framework.beans.exception.BeansException;
import com.dtc.framework.expression.dsl.DslExpression;
import com.dtc.annotations.ioc.Value;
import com.dtc.framework.expression.dsl.DslExpressionParser;

/**
 * @Value 注解处理器（DSL 表达式支持）
 * 
 * 在 Bean 初始化后处理 @Value 注解中的 DSL 表达式
 * 加载编译期生成的表达式类并注入值
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class DslValueAnnotationProcessor implements BeanPostProcessor {
    
    private final DslExpressionParser expressionParser = new DslExpressionParser();
    
    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        Class<?> beanClass = bean.getClass();
        
        // 处理字段
        for (Field field : beanClass.getDeclaredFields()) {
            Value value = field.getAnnotation(Value.class);
            if (value != null) {
                processField(bean, field, value);
            }
        }
        
        // 处理方法参数（通过反射查找方法）
        for (Method method : beanClass.getDeclaredMethods()) {
            Parameter[] parameters = method.getParameters();
            for (int i = 0; i < parameters.length; i++) {
                Value value = parameters[i].getAnnotation(Value.class);
                if (value != null) {
                    // 注意：方法参数的 @Value DSL 表达式需要在方法调用时处理
                    // 这里只能记录，实际处理需要在方法调用拦截器中
                }
            }
        }
        
        return bean;
    }
    
    /**
     * 处理字段的 @Value 注解（只处理 DSL 表达式）
     */
    private void processField(Object bean, Field field, Value value) {
        try {
            String expressionString = value.value();
            
            // 只处理 DSL 表达式（#{...} 格式）
            if (!expressionString.startsWith("#{") || !expressionString.endsWith("}")) {
                // 属性占位符（${...} 格式），由其他处理器处理
                return;
            }
            
            // 提取 DSL 表达式内容
            expressionString = expressionString.substring(2, expressionString.length() - 1).trim();
            
            // 1. 解析表达式
            DslExpression expression = (DslExpression) expressionParser.parseExpression(expressionString);
            
            // 2. 创建评估上下文
            com.dtc.framework.beans.core.expression.EvaluationContext context = 
                createEvaluationContext(bean);
            
            // 3. 评估表达式
            Object evaluatedValue = expression.evaluate(context);
            
            // 4. 类型转换
            Class<?> fieldType = field.getType();
            evaluatedValue = convertValue(evaluatedValue, fieldType);
            
            // 5. 注入值
            field.setAccessible(true);
            field.set(bean, evaluatedValue);
            
        } catch (Exception e) {
            throw new BeansException("Failed to process @Value DSL expression on field " + 
                field.getName() + " of " + bean.getClass().getName() + ": " + value.value(), e);
        }
    }
    
    /**
     * 创建评估上下文
     */
    private com.dtc.framework.beans.core.expression.EvaluationContext createEvaluationContext(Object bean) {
        // 使用 DSL 模块提供的 SimpleEvaluationContext
        com.dtc.framework.expression.dsl.support.SimpleEvaluationContext context = 
            new com.dtc.framework.expression.dsl.support.SimpleEvaluationContext();
        
        // 设置根对象
        context.setRootObject(bean);
        
        // 注意：StringValueResolver 需要在 BeanFactory 层面设置
        // 这里暂时不设置，由 DefaultListableBeanFactory 负责注入
        
        return context;
        com.dtc.framework.expression.dsl.support.SimpleEvaluationContext context = 
            new com.dtc.framework.expression.dsl.support.SimpleEvaluationContext();
        context.setRootObject(bean);
        return context;
    }
    
    /**
     * 转换值类型
     */
    private Object convertValue(Object value, Class<?> targetType) {
        if (value == null) {
            return null;
        }
        if (targetType.isInstance(value)) {
            return value;
        }
        // TODO: 实现类型转换
        return value;
    }
}
