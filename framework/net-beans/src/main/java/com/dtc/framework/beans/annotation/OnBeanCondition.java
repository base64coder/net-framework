package com.dtc.framework.beans.annotation;

import java.lang.reflect.AnnotatedElement;

import com.dtc.framework.beans.context.ConditionContext;
import com.dtc.framework.beans.factory.BeanFactory;
import com.dtc.framework.beans.factory.ListableBeanFactory;

/**
 * @ConditionalOnBean 的条件实现
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class OnBeanCondition implements Condition {
    
    @Override
    public boolean matches(ConditionContext context, AnnotatedElement metadata) {
        if (context == null || context.getBeanFactory() == null) {
            return true;
        }
        
        if (!metadata.isAnnotationPresent(ConditionalOnBean.class)) {
            return true;
        }
        
        ConditionalOnBean annotation = metadata.getAnnotation(ConditionalOnBean.class);
        BeanFactory beanFactory = context.getBeanFactory();
        
        // 检查类型
        Class<?>[] types = annotation.value();
        for (Class<?> type : types) {
            if (!hasBeanOfType(beanFactory, type)) {
                return false;
            }
        }
        
        // 检查类型名称
        String[] typeNames = annotation.type();
        ClassLoader classLoader = context.getClassLoader();
        for (String typeName : typeNames) {
            try {
                Class<?> type = Class.forName(typeName, false, classLoader);
                if (!hasBeanOfType(beanFactory, type)) {
                    return false;
                }
            } catch (ClassNotFoundException e) {
                return false;
            }
        }
        
        // 检查名称
        String[] names = annotation.name();
        for (String name : names) {
            if (!beanFactory.containsBean(name)) {
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * 检查是否存在指定类型的 Bean
     */
    private boolean hasBeanOfType(BeanFactory beanFactory, Class<?> type) {
        if (beanFactory instanceof ListableBeanFactory) {
            ListableBeanFactory listableBeanFactory = (ListableBeanFactory) beanFactory;
            String[] beanNames = listableBeanFactory.getBeanNamesForType(type);
            return beanNames != null && beanNames.length > 0;
        }
        
        // 如果不是 ListableBeanFactory，尝试直接获取
        try {
            beanFactory.getBean(type);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
