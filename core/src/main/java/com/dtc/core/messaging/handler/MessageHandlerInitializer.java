package com.dtc.core.messaging.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.annotation.PostConstruct;
import com.dtc.framework.context.ApplicationContext;

import jakarta.inject.Singleton;

/**
 * 消息处理器初始化器
 * 在应用启动时自动扫描并注册所有消息处理器
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class MessageHandlerInitializer {
    
    private static final Logger log = LoggerFactory.getLogger(MessageHandlerInitializer.class);
    
    private final MessageHandlerRegistry registry;
    private final ApplicationContext applicationContext;
    private volatile boolean initialized = false;
    
    @Inject
    public MessageHandlerInitializer(@NotNull MessageHandlerRegistry registry, 
                                     @NotNull ApplicationContext applicationContext) {
        this.registry = registry;
        this.applicationContext = applicationContext;
        // 不再在构造函数中初始化，改为使用 @PostConstruct 避免循环依赖
    }
    
    /**
     * 在 Bean 创建完成后初始化消息处理器
     * 使用 @PostConstruct 确保所有依赖都已注入，避免循环依赖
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
            
            try {
                // 从 @ComponentScan 注解获取扫描包配置
                com.dtc.core.web.ComponentScanConfig scanConfig = 
                    new com.dtc.core.web.ComponentScanConfig(applicationContext);
                java.util.List<String> basePackages = scanConfig.getBasePackages();
                
                // 如果系统属性指定了包路径，优先使用系统属性（向后兼容）
                String systemPackage = System.getProperty("message.handler.scan.package");
                if (systemPackage != null && !systemPackage.isEmpty()) {
                    basePackages = java.util.Collections.singletonList(systemPackage);
                    log.info("Using system property for message handler scan package: {}", systemPackage);
                } else {
                    log.info("Using @ComponentScan configuration for message handler scan packages: {}", basePackages);
                }
                
                // 扫描所有配置的包
                for (String pkg : basePackages) {
                    registry.scanAndRegister(applicationContext, pkg);
                }
                
                log.info("✅ Message handler initialization completed");
                initialized = true;
            } catch (Exception e) {
                log.warn("⚠️  Failed to initialize message handlers: {}", e.getMessage());
                log.debug("Message handler initialization error details", e);
            }
        }
    }
    
    /**
     * 获取消息处理器注册表
     */
    @NotNull
    public MessageHandlerRegistry getRegistry() {
        return registry;
    }
}
