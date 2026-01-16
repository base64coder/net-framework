package com.dtc.framework.beans.annotation;

import java.lang.reflect.AnnotatedElement;

import com.dtc.framework.beans.context.ConditionContext;

/**
 * @ConditionalOnMissingClass 的条件实现
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class OnMissingClassCondition implements Condition {
    
    @Override
    public boolean matches(ConditionContext context, AnnotatedElement metadata) {
        if (!metadata.isAnnotationPresent(ConditionalOnMissingClass.class)) {
            return true;
        }
        
        ConditionalOnMissingClass annotation = metadata.getAnnotation(ConditionalOnMissingClass.class);
        String[] classNames = annotation.value();
        
        if (classNames.length == 0) {
            return true;
        }
        
        ClassLoader classLoader = context != null && context.getClassLoader() != null 
            ? context.getClassLoader() 
            : Thread.currentThread().getContextClassLoader();
        
        // 检查所有类都不应该存在
        for (String className : classNames) {
            try {
                Class.forName(className, false, classLoader);
                // 如果类存在，条件不满足
                return false;
            } catch (ClassNotFoundException e) {
                // 类不存在，继续检查下一个
            }
        }
        
        return true;
    }
}
