package com.dtc.framework.context.annotation;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.beans.annotation.Configuration;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.support.BeanDefinitionRegistry;

/**
 * 基于注解的 Bean 名称生成器
 * 默认实现：使用 @Component 或 @Configuration 的 value，否则使用类名（首字母小写）
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class AnnotationBeanNameGenerator implements BeanNameGenerator {
    
    @Override
    public String generateBeanName(BeanDefinition definition, BeanDefinitionRegistry registry) {
        Class<?> beanClass = definition.getBeanClass();
        if (beanClass == null) {
            throw new IllegalArgumentException("BeanDefinition must have a bean class");
        }
        
        // 1. 检查 @Component 注解
        Component component = beanClass.getAnnotation(Component.class);
        if (component != null && !component.value().isEmpty()) {
            return component.value();
        }
        
        // 2. 检查 @Configuration 注解
        Configuration config = beanClass.getAnnotation(Configuration.class);
        if (config != null && !config.value().isEmpty()) {
            return config.value();
        }
        
        // 3. 默认：首字母小写
        String simpleName = beanClass.getSimpleName();
        return Character.toLowerCase(simpleName.charAt(0)) + simpleName.substring(1);
    }
}
