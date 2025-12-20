package com.dtc.framework.beans.annotation;

import java.lang.reflect.AnnotatedElement;

import com.dtc.framework.beans.context.ConditionContext;
import com.dtc.framework.beans.env.Environment;

/**
 * @ConditionalOnProperty 的条件实现
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class OnPropertyCondition implements Condition {
    
    @Override
    public boolean matches(ConditionContext context, AnnotatedElement metadata) {
        if (context == null || context.getEnvironment() == null) {
            return true;
        }
        
        if (!metadata.isAnnotationPresent(ConditionalOnProperty.class)) {
            return true;
        }
        
        ConditionalOnProperty annotation = metadata.getAnnotation(ConditionalOnProperty.class);
        Environment environment = context.getEnvironment();
        
        // 获取属性名称
        String[] names = annotation.name();
        if (names.length == 0) {
            names = annotation.value();
        }
        
        if (names.length == 0) {
            return true;
        }
        
        // 获取前缀
        String prefix = annotation.prefix();
        String havingValue = annotation.havingValue();
        boolean matchIfMissing = annotation.matchIfMissing();
        
        // 检查所有属性
        for (String name : names) {
            String fullName = buildPropertyName(prefix, name);
            String propertyValue = environment.getProperty(fullName);
            
            if (propertyValue == null) {
                // 属性不存在
                if (!matchIfMissing) {
                    return false;
                }
                continue;
            }
            
            // 属性存在，检查值
            if (!havingValue.isEmpty()) {
                // 需要匹配特定值
                if (!havingValue.equals(propertyValue)) {
                    return false;
                }
            } else {
                // 只要不等于 "false" 即可
                if ("false".equalsIgnoreCase(propertyValue)) {
                    return false;
                }
            }
        }
        
        return true;
    }
    
    /**
     * 构建完整的属性名
     */
    private String buildPropertyName(String prefix, String name) {
        if (prefix == null || prefix.isEmpty()) {
            return name;
        }
        
        // 如果前缀不以点结尾，添加点
        if (!prefix.endsWith(".")) {
            prefix = prefix + ".";
        }
        
        return prefix + name;
    }
}
