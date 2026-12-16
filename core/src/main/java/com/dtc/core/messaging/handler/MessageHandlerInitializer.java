package com.dtc.core.messaging.handler;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.bootstrap.launcher.StartupHook;
import com.dtc.core.bootstrap.scan.ComponentScanConfig;
import com.dtc.core.extensions.ExtensionManager;
import com.dtc.core.messaging.MessageHandlerRegistry;
import com.google.inject.Injector;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 消息处理器初始化器：在扩展加载完成、Netty 启动前的 {@link StartupHook} 阶段扫描并注册 Handler。
 */
@Singleton
public class MessageHandlerInitializer implements StartupHook {

    private static final Logger log = LoggerFactory.getLogger(MessageHandlerInitializer.class);

    /** 扩展 JAR 内 @MessageHandler 所在根包 */
    private static final String EXTENSION_HANDLER_ROOT = "com.dtc";

    private final MessageHandlerRegistry registry;
    private final Injector injector;
    private final ExtensionManager extensionManager;
    private volatile boolean initialized = false;
    private final Set<ClassLoader> seenExtensionClassLoaders = new LinkedHashSet<>();

    @Inject
    public MessageHandlerInitializer(
            @NotNull MessageHandlerRegistry registry,
            @NotNull Injector injector,
            @NotNull ExtensionManager extensionManager) {
        this.registry = registry;
        this.injector = injector;
        this.extensionManager = extensionManager;
    }

    @Override
    public void onServerStartup() {
        refreshHandlers();
    }

    @Override
    public void onServerShutdown() {
        // no-op
    }

    /**
     * 扫描 core 与已加载扩展中的 @MessageHandler（扩展须在调用前完成加载）。
     */
    public synchronized void refreshHandlers() {
        if (initialized) {
            return;
        }
        try {
            registry.clear();

            Set<String> packagesToScan = new LinkedHashSet<>();
            ComponentScanConfig scanConfig = new ComponentScanConfig(injector);
            packagesToScan.addAll(scanConfig.getBasePackages());

            String systemPackage = System.getProperty("message.handler.scan.package");
            if (systemPackage != null && !systemPackage.isEmpty()) {
                packagesToScan.clear();
                packagesToScan.add(systemPackage);
                log.info("Using system property for message handler scan package: {}", systemPackage);
            } else {
                log.info("Message handler scan base packages: {}", packagesToScan);
            }

            ClassLoader appClassLoader = Thread.currentThread().getContextClassLoader();
            if (appClassLoader == null) {
                appClassLoader = MessageHandlerInitializer.class.getClassLoader();
            }

            for (String pkg : packagesToScan) {
                registry.scanAndRegister(injector, pkg, appClassLoader);
            }

            for (Map.Entry<String, ClassLoader> entry : extensionManager.getExtensionClassLoaders().entrySet()) {
                String extensionId = entry.getKey();
                ClassLoader extensionClassLoader = entry.getValue();
                if (seenExtensionClassLoaders.add(extensionClassLoader)) {
                    log.info("Scanning @MessageHandler in extension {} (classLoader={})",
                            extensionId, extensionClassLoader.getClass().getSimpleName());
                    registry.scanAndRegister(injector, EXTENSION_HANDLER_ROOT, extensionClassLoader);
                }
            }

            log.info("✅ Message handler initialization completed ({} protocols)",
                    registry.getProtocolCount());
            initialized = true;
        } catch (Exception e) {
            log.warn("⚠️  Failed to initialize message handlers: {}", e.getMessage());
            log.debug("Message handler initialization error details", e);
        }
    }

    @NotNull
    public MessageHandlerRegistry getRegistry() {
        return registry;
    }
}
