package com.dtc.framework.aop.aspectj.annotation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.aop.Advisor;
import com.dtc.framework.aop.framework.InterceptorRegistry;
import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.annotation.PostConstruct;
import com.dtc.framework.beans.factory.ListableBeanFactory;

/**
 * AspectJ 注解处理器
 * 扫描所有 @Aspect 注解的类，创建并注册 Advisor
 * 
 * 参考 Spring Framework 的 BeanFactoryAspectJAdvisorsBuilder 设计
 * 
 * @author Jun Liu
 * @date 2025.12.17
 */
public class AspectJAnnotationProcessor {
    
    private static final Logger log = LoggerFactory.getLogger(AspectJAnnotationProcessor.class);
    
    private final ListableBeanFactory beanFactory;
    private final AspectJAdvisorFactory advisorFactory;
    
    private InterceptorRegistry interceptorRegistry;
    
    private volatile boolean initialized = false;
    
    public AspectJAnnotationProcessor(@NotNull ListableBeanFactory beanFactory) {
        this.beanFactory = beanFactory;
        this.advisorFactory = new AspectJAdvisorFactory();
    }
    
    /**
     * 设置 InterceptorRegistry（用于依赖注入）
     */
    @Inject
    public void setInterceptorRegistry(@NotNull InterceptorRegistry interceptorRegistry) {
        this.interceptorRegistry = interceptorRegistry;
    }
    
    /**
     * 初始化方法（在 Bean 创建后自动调用）
     * 扫描并注册所有 AspectJ Advisor
     */
    @PostConstruct
    public void initialize() {
        if (initialized) {
            return;
        }
        synchronized (this) {
            if (initialized) {
                return;
            }
            buildAspectJAdvisors();
            initialized = true;
        }
    }
    
    /**
     * 构建并注册所有 AspectJ Advisor
     */
    public void buildAspectJAdvisors() {
        log.info("🔍 Building AspectJ Advisors...");
        
        List<Advisor> advisors = new ArrayList<>();
        
        try {
            // 获取所有 Bean
            Map<String, Object> beans = beanFactory.getBeansOfType(Object.class);
            
            for (Map.Entry<String, Object> entry : beans.entrySet()) {
                String beanName = entry.getKey();
                Object bean = entry.getValue();
                
                if (bean == null) {
                    continue;
                }
                
                Class<?> beanType = bean.getClass();
                
                // 检查是否是切面类
                if (advisorFactory.isAspect(beanType)) {
                    try {
                        // 创建切面实例工厂
                        AspectInstanceFactory aspectInstanceFactory = 
                            new BeanFactoryAspectInstanceFactory(beanFactory, beanName, beanType);
                        
                        // 获取该切面的所有 Advisor
                        List<Advisor> aspectAdvisors = advisorFactory.getAdvisors(aspectInstanceFactory);
                        advisors.addAll(aspectAdvisors);
                        
                        log.info("✅ Found aspect: {} with {} advisors", beanName, aspectAdvisors.size());
                    } catch (Exception e) {
                        log.warn("⚠️  Failed to process aspect: {}", beanName, e);
                    }
                }
            }
            
            // 注册所有 Advisor 到 InterceptorRegistry
            for (Advisor advisor : advisors) {
                // 注意：InterceptorRegistry 需要扩展以支持直接注册 Advisor
                // 这里先使用反射或扩展接口
                registerAdvisor(advisor);
            }
            
            log.info("✅ Registered {} AspectJ Advisors", advisors.size());
            
        } catch (Exception e) {
            log.error("❌ Failed to build AspectJ Advisors", e);
        }
    }
    
    /**
     * 注册 Advisor
     */
    private void registerAdvisor(@NotNull Advisor advisor) {
        interceptorRegistry.addAdvisor(advisor);
    }
}
