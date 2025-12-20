package com.dtc.core.network;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.http.HttpRequestExtension;
import com.dtc.core.network.http.HttpResponseExtension;
import com.dtc.framework.context.ApplicationContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 协议扩展初始化器
 * 自动注册所有协议的扩展实现
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
@Singleton
public class ProtocolExtensionInitializer {
    
    private static final Logger log = LoggerFactory.getLogger(ProtocolExtensionInitializer.class);
    
    private final ProtocolExtensionRegistry registry;
    private final ApplicationContext applicationContext;
    
    @Inject
    public ProtocolExtensionInitializer(
            @NotNull ProtocolExtensionRegistry registry,
            @NotNull ApplicationContext applicationContext) {
        this.registry = registry;
        this.applicationContext = applicationContext;
        // 自动初始化（在构造函数中调用，因为注册为 asEagerSingleton）
        initialize();
    }
    
    /**
     * 初始化并注册所有协议扩展
     */
    private void initialize() {
        log.info("Initializing protocol extensions...");
        
        // 注册 HTTP 扩展
        try {
            HttpRequestExtension httpRequestExtension = applicationContext.getBean(HttpRequestExtension.class);
            HttpResponseExtension httpResponseExtension = applicationContext.getBean(HttpResponseExtension.class);
            registry.registerRequestExtension(httpRequestExtension);
            registry.registerResponseExtension(httpResponseExtension);
            log.info("✅ Registered HTTP protocol extensions");
        } catch (Exception e) {
            log.warn("⚠️  Failed to register HTTP extensions, trying direct instantiation", e);
            try {
                // 回退：直接创建实例
                HttpRequestExtension httpRequestExtension = new HttpRequestExtension();
                HttpResponseExtension httpResponseExtension = new HttpResponseExtension();
                registry.registerRequestExtension(httpRequestExtension);
                registry.registerResponseExtension(httpResponseExtension);
                log.info("✅ Registered HTTP protocol extensions (direct instantiation)");
            } catch (Exception e2) {
                log.error("❌ Failed to register HTTP extensions", e2);
            }
        }
        
        // TODO: 注册其他协议扩展（TCP, UDP, WebSocket, MQTT, Custom）
        // 可以通过 ServiceLoader 或 IoC 容器自动发现和注册
        
        log.info("Protocol extensions initialized successfully");
    }
}
