package com.dtc.core.bootstrap.ioc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.framework.aop.aspectj.annotation.AspectJAnnotationProcessor;
import com.dtc.framework.aop.framework.AopProxyPostProcessor;
import com.dtc.framework.aop.framework.InterceptorRegistry;
import com.dtc.framework.beans.factory.BeanPostProcessor;
import com.dtc.framework.beans.module.AbstractModule;

/**
 * AOP 模块
 * 配置 AOP 相关的依赖注入，包括 AspectJ 注解支持
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public class AopModule extends AbstractModule {
    
    private static final Logger log = LoggerFactory.getLogger(AopModule.class);
    
    @Override
    protected void configure() {
        log.info("Configuring AOP module...");
        
        // 注册 InterceptorRegistry
        bind(InterceptorRegistry.class).asEagerSingleton();
        
        // 注册 AopProxyPostProcessor（BeanPostProcessor）
        bind(BeanPostProcessor.class).to(AopProxyPostProcessor.class).asEagerSingleton();
        
        // 注册 AspectJAnnotationProcessor（在容器初始化后扫描切面）
        bind(AspectJAnnotationProcessor.class).asEagerSingleton();
        
        log.info("AOP module configured successfully");
    }
}
