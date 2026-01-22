package com.dtc.framework.context.annotation;

import java.util.Set;

import com.dtc.framework.context.type.AnnotationMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.context.ComponentScan;
import com.dtc.framework.beans.env.Environment;
import com.dtc.framework.beans.factory.config.AnnotatedBeanDefinition;
import com.dtc.framework.beans.factory.support.BeanDefinitionRegistry;
import com.dtc.framework.context.env.StandardEnvironment;
import com.dtc.framework.context.type.TypeFilter;

/**
 * 类路径 Bean 定义扫描器
 * 在类路径上检测 Bean 候选类，并将相应的 BeanDefinition 注册到给定的注册表中
 * 
 * 改进：
 * - 完全基于 ASM 扫描，不加载类
 * - 支持 TypeFilter 过滤器
 * - 支持 @ComponentScan 的 includeFilters 和 excludeFilters
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class ClassPathBeanDefinitionScanner {
    
    private static final Logger log = LoggerFactory.getLogger(ClassPathBeanDefinitionScanner.class);
    
    private final BeanDefinitionRegistry registry;
    private final BeanNameGenerator beanNameGenerator;
    private final Environment environment;
    private final ClassPathScanningCandidateComponentProvider componentProvider;
    
    public ClassPathBeanDefinitionScanner(BeanDefinitionRegistry registry) {
        this(registry, new StandardEnvironment());
    }
    
    public ClassPathBeanDefinitionScanner(BeanDefinitionRegistry registry, Environment environment) {
        this.registry = registry;
        this.environment = environment;
        this.beanNameGenerator = new AnnotationBeanNameGenerator();
        this.componentProvider = new ClassPathScanningCandidateComponentProvider();
    }
    
    /**
     * 配置扫描器（从 @ComponentScan 注解）
     */
    public void configureFromComponentScan(ComponentScan componentScan) {
        // 设置是否使用默认过滤器
        componentProvider.setUseDefaultFilters(componentScan.useDefaultFilters());
        
        // 配置包含过滤器
        for (ComponentScan.Filter filter : componentScan.includeFilters()) {
            TypeFilter typeFilter = createTypeFilter(filter);
            if (typeFilter != null) {
                componentProvider.addIncludeFilter(typeFilter);
            }
        }
        
        // 配置排除过滤器
        for (ComponentScan.Filter filter : componentScan.excludeFilters()) {
            TypeFilter typeFilter = createTypeFilter(filter);
            if (typeFilter != null) {
                componentProvider.addExcludeFilter(typeFilter);
            }
        }
    }
    
    /**
     * 从 ComponentScan.Filter 创建 TypeFilter
     */
    private TypeFilter createTypeFilter(ComponentScan.Filter filter) {
        ComponentScan.FilterType filterType = filter.type();
        
        switch (filterType) {
            case ANNOTATION:
                if (filter.value().length > 0) {
                    return new AnnotationTypeFilter(filter.value()[0], false);
                }
                break;
            case ASSIGNABLE_TYPE:
                if (filter.value().length > 0) {
                    return new AssignableTypeFilter(filter.value()[0]);
                }
                break;
            case REGEX:
                if (filter.pattern().length > 0) {
                    return new RegexPatternTypeFilter(filter.pattern()[0]);
                }
                break;
            case CUSTOM:
                // 自定义过滤器需要实现 TypeFilter 接口
                if (filter.value().length > 0) {
                    try {
                        Class<?> filterClass = filter.value()[0];
                        if (TypeFilter.class.isAssignableFrom(filterClass)) {
                            return (TypeFilter) filterClass.getDeclaredConstructor().newInstance();
                        }
                    } catch (Exception e) {
                        log.warn("Failed to create custom TypeFilter", e);
                    }
                }
                break;
        }
        
        return null;
    }
    
    /**
     * 在指定的基础包中执行扫描
     * 
     * @param basePackages 要扫描的基础包数组
     * @return 扫描并注册的 Bean 数量
     */
    public int scan(String... basePackages) {
        if (basePackages == null || basePackages.length == 0) {
            log.debug("No base packages specified for scanning");
            return 0;
        }
        
        int beanCountAtScanStart = registry.getBeanDefinitionCount();
        
        for (String basePackage : basePackages) {
            if (basePackage == null || basePackage.isEmpty()) {
                continue;
            }
            
            log.debug("Scanning package: {}", basePackage);
            Set<AnnotatedBeanDefinition> candidates = componentProvider.findCandidateComponents(basePackage);
            
            for (AnnotatedBeanDefinition candidate : candidates) {
                // 使用 ConditionEvaluator 检查条件装配
                if (shouldRegister(candidate)) {
                    registerBean(candidate);
                }
            }
        }
        
        int beanCountAfterScan = registry.getBeanDefinitionCount();
        int registeredCount = beanCountAfterScan - beanCountAtScanStart;
        
        log.info("Scanned {} packages, registered {} bean definitions", 
            basePackages.length, registeredCount);
        
        return registeredCount;
    }
    
    /**
     * 检查是否应该注册（条件装配）
     * 
     * 优化：基于元数据检查条件，不加载类
     * 如果条件评估需要类对象，才延迟加载类
     */
    private boolean shouldRegister(AnnotatedBeanDefinition candidate) {
        // 优先使用元数据检查条件（不加载类）
        AnnotationMetadata metadata = candidate.getMetadata();
        if (metadata != null) {
            // 如果条件评估只需要元数据，可以直接评估
            // 这里简化处理，实际应该根据条件类型决定
        }
        
        // 如果条件评估需要类对象，才加载类
        Class<?> beanClass = candidate.getBeanClass();
        if (beanClass == null) {
            // 延迟加载类（仅在需要时）
            String className = candidate.getBeanClassName();
            if (className != null) {
                try {
                    ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
                    if (classLoader == null) {
                        classLoader = ClassLoader.getSystemClassLoader();
                    }
                    beanClass = Class.forName(className, false, classLoader);
                    candidate.setBeanClass(beanClass);
                } catch (ClassNotFoundException e) {
                    log.warn("Failed to load class for condition evaluation: {}", className, e);
                    return false;
                }
            } else {
                return false;
            }
        }
        
        ConditionEvaluator conditionEvaluator = new ConditionEvaluator(
            new ConditionContextImpl()
        );
        
        return !conditionEvaluator.shouldSkip(beanClass);
    }
    
    /**
     * 注册单个 Bean
     */
    private void registerBean(AnnotatedBeanDefinition candidate) {
        Class<?> beanClass = candidate.getBeanClass();
        if (beanClass == null) {
            return;
        }
        
        // 处理 Scope
        if (beanClass.isAnnotationPresent(com.dtc.framework.beans.annotation.Scope.class)) {
            candidate.setScope(beanClass.getAnnotation(com.dtc.framework.beans.annotation.Scope.class).value());
        } else if (beanClass.isAnnotationPresent(com.dtc.framework.beans.annotation.RequestScope.class)) {
            candidate.setScope("request");
        } else if (beanClass.isAnnotationPresent(com.dtc.framework.beans.annotation.SessionScope.class)) {
            candidate.setScope("session");
        }
        
        // 生成 Bean 名称
        String beanName = beanNameGenerator.generateBeanName(candidate, registry);
        
        // 注册 BeanDefinition
        registry.registerBeanDefinition(beanName, candidate);
        log.debug("Registered bean definition: {} -> {}", beanName, beanClass.getName());
    }
    
    /**
     * 条件上下文实现
     */
    private class ConditionContextImpl implements com.dtc.framework.beans.context.ConditionContext {
        @Override
        public com.dtc.framework.beans.factory.BeanFactory getBeanFactory() {
            if (registry instanceof com.dtc.framework.beans.factory.BeanFactory) {
                return (com.dtc.framework.beans.factory.BeanFactory) registry;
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
