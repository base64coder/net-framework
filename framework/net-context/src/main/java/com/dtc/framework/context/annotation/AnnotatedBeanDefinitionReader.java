package com.dtc.framework.context.annotation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.beans.annotation.Configuration;
import com.dtc.framework.beans.annotation.Scope;
import com.dtc.framework.beans.context.ConditionContext;
import com.dtc.framework.beans.env.Environment;
import com.dtc.framework.beans.factory.BeanFactory;
import com.dtc.framework.beans.factory.config.AnnotatedBeanDefinition;
import com.dtc.framework.beans.factory.support.BeanDefinitionRegistry;
import com.dtc.framework.context.env.StandardEnvironment;

/**
 * 注解驱动的 Bean 定义读取器
 * 用于程序化注册带注解的 Bean 类
 * 
 * 这是 ClassPathBeanDefinitionScanner 的替代方案，适用于显式注册的类
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class AnnotatedBeanDefinitionReader {
    
    private static final Logger log = LoggerFactory.getLogger(AnnotatedBeanDefinitionReader.class);
    
    private final BeanDefinitionRegistry registry;
    private final Environment environment;
    private final ConditionEvaluator conditionEvaluator;
    
    public AnnotatedBeanDefinitionReader(BeanDefinitionRegistry registry) {
        this(registry, new StandardEnvironment());
    }
    
    public AnnotatedBeanDefinitionReader(BeanDefinitionRegistry registry, Environment environment) {
        this.registry = registry;
        this.environment = environment;
        this.conditionEvaluator = new ConditionEvaluator(new ConditionContextImpl());
    }
    
    /**
     * 注册一个或多个组件类
     * 
     * @param componentClasses 组件类数组
     */
    public void register(Class<?>... componentClasses) {
        for (Class<?> componentClass : componentClasses) {
            registerBean(componentClass);
        }
    }
    
    /**
     * 注册单个 Bean 类
     */
    private void registerBean(Class<?> beanClass) {
        // 1. 检查是否是组件类
        if (!isComponentClass(beanClass)) {
            log.debug("Skipping bean registration for {} - not a component class", beanClass.getName());
            return;
        }
        
        // 2. 检查条件装配（使用 ConditionEvaluator）
        if (conditionEvaluator.shouldSkip(beanClass)) {
            log.debug("Skipping bean registration for {} due to condition", beanClass.getName());
            return;
        }
        
        // 3. 创建 AnnotatedBeanDefinition（包含完整的元数据）
        AnnotatedBeanDefinition bd = new AnnotatedBeanDefinition(beanClass);
        
        // 4. 处理 Scope
        if (beanClass.isAnnotationPresent(Scope.class)) {
            bd.setScope(beanClass.getAnnotation(Scope.class).value());
        }
        
        // 5. 生成 Bean 名称
        String beanName = generateBeanName(beanClass);
        
        // 6. 注册 BeanDefinition
        registry.registerBeanDefinition(beanName, bd);
        log.debug("Registered bean definition: {} -> {}", beanName, beanClass.getName());
    }
    
    /**
     * 检查类是否是组件类
     */
    private boolean isComponentClass(Class<?> clazz) {
        return clazz.isAnnotationPresent(Component.class) ||
               clazz.isAnnotationPresent(Configuration.class) ||
               clazz.isAnnotationPresent(com.dtc.annotations.ioc.Service.class) ||
               clazz.isAnnotationPresent(com.dtc.annotations.ioc.Repository.class) ||
               clazz.isAnnotationPresent(com.dtc.annotations.web.RestController.class);
    }
    
    /**
     * 生成 Bean 名称
     */
    private String generateBeanName(Class<?> clazz) {
        Component component = clazz.getAnnotation(Component.class);
        if (component != null && !component.value().isEmpty()) {
            return component.value();
        }
        
        Configuration config = clazz.getAnnotation(Configuration.class);
        if (config != null && !config.value().isEmpty()) {
            return config.value();
        }
        
        // 默认：首字母小写
        String simpleName = clazz.getSimpleName();
        return Character.toLowerCase(simpleName.charAt(0)) + simpleName.substring(1);
    }
    
    
    /**
     * 条件上下文实现
     */
    private class ConditionContextImpl implements ConditionContext {
        @Override
        public BeanFactory getBeanFactory() {
            // 如果 registry 是 BeanFactory，返回它
            if (registry instanceof BeanFactory) {
                return (BeanFactory) registry;
            }
            return null;
        }

        @Override
        public Environment getEnvironment() {
            return environment;
        }

        @Override
        public ClassLoader getClassLoader() {
            return Thread.currentThread().getContextClassLoader();
        }
    }
}
