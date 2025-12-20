package com.dtc.framework.context.annotation;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.framework.beans.annotation.Condition;
import com.dtc.framework.beans.annotation.Conditional;
import com.dtc.framework.beans.context.ConditionContext;

/**
 * 条件评估器
 * 用于评估 @Conditional 注解的条件
 * 支持条件评估缓存，避免重复评估
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class ConditionEvaluator {
    
    private static final Logger log = LoggerFactory.getLogger(ConditionEvaluator.class);
    
    private final ConditionContext conditionContext;
    
    // 条件评估缓存：AnnotatedElement -> 评估结果
    private final Map<AnnotatedElement, Boolean> conditionCache = new ConcurrentHashMap<>();
    
    public ConditionEvaluator(ConditionContext conditionContext) {
        this.conditionContext = conditionContext;
    }
    
    /**
     * 检查是否应该跳过（基于条件装配）
     * 
     * @param element 带注解的元素（类或方法）
     * @return true 表示应该跳过（不注册），false 表示应该注册
     */
    public boolean shouldSkip(AnnotatedElement element) {
        // 检查缓存
        Boolean cached = conditionCache.get(element);
        if (cached != null) {
            return cached;
        }
        
        boolean shouldSkip = evaluateConditions(element);
        conditionCache.put(element, shouldSkip);
        return shouldSkip;
    }
    
    /**
     * 评估条件
     * 
     * @param element 带注解的元素
     * @return true 表示应该跳过（不注册），false 表示应该注册
     */
    private boolean evaluateConditions(AnnotatedElement element) {
        // 1. 检查直接 @Conditional 注解
        if (element.isAnnotationPresent(Conditional.class)) {
            Conditional conditional = element.getAnnotation(Conditional.class);
            if (!evaluateCondition(conditional, element)) {
                return true; // 条件不满足，跳过
            }
        }
        
        // 2. 检查元注解中的 @Conditional
        for (Annotation ann : element.getAnnotations()) {
            Conditional conditional = ann.annotationType().getAnnotation(Conditional.class);
            if (conditional != null) {
                if (!evaluateCondition(conditional, element)) {
                    return true; // 条件不满足，跳过
                }
            }
        }
        
        return false; // 所有条件都满足，不跳过
    }
    
    /**
     * 评估单个条件
     * 
     * @param conditional @Conditional 注解
     * @param element 带注解的元素
     * @return 条件是否满足
     */
    private boolean evaluateCondition(Conditional conditional, AnnotatedElement element) {
        try {
            // conditional.value() 返回单个 Class<? extends Condition>
            Class<? extends Condition> conditionClass = conditional.value();
            
            Condition condition = conditionClass.getDeclaredConstructor().newInstance();
            
            // Condition 接口的 matches 方法签名：matches(ConditionContext, AnnotatedElement)
            if (!condition.matches(conditionContext, element)) {
                log.debug("Condition {} not matched for {}", conditionClass.getName(), element);
                return false;
            }
            
            return true;
        } catch (Exception e) {
            log.warn("Failed to evaluate condition on {}", element, e);
            return false; // 评估失败，默认不满足条件
        }
    }
}
