package com.dtc.framework.context;

/**
 * 应用上下文初始化器
 * 在 ApplicationContext 刷新之前执行初始化逻辑
 * 
 * 使用方式：
 * 1. 实现此接口
 * 2. 在 META-INF/spring.factories 中注册（如果支持）
 * 3. 或在 ApplicationContext 创建时手动调用
 * 
 * 参考 Spring Framework 的 ApplicationContextInitializer 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@FunctionalInterface
public interface ApplicationContextInitializer<C extends ConfigurableApplicationContext> {
    
    /**
     * 初始化应用上下文
     * 
     * @param applicationContext 应用上下文
     */
    void initialize(C applicationContext);
}
