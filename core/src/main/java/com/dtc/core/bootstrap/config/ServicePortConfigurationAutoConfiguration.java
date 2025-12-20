package com.dtc.core.bootstrap.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.autoconfigure.AutoConfiguration;
import com.dtc.framework.beans.annotation.Configuration;

/**
 * 服务配置自动配置类
 * 
 * 各个服务的配置类（HttpServiceConfiguration、TcpServiceConfiguration 等）
 * 已经通过 @Component 和 @ConfigurationProperties 自动注册，无需在此手动创建。
 * 
 * 此类主要用于标记自动配置，可以在此添加全局的配置初始化逻辑。
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Configuration
@AutoConfiguration
public class ServicePortConfigurationAutoConfiguration {
    
    private static final Logger log = LoggerFactory.getLogger(ServicePortConfigurationAutoConfiguration.class);
    
    // 各个服务的配置类已经通过 @Component 自动注册
    // 这里可以添加一些全局的配置初始化逻辑
    
    public ServicePortConfigurationAutoConfiguration() {
        log.debug("Service configuration auto-configuration initialized");
    }
}
