package com.dtc.framework.context;

/**
 * 可配置的应用上下文接口
 * 提供配置 ApplicationContext 的能力
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface ConfigurableApplicationContext extends ApplicationContext {
    
    /**
     * 刷新应用上下文
     */
    void refresh();
    
    /**
     * 关闭应用上下文
     */
    void close();
}
