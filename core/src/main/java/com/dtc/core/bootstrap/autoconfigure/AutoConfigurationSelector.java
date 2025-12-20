package com.dtc.core.bootstrap.autoconfigure;

import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.beans.annotation.Conditional;
import com.dtc.framework.beans.annotation.ConditionalOnBean;
import com.dtc.framework.beans.annotation.ConditionalOnClass;
import com.dtc.framework.beans.annotation.ConditionalOnMissingBean;
import com.dtc.framework.beans.annotation.ConditionalOnMissingClass;
import com.dtc.framework.beans.annotation.ConditionalOnProperty;
import com.dtc.framework.beans.context.ConditionContext;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import com.dtc.framework.context.ApplicationContext;

/**
 * 自动配置选择器
 * 
 * 根据条件注解筛选出应该加载的自动配置类。
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class AutoConfigurationSelector {
    
    private static final Logger log = LoggerFactory.getLogger(AutoConfigurationSelector.class);
    
    private final ApplicationContext applicationContext;
    private final ConditionContext conditionContext;
    
    public AutoConfigurationSelector(@NotNull ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
        this.conditionContext = new ConditionContextImpl(applicationContext);
    }
    
    /**
     * 选择符合条件的自动配置类
     * 
     * @param configurationClassNames 所有自动配置类名称
     * @return 符合条件的自动配置类名称列表
     */
    @NotNull
    public List<String> selectAutoConfigurations(@NotNull List<String> configurationClassNames) {
        List<String> selected = new ArrayList<>();
        
        for (String className : configurationClassNames) {
            if (shouldInclude(className)) {
                selected.add(className);
                log.debug("Selected auto-configuration class: {}", className);
            } else {
                log.debug("Skipped auto-configuration class: {} (condition not met)", className);
            }
        }
        
        log.info("Selected {} out of {} auto-configuration classes", selected.size(), configurationClassNames.size());
        return selected;
    }
    
    /**
     * 判断是否应该包含该自动配置类
     * 
     * @param className 配置类名称
     * @return 是否应该包含
     */
    private boolean shouldInclude(@NotNull String className) {
        try {
            ClassLoader classLoader = applicationContext.getClass().getClassLoader();
            if (classLoader == null) {
                classLoader = Thread.currentThread().getContextClassLoader();
            }
            Class<?> clazz = Class.forName(className, false, classLoader);
            
            return shouldInclude(clazz);
        } catch (ClassNotFoundException e) {
            log.debug("Auto-configuration class not found: {}", className, e);
            return false;
        } catch (NoClassDefFoundError e) {
            log.debug("Auto-configuration class dependency not found: {}", className, e);
            return false;
        }
    }
    
    /**
     * 判断是否应该包含该自动配置类
     * 
     * @param clazz 配置类
     * @return 是否应该包含
     */
    private boolean shouldInclude(@NotNull Class<?> clazz) {
        // 检查 @ConditionalOnClass
        if (clazz.isAnnotationPresent(ConditionalOnClass.class)) {
            ConditionalOnClass annotation = clazz.getAnnotation(ConditionalOnClass.class);
            if (!checkConditionalOnClass(annotation)) {
                return false;
            }
        }
        
        // 检查 @ConditionalOnMissingClass
        if (clazz.isAnnotationPresent(ConditionalOnMissingClass.class)) {
            ConditionalOnMissingClass annotation = clazz.getAnnotation(ConditionalOnMissingClass.class);
            if (!checkConditionalOnMissingClass(annotation)) {
                return false;
            }
        }
        
        // 检查 @ConditionalOnMissingBean
        if (clazz.isAnnotationPresent(ConditionalOnMissingBean.class)) {
            ConditionalOnMissingBean annotation = clazz.getAnnotation(ConditionalOnMissingBean.class);
            if (!checkConditionalOnMissingBean(annotation)) {
                return false;
            }
        }
        
        // 检查 @ConditionalOnBean
        if (clazz.isAnnotationPresent(ConditionalOnBean.class)) {
            ConditionalOnBean annotation = clazz.getAnnotation(ConditionalOnBean.class);
            if (!checkConditionalOnBean(annotation)) {
                return false;
            }
        }
        
        // 检查 @ConditionalOnProperty
        if (clazz.isAnnotationPresent(ConditionalOnProperty.class)) {
            ConditionalOnProperty annotation = clazz.getAnnotation(ConditionalOnProperty.class);
            if (!checkConditionalOnProperty(annotation)) {
                return false;
            }
        }
        
        // 检查通用 @Conditional
        if (clazz.isAnnotationPresent(Conditional.class)) {
            Conditional annotation = clazz.getAnnotation(Conditional.class);
            if (!checkConditional(annotation, clazz)) {
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * 检查 @ConditionalOnClass 条件
     */
    private boolean checkConditionalOnClass(@NotNull ConditionalOnClass annotation) {
        String[] classNames = annotation.value();
        if (classNames.length == 0) {
            return true;
        }
        
        ClassLoader classLoader = conditionContext.getClassLoader();
        for (String className : classNames) {
            try {
                Class.forName(className, false, classLoader);
            } catch (ClassNotFoundException e) {
                return false;
            }
        }
        return true;
    }
    
    /**
     * 检查 @ConditionalOnMissingBean 条件
     */
    private boolean checkConditionalOnMissingBean(@NotNull ConditionalOnMissingBean annotation) {
        try {
            // 检查类
            Class<?>[] classes = annotation.value();
            if (classes.length > 0) {
                for (Class<?> clazz : classes) {
                    String[] beanNames = applicationContext.getBeanNamesForType(clazz);
                    if (beanNames != null && beanNames.length > 0) {
                        return false;
                    }
                }
            }
            
            // 检查名称
            String[] names = annotation.name();
            if (names.length > 0) {
                // 尝试通过 BeanFactory 检查
                if (applicationContext instanceof DefaultListableBeanFactory) {
                    DefaultListableBeanFactory beanFactory = (DefaultListableBeanFactory) applicationContext;
                    for (String name : names) {
                        if (beanFactory.getBeanDefinition(name) != null) {
                            return false;
                        }
                    }
                } else {
                    // 回退到检查 Bean 名称列表
                    String[] allBeanNames = applicationContext.getBeanDefinitionNames();
                    for (String name : names) {
                        for (String beanName : allBeanNames) {
                            if (name.equals(beanName)) {
                                return false;
                            }
                        }
                    }
                }
            }
            
            return true;
        } catch (Exception e) {
            log.debug("Failed to check ConditionalOnMissingBean", e);
            return true; // 如果检查失败，默认允许
        }
    }
    
    /**
     * 检查 @ConditionalOnMissingClass 条件
     */
    private boolean checkConditionalOnMissingClass(@NotNull ConditionalOnMissingClass annotation) {
        String[] classNames = annotation.value();
        if (classNames.length == 0) {
            return true;
        }
        
        ClassLoader classLoader = conditionContext.getClassLoader();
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
    
    /**
     * 检查 @ConditionalOnBean 条件
     */
    private boolean checkConditionalOnBean(@NotNull ConditionalOnBean annotation) {
        try {
            // 检查类型
            Class<?>[] types = annotation.value();
            for (Class<?> type : types) {
                String[] beanNames = applicationContext.getBeanNamesForType(type);
                if (beanNames == null || beanNames.length == 0) {
                    return false;
                }
            }
            
            // 检查类型名称
            String[] typeNames = annotation.type();
            ClassLoader classLoader = conditionContext.getClassLoader();
            for (String typeName : typeNames) {
                try {
                    Class<?> type = Class.forName(typeName, false, classLoader);
                    String[] beanNames = applicationContext.getBeanNamesForType(type);
                    if (beanNames == null || beanNames.length == 0) {
                        return false;
                    }
                } catch (ClassNotFoundException e) {
                    return false;
                }
            }
            
            // 检查名称
            String[] names = annotation.name();
            for (String name : names) {
                if (!applicationContext.containsBean(name)) {
                    return false;
                }
            }
            
            return true;
        } catch (Exception e) {
            log.debug("Failed to check ConditionalOnBean", e);
            return false;
        }
    }
    
    /**
     * 检查 @ConditionalOnProperty 条件
     */
    private boolean checkConditionalOnProperty(@NotNull ConditionalOnProperty annotation) {
        try {
            com.dtc.framework.beans.env.Environment environment = conditionContext.getEnvironment();
            if (environment == null) {
                return annotation.matchIfMissing();
            }
            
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
        } catch (Exception e) {
            log.debug("Failed to check ConditionalOnProperty", e);
            return false;
        }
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
    
    /**
     * 检查通用 @Conditional 条件
     */
    private boolean checkConditional(@NotNull Conditional annotation, @NotNull AnnotatedElement element) {
        try {
            Class<? extends com.dtc.framework.beans.annotation.Condition> conditionClass = annotation.value();
            com.dtc.framework.beans.annotation.Condition condition = conditionClass.getDeclaredConstructor().newInstance();
            return condition.matches(conditionContext, element);
        } catch (Exception e) {
            log.warn("Failed to evaluate condition: {}", annotation.value().getName(), e);
            return false;
        }
    }
}
