package com.dtc.http.config;

import com.dtc.annotations.context.ComponentScan;
import com.dtc.framework.beans.annotation.Configuration;
import jakarta.inject.Singleton;

/**
 * 应用配置类
 * 使用 @ComponentScan 指定要扫描的包路径
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Configuration
@ComponentScan(basePackages = {"com.dtc.http", "com.dtc.core"})
@Singleton
public class ApplicationConfig {
    // 配置类，用于指定组件扫描路径
}
