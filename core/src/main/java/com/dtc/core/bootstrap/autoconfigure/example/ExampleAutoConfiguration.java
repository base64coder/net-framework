package com.dtc.core.bootstrap.autoconfigure.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.autoconfigure.AutoConfiguration;
import com.dtc.framework.beans.annotation.Bean;
import com.dtc.framework.beans.annotation.ConditionalOnClass;
import com.dtc.framework.beans.annotation.ConditionalOnMissingBean;
import com.dtc.framework.beans.annotation.Configuration;

/**
 * 示例自动配置类
 * 
 * 这是一个示例，展示如何使用 @AutoConfiguration 注解创建自动配置类。
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Configuration
@AutoConfiguration
@ConditionalOnClass("com.dtc.core.bootstrap.autoconfigure.example.ExampleService")
@ConditionalOnMissingBean(ExampleService.class)
public class ExampleAutoConfiguration {
    
    private static final Logger log = LoggerFactory.getLogger(ExampleAutoConfiguration.class);
    
    @Bean
    public ExampleService exampleService() {
        log.info("Creating ExampleService via auto-configuration");
        return new ExampleService();
    }
}
