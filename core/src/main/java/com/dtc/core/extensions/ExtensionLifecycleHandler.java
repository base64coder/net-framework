package com.dtc.core.extensions;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.MessageHandler;
import com.dtc.api.ProtocolExtension;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.extensions.model.ExtensionEvent;
import com.dtc.core.extensions.model.ExtensionMetadata;
import com.dtc.core.network.custom.CustomCodecFactory;
import com.dtc.core.network.custom.CustomConnectionManager;
import com.dtc.core.network.custom.CustomServer;
import com.google.inject.Injector;

import io.netty.channel.ChannelHandlerContext;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.lang.reflect.Method;

/**
 * 扩展生命周期处理器
 * 处理扩展的生命周期事件
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class ExtensionLifecycleHandler {

    private static final Logger log = LoggerFactory.getLogger(ExtensionLifecycleHandler.class);

    private final ExtensionManager extensionManager;
    private final ExtensionShutdownManager shutdownManager;
    private final ExtensionCreationManager creationManager;
    private final Injector injector;

    @Inject
    public ExtensionLifecycleHandler(@NotNull ExtensionManager extensionManager,
            @NotNull ExtensionShutdownManager shutdownManager,
            @NotNull ExtensionCreationManager creationManager,
            @NotNull Injector injector) {
        this.extensionManager = extensionManager;
        this.shutdownManager = shutdownManager;
        this.creationManager = creationManager;
        this.injector = injector;
    }

    public CompletableFuture<Void> handleExtensionEvents(@NotNull Collection<ExtensionEvent> events) {
        validateInput(events, "Extension events collection cannot be null");
        log.info("Handling {} extension events", events.size());

        return CompletableFuture.runAsync(() -> {
            for (ExtensionEvent event : events) {
                try {
                    validateInput(event, "Extension event cannot be null");
                    handleSingleExtensionEvent(event);
                } catch (Exception e) {
                    log.error("Failed to handle extension event: {}", event, e);
                    // 继续处理其他事件，不中断整个流程
                }
            }
        }).exceptionally(throwable -> {
            log.error("Critical error in extension event handling", throwable);
            throw new CompletionException("Extension event handling failed", throwable);
        });
    }

    /**
     * 验证输入参数
     */
    private void validateInput(Object input, String message) {
        if (input == null) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 验证扩展事件
     */
    private void validateExtensionEvent(@NotNull ExtensionEvent event) {
        validateInput(event, "Extension event cannot be null");
        validateInput(event.getExtensionId(), "Extension ID cannot be null or empty");
        if (event.getExtensionId().trim().isEmpty()) {
            throw new IllegalArgumentException("Extension ID cannot be empty");
        }
    }

    private void handleSingleExtensionEvent(@NotNull ExtensionEvent event) {
        validateExtensionEvent(event);

        switch (event.getChange()) {
            case ENABLE:
                handleExtensionEnable(event);
                break;
            case DISABLE:
                handleExtensionDisable(event);
                break;
            case UPDATE:
                handleExtensionUpdate(event);
                break;
            case REMOVE:
                handleExtensionRemove(event);
                break;
            default:
                log.warn("Unknown extension event type: {}", event.getChange());
        }
    }

    /**
     * 处理扩展禁用事件
     */
    private void handleExtensionDisable(@NotNull ExtensionEvent event) {
        String extensionId = event.getExtensionId();
        try {
            log.info("Disabling extension: {}", extensionId);

            // 优雅停止扩展
            gracefulStopExtension(extensionId);

            log.info("Extension {} disabled successfully", extensionId);
        } catch (Exception e) {
            log.error("Failed to disable extension: {}", extensionId, e);
            throw new RuntimeException("Failed to disable extension", e);
        }
    }

    /**
     * 优雅停止扩展
     * 
     * @param extensionId 扩展ID
     */
    private void gracefulStopExtension(@NotNull String extensionId) throws Exception {
        NetworkExtension extension = extensionManager.getExtension(extensionId);
        if (extension == null) {
            log.warn("Extension {} not found for graceful stop", extensionId);
            return;
        }

        log.info("Starting graceful stop for extension: {}", extensionId);

        // 使用管理器提供的优雅停止方法
        shutdownManager.gracefulShutdownExtension(extension, 30000).join();

        log.info("Extension {} gracefully stopped", extensionId);
    }

    /**
     * 处理扩展更新事件
     */
    private void handleExtensionUpdate(@NotNull ExtensionEvent event) {
        String extensionId = event.getExtensionId();
        log.info("Updating extension: {}", extensionId);

        try {
            // 步骤1: 检查扩展是否存在
            NetworkExtension currentExtension = extensionManager.getExtension(extensionId);
            if (currentExtension == null) {
                log.warn("Extension {} not found for update, treating as new installation", extensionId);
                handleExtensionEnable(event);
                return;
            }

            // 步骤1.5: 准备更新前的检查
            if (!prepareForUpdate(extensionId)) {
                log.warn("Extension {} is not ready for update, skipping", extensionId);
                return;
            }

            // 步骤2: 优雅停止当前扩展
            log.info("Gracefully stopping current extension: {}", extensionId);
            shutdownManager.gracefulShutdownExtension(currentExtension, 30000).join();

            // 步骤3: 注销当前扩展
            log.info("Unregistering current extension: {}", extensionId);
            extensionManager.unregisterExtension(extensionId);

            // 步骤4: 等待资源释放，确保旧扩展完全停止
            Thread.sleep(100);

            // 步骤5: 加载新版本的扩展
            log.info("Loading new version of extension: {}", extensionId);
            ExtensionMetadata metadata = validateAndGetMetadata(event);
            String mainClass = metadata.getMainClass();

            if (mainClass == null || mainClass.trim().isEmpty()) {
                log.warn("Extension {} has no main class specified for update", extensionId);
                return;
            }

            ClassLoader extensionClassLoader = createExtensionClassLoader(extensionId);
            NetworkExtension newExtension = createCodeBuddyExtension(extensionClassLoader, mainClass, extensionId);

            // 验证新扩展实例是否创建成功
            if (newExtension == null) {
                String errorMsg = String.format("Failed to create new extension instance for update: %s (class: %s)",
                        extensionId, mainClass);
                log.error(errorMsg);
                throw new RuntimeException(errorMsg);
            }

            // 比较版本并验证
            String currentVersion = currentExtension.getVersion();
            String newVersion = newExtension.getVersion();
            log.info("Updating extension {} from version {} to version {}", extensionId, currentVersion, newVersion);

            // 检查新版本是否兼容
            if (!isVersionCompatible(currentVersion, newVersion)) {
                log.warn("Version compatibility check failed for extension {}: {} -> {}",
                        extensionId, currentVersion, newVersion);
                // 可以根据策略决定是否继续更新或回滚
            }

            // 步骤6: 注册新版本的扩展
            log.info("Registering new version of extension: {}", extensionId);
            extensionManager.registerExtension(newExtension, extensionId);

            // 步骤7: 启动新版本的扩展
            log.info("Starting new version of extension: {}", extensionId);
            extensionManager.startExtension(extensionId).join();

            log.info("Extension {} updated successfully from version {} to version {}",
                    extensionId, currentExtension.getVersion(), newExtension.getVersion());

            // 步骤8: 执行更新后的清理
            cleanupAfterUpdate(extensionId, true);

        } catch (Exception e) {
            log.error("Failed to update extension: {}", extensionId, e);

            // 执行失败后的清理
            cleanupAfterUpdate(extensionId, false);

            // 查找备份扩展，如果更新失败则恢复原扩展
            try {
                log.info("Attempting to restore original extension: {}", extensionId);
                handleExtensionEnable(event);
            } catch (Exception restoreException) {
                log.error("Failed to restore extension after update failure: {}", extensionId, restoreException);
            }

            throw new RuntimeException("Failed to update extension: " + extensionId, e);
        }
    }

    /**
     * 检查版本是否兼容
     * 
     * @param currentVersion 当前版本
     * @param newVersion     新版本
     * @return 是否兼容
     */
    private boolean isVersionCompatible(@NotNull String currentVersion, @NotNull String newVersion) {
        try {
            // 简单的版本比较逻辑
            // 可以通过路由管理器实现更复杂的版本比较
            if (currentVersion.equals(newVersion)) {
                log.debug("Versions are identical: {}", currentVersion);
                return true;
            }

            // 检查主版本号是否兼容，简单比较
            String[] currentParts = currentVersion.split("\\.");
            String[] newParts = newVersion.split("\\.");

            if (currentParts.length > 0 && newParts.length > 0) {
                int currentMajor = Integer.parseInt(currentParts[0]);
                int newMajor = Integer.parseInt(newParts[0]);

                // 主版本号相同或新版本主版本号大于等于当前版本
                return newMajor >= currentMajor;
            }

            return true; // 默认认为兼容
        } catch (Exception e) {
            log.warn("Failed to compare versions: {} vs {}, assuming compatible", currentVersion, newVersion, e);
            return true;
        }
    }

    /**
     * 准备扩展更新前的检查
     * 
     * @param extensionId 扩展ID
     * @return 是否准备就绪
     */
    private boolean prepareForUpdate(@NotNull String extensionId) {
        try {
            // 检查扩展是否存在且可以更新
            NetworkExtension extension = extensionManager.getExtension(extensionId);
            if (extension == null) {
                return false;
            }

            // 检查扩展状态
            if (!extension.isStarted()) {
                log.debug("Extension {} is not started, safe to update", extensionId);
                return true;
            }

            // 可以通过路由管理器进行其他检查，例如：
            // - 检查是否有未完成的请求
            // - 检查是否有未释放的资源
            // - 检查是否可以安全更新
            return true;
        } catch (Exception e) {
            log.warn("Failed to prepare extension {} for update: {}", extensionId, e.getMessage());
            return false;
        }
    }

    /**
     * 执行扩展更新后的清理工作
     * 
     * @param extensionId 扩展ID
     * @param success     更新是否成功
     */
    private void cleanupAfterUpdate(@NotNull String extensionId, boolean success) {
        try {
            if (success) {
                log.info("Extension {} update completed successfully", extensionId);
                // 可以通过路由管理器执行成功后的清理工作
            } else {
                log.warn("Extension {} update failed, performing cleanup", extensionId);
                // 可以通过路由管理器执行失败后的清理工作
            }
        } catch (Exception e) {
            log.error("Failed to cleanup after extension {} update: {}", extensionId, e.getMessage());
        }
    }

    /**
     * 执行扩展移除后的清理工作
     * 
     * @param extensionId 扩展ID
     */
    private void cleanupAfterRemoval(@NotNull String extensionId) {
        try {
            log.info("Performing cleanup after extension removal: {}", extensionId);

            // 清理扩展相关的资源
            // 1. 清理类加载器
            cleanupExtensionClassLoader(extensionId);

            // 2. 清理扩展文件夹
            cleanupExtensionFolder(extensionId);

            // 3. 清理扩展缓存
            cleanupExtensionCache(extensionId);

            // 4. 清理扩展指标数据
            cleanupExtensionMetrics(extensionId);

            log.info("Extension {} cleanup completed", extensionId);
        } catch (Exception e) {
            log.error("Failed to cleanup after extension {} removal: {}", extensionId, e.getMessage());
        }
    }

    /**
     * 清理扩展类加载器
     * 
     * @param extensionId 扩展ID
     */
    private void cleanupExtensionClassLoader(@NotNull String extensionId) {
        try {
            log.debug("Cleaning up class loader for extension: {}", extensionId);
            
            // 获取扩展的类加载器
            NetworkExtension extension = extensionManager.getExtension(extensionId);
            if (extension != null) {
                ClassLoader classLoader = extension.getExtensionClassloader();
                
                // 如果是 URLClassLoader，尝试关闭
                if (classLoader != null && classLoader instanceof java.net.URLClassLoader) {
                    try {
                        ((java.net.URLClassLoader) classLoader).close();
                        log.debug("Closed URLClassLoader for extension: {}", extensionId);
                    } catch (Exception e) {
                        log.warn("Failed to close URLClassLoader for extension: {}", extensionId, e);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to cleanup class loader for extension: {}", extensionId, e);
        }
    }

    /**
     * 清理扩展文件夹
     * 
     * @param extensionId 扩展ID
     */
    private void cleanupExtensionFolder(@NotNull String extensionId) {
        try {
            log.debug("Cleaning up folder for extension: {}", extensionId);
            
            NetworkExtension extension = extensionManager.getExtension(extensionId);
            if (extension != null) {
                java.nio.file.Path extensionPath = extension.getExtensionFolderPath();
                
                // 清理临时文件（如果有）
                if (extensionPath != null) {
                    java.nio.file.Path tempDir = extensionPath.resolve("temp");
                    if (java.nio.file.Files.exists(tempDir)) {
                        try {
                            java.nio.file.Files.walk(tempDir)
                                    .sorted(java.util.Comparator.reverseOrder())
                                    .forEach(path -> {
                                        try {
                                            java.nio.file.Files.delete(path);
                                        } catch (Exception e) {
                                            log.warn("Failed to delete file: {}", path, e);
                                        }
                                    });
                            log.debug("Cleaned up temp directory for extension: {}", extensionId);
                        } catch (Exception e) {
                            log.warn("Failed to cleanup temp directory for extension: {}", extensionId, e);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to cleanup folder for extension: {}", extensionId, e);
        }
    }

    /**
     * 清理扩展缓存
     * 
     * @param extensionId 扩展ID
     */
    private void cleanupExtensionCache(@NotNull String extensionId) {
        try {
            log.debug("Cleaning up cache for extension: {}", extensionId);
            
            // 清理序列化缓存（如果有）
            // TODO: 集成 SerializationCacheManager 清理扩展相关的缓存
            
            // 清理其他扩展相关的缓存
            NetworkExtension extension = extensionManager.getExtension(extensionId);
            if (extension != null) {
                // 扩展元数据缓存会在扩展注销时自动清理
                log.debug("Extension {} found, cache cleanup handled by extension manager", extensionId);
            }
            
            log.debug("Cleaned up cache for extension: {}", extensionId);
        } catch (Exception e) {
            log.warn("Failed to cleanup cache for extension: {}", extensionId, e);
        }
    }

    /**
     * 清理扩展指标数据
     * 
     * @param extensionId 扩展ID
     */
    private void cleanupExtensionMetrics(@NotNull String extensionId) {
        try {
            log.debug("Cleaning up metrics for extension: {}", extensionId);
            
            // 清理统计信息
            // TODO: 集成 StatisticsCollector 清理扩展相关的统计信息
            
            // 清理监控指标
            // TODO: 集成 MetricsCollector 清理扩展相关的指标
            
            log.debug("Cleaned up metrics for extension: {}", extensionId);
        } catch (Exception e) {
            log.warn("Failed to cleanup metrics for extension: {}", extensionId, e);
        }
    }

    /**
     * 处理扩展移除事件
     */
    private void handleExtensionRemove(@NotNull ExtensionEvent event) {
        String extensionId = event.getExtensionId();
        log.info("Removing extension: {}", extensionId);

        try {
            // 步骤1: 检查扩展是否存在
            NetworkExtension extension = extensionManager.getExtension(extensionId);
            if (extension == null) {
                log.warn("Extension {} not found for removal", extensionId);
                return;
            }

            // 步骤2: 优雅停止扩展
            log.info("Gracefully stopping extension before removal: {}", extensionId);
            shutdownManager.gracefulShutdownExtension(extension, 30000).join();

            // 步骤3: 注销扩展
            log.info("Unregistering extension: {}", extensionId);
            extensionManager.unregisterExtension(extensionId);

            // 步骤4: 执行移除后的清理
            cleanupAfterRemoval(extensionId);

            log.info("Extension {} removed successfully", extensionId);
        } catch (Exception e) {
            log.error("Failed to remove extension: {}", extensionId, e);

            // 尝试强制移除
            try {
                log.warn("Attempting to force remove extension: {}", extensionId);
                extensionManager.unregisterExtension(extensionId);
                log.info("Extension {} force removed", extensionId);
            } catch (Exception forceRemoveException) {
                log.error("Failed to force remove extension: {}", extensionId, forceRemoveException);
            }

            throw new RuntimeException("Failed to remove extension: " + extensionId, e);
        }
    }

    private void handleExtensionEnable(@NotNull ExtensionEvent event) {
        log.info("Enabling extension: {}", event.getExtensionId());
        try {
            ExtensionMetadata metadata = validateAndGetMetadata(event);
            String mainClass = metadata.getMainClass();

            if (mainClass == null || mainClass.trim().isEmpty()) {
                log.warn("Extension {} has no main class specified", event.getExtensionId());
                return;
            }

            ClassLoader extensionClassLoader = createExtensionClassLoader(event.getExtensionId());
            String extensionId = event.getExtensionId();
            NetworkExtension extension = createCodeBuddyExtension(extensionClassLoader, mainClass, extensionId);

            // 验证扩展实例是否创建成功
            if (extension == null) {
                String errorMsg = String.format("Failed to create extension instance for: %s (class: %s)",
                        extensionId, mainClass);
                log.error(errorMsg);
                throw new RuntimeException(errorMsg);
            }

            log.debug("Using extension ID: {} for extension: {}", extensionId, extension.getClass().getSimpleName());

            extensionManager.registerExtension(extension, extensionId);
            extensionManager.startExtension(extensionId).join();

            log.info("Extension {} enabled and started successfully", event.getExtensionId());

        } catch (Exception e) {
            log.error("Failed to enable extension: {}", event.getExtensionId(), e);
            throw new RuntimeException("Failed to enable extension: " + event.getExtensionId(), e);
        }
    }

    /**
     * 验证并获取扩展元数据
     */
    private ExtensionMetadata validateAndGetMetadata(@NotNull ExtensionEvent event) {
        ExtensionMetadata metadata = event.getMetadata();
        if (metadata == null) {
            throw new IllegalArgumentException(
                    "Extension metadata cannot be null for extension: " + event.getExtensionId());
        }
        return metadata;
    }

    @NotNull
    private ClassLoader createExtensionClassLoader(@NotNull String extensionId) {
        validateInput(extensionId, "Extension ID cannot be null");
        if (extensionId.trim().isEmpty()) {
            throw new IllegalArgumentException("Extension ID cannot be empty");
        }

        try {
            Path extensionDir = findExtensionDirectory(extensionId);
            Path jarFile = findExtensionJarFile(extensionDir, extensionId);

            log.info("Loading extension JAR: {} for extension: {}", jarFile, extensionId);
            List<URL> urls = buildClasspathUrls(jarFile, extensionDir);

            // 使用自定义类加载器，优先从父类加载器加载框架类
            ClassLoader parentClassLoader = Thread.currentThread().getContextClassLoader();
            if (parentClassLoader == null) {
                parentClassLoader = ClassLoader.getSystemClassLoader();
            }
            
            return new ExtensionClassLoader(
                    urls.toArray(new URL[0]),
                    parentClassLoader);
        } catch (Exception e) {
            log.error("Failed to create extension class loader for: {}", extensionId, e);
            throw new RuntimeException("Failed to create extension class loader for: " + extensionId, e);
        }
    }
    
    /**
     * 扩展类加载器
     * 优先从父类加载器加载框架类，避免类加载器隔离问题
     */
    private static class ExtensionClassLoader extends URLClassLoader {
        private static final Logger log = LoggerFactory.getLogger(ExtensionClassLoader.class);
        
        // 框架类的包前缀，这些类应该优先从父类加载器加载
        private static final String[] FRAMEWORK_PACKAGES = {
            "com.dtc.core.",
            "com.dtc.framework.",
            "com.dtc.api."
        };
        
        public ExtensionClassLoader(URL[] urls, ClassLoader parent) {
            super(urls, parent);
        }
        
        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            // 对于框架类，优先从父类加载器加载
            if (isFrameworkClass(name)) {
                try {
                    Class<?> clazz = getParent().loadClass(name);
                    if (resolve) {
                        resolveClass(clazz);
                    }
                    return clazz;
                } catch (ClassNotFoundException e) {
                    // 如果父类加载器找不到，继续使用当前类加载器
                    log.debug("Framework class {} not found in parent loader, trying extension JAR", name);
                }
            }
            
            // 对于其他类，使用标准的类加载顺序（先当前类加载器，再父类加载器）
            return super.loadClass(name, resolve);
        }
        
        /**
         * 检查是否为框架类
         */
        private boolean isFrameworkClass(String className) {
            for (String packagePrefix : FRAMEWORK_PACKAGES) {
                if (className.startsWith(packagePrefix)) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * 构建类路径URL列表
     */
    @NotNull
    private List<URL> buildClasspathUrls(@NotNull Path jarFile, @NotNull Path extensionDir) throws Exception {
        List<URL> urls = new ArrayList<>();
        urls.add(jarFile.toUri().toURL());
        addDependencyJars(extensionDir, urls);
        return urls;
    }

    @NotNull
    private Path findExtensionDirectory(@NotNull String extensionId) {
        String[] possiblePaths = {
                "extensions/" + extensionId,
                "target/extensions/" + extensionId,
                "lib/extensions/" + extensionId
        };

        for (String pathStr : possiblePaths) {
            Path path = Paths.get(pathStr);
            if (Files.exists(path) && Files.isDirectory(path)) {
                log.debug("Found extension directory: {} for extension: {}", path, extensionId);
                return path;
            }
        }

        String errorMsg = String.format("Extension directory not found for: %s. Searched paths: %s",
                extensionId, String.join(", ", possiblePaths));
        log.error(errorMsg);
        throw new RuntimeException(errorMsg);
    }

    @NotNull
    private Path findExtensionJarFile(@NotNull Path extensionDir, @NotNull String extensionId) {
        try (var stream = Files.walk(extensionDir, 3)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".jar"))
                    .filter(path -> path.getFileName().toString().contains(extensionId))
                    .findFirst()
                    .orElseThrow(() -> {
                        String errorMsg = String.format("Extension JAR not found for: %s in directory: %s",
                                extensionId, extensionDir);
                        log.error(errorMsg);
                        return new RuntimeException(errorMsg);
                    });
        } catch (Exception e) {
            String errorMsg = String.format("Failed to search for extension JAR in directory: %s for extension: %s",
                    extensionDir, extensionId);
            log.error(errorMsg, e);
            throw new RuntimeException(errorMsg, e);
        }
    }

    private void addDependencyJars(@NotNull Path extensionDir, @NotNull List<URL> urls) {
        try (var stream = Files.walk(extensionDir, 1)) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".jar"))
                    .forEach(p -> {
                        try {
                            URL url = p.toUri().toURL();
                            if (!urls.contains(url)) {
                                urls.add(url);
                                log.debug("Added dependency JAR: {}", p);
                            }
                        } catch (Exception e) {
                            log.warn("Failed to add dependency JAR: {}", p, e);
                        }
                    });
        } catch (Exception e) {
            log.warn("Failed to add dependency jars from {}", extensionDir, e);
        }
    }

    /**
     * 创建扩展实例
     * 
     * @param classLoader 类加载器
     * @param mainClass   主类
     * @param extensionId 扩展ID
     * @return 扩展实例
     */
    @NotNull
    private NetworkExtension createCodeBuddyExtension(@NotNull ClassLoader classLoader, @NotNull String mainClass,
            @NotNull String extensionId) {
        validateInput(classLoader, "ClassLoader cannot be null");
        validateInput(mainClass, "Main class cannot be null");
        validateInput(extensionId, "Extension ID cannot be null");

        try {
            log.info("🔍 Creating extension for class: {} with ID: {}", mainClass, extensionId);
            log.info("🔍 ClassLoader: {}", classLoader.getClass().getName());
            log.info("🔍 ClassLoader URLs: {}", java.util.Arrays.toString(((URLClassLoader) classLoader).getURLs()));

            // 加载扩展类
            Class<?> extensionClass = Class.forName(mainClass, true, classLoader);
            log.info("🔍 Loaded class: {} from classLoader: {}", extensionClass.getName(),
                    extensionClass.getClassLoader());

            // 使用管理器提供的创建方法创建扩展实例
            Object extensionInstance = creationManager.createEnhancedExtension(
                    extensionClass, classLoader, extensionId, getDependencyArgs(extensionId));

            // 记录创建信息
            log.info("🔍 Created extension instance: {} of type: {}",
                    extensionInstance.getClass().getName(), extensionInstance.getClass().getSimpleName());
            
            // 由于类加载器隔离，不能直接转换为 NetworkExtension
            // 使用反射检查接口，然后创建代理或直接使用反射调用
            NetworkExtension extension = createNetworkExtensionProxy(extensionInstance, extensionId, classLoader);
            
            log.info("🔍 Extension proxy created: {}", extension.getClass().getName());

            return extension;

        } catch (ClassNotFoundException e) {
            String errorMsg = String.format("Extension class not found: %s for extension: %s", mainClass, extensionId);
            log.error(errorMsg, e);
            throw new RuntimeException(errorMsg, e);
        } catch (Exception e) {
            String errorMsg = String.format("Failed to create extension for class: %s, extension: %s",
                    mainClass, extensionId);
            log.error(errorMsg, e);
            throw new RuntimeException(errorMsg, e);
        }
    }
    
    /**
     * 创建 NetworkExtension 代理，解决类加载器隔离问题
     * 由于扩展类是从独立的类加载器加载的，不能直接转换为 NetworkExtension
     * 使用反射来调用扩展实例的方法
     */
    @NotNull
    private NetworkExtension createNetworkExtensionProxy(@NotNull Object extensionInstance, 
                                                         @NotNull String extensionId,
                                                         @NotNull ClassLoader extensionClassLoader) {
        return new NetworkExtensionProxy(extensionInstance, extensionId, extensionClassLoader);
    }
    
    /**
     * NetworkExtension 代理实现
     * 使用反射调用扩展实例的方法，解决类加载器隔离问题
     */
    private static class NetworkExtensionProxy implements NetworkExtension, ProtocolExtension {
        private final Object extensionInstance;
        private final String extensionId;
        private final ClassLoader extensionClassLoader;
        /** 扩展主类是否实现 ProtocolExtension（跨 ClassLoader 时 instanceof 不可靠，故单独检测） */
        private final boolean protocolCapable;

        public NetworkExtensionProxy(@NotNull Object extensionInstance,
                @NotNull String extensionId,
                @NotNull ClassLoader extensionClassLoader) {
            this.extensionInstance = extensionInstance;
            this.extensionId = extensionId;
            this.extensionClassLoader = extensionClassLoader;
            this.protocolCapable = delegateImplementsProtocolExtension(extensionInstance, extensionClassLoader);
        }

        private static boolean delegateImplementsProtocolExtension(@NotNull Object delegate,
                @NotNull ClassLoader extensionClassLoader) {
            Class<?> delegateClass = delegate.getClass();
            if (ProtocolExtension.class.isAssignableFrom(delegateClass)) {
                return true;
            }
            try {
                Class<?> iface = Class.forName(ProtocolExtension.class.getName(), false, extensionClassLoader);
                if (iface.isAssignableFrom(delegateClass)) {
                    return true;
                }
            } catch (ClassNotFoundException | LinkageError ignored) {
                // 扩展 ClassLoader 未加载到接口类型，改用名称/方法探测
            }
            return implementsInterfaceNamed(delegateClass, ProtocolExtension.class.getName())
                    || declaresProtocolLifecycle(delegateClass);
        }

        /** 按接口全限定名遍历类型层次（跨 ClassLoader 时 instanceof / isAssignableFrom 不可靠）。 */
        private static boolean implementsInterfaceNamed(@Nullable Class<?> type, @NotNull String interfaceFqcn) {
            if (type == null || type == Object.class) {
                return false;
            }
            for (Class<?> iface : type.getInterfaces()) {
                if (interfaceFqcn.equals(iface.getName()) || implementsInterfaceNamed(iface, interfaceFqcn)) {
                    return true;
                }
            }
            return implementsInterfaceNamed(type.getSuperclass(), interfaceFqcn);
        }

        /** 扩展类是否声明 ProtocolExtension 生命周期方法（兜底探测）。 */
        private static boolean declaresProtocolLifecycle(@NotNull Class<?> type) {
            try {
                type.getMethod("onConnect", ChannelHandlerContext.class, String.class);
                type.getMethod("onDisconnect", ChannelHandlerContext.class, String.class);
                type.getMethod("onMessage", ChannelHandlerContext.class, Object.class);
                return true;
            } catch (NoSuchMethodException e) {
                return false;
            }
        }
        
        @Override
        public @NotNull String getId() {
            return invokeMethod("getId", String.class, extensionId);
        }
        
        @Override
        public @NotNull String getName() {
            return invokeMethod("getName", String.class, extensionId);
        }
        
        @Override
        public @NotNull String getVersion() {
            return invokeMethod("getVersion", String.class, "1.0.0");
        }
        
        @Override
        public @NotNull String getAuthor() {
            return invokeMethod("getAuthor", String.class, "Unknown");
        }
        
        @Override
        public int getPriority() {
            return invokeMethod("getPriority", Integer.class, 100);
        }
        
        @Override
        public int getStartPriority() {
            return invokeMethod("getStartPriority", Integer.class, 1000);
        }
        
        @Override
        public @NotNull ExtensionMetadata getMetadata() {
            ExtensionMetadata metadata = invokeMethod("getMetadata", ExtensionMetadata.class, null);
            if (metadata != null) {
                return metadata;
            }
            return buildFallbackMetadata();
        }

        /**
         * 扩展未实现 {@code getMetadata()} 时的默认元数据（保证非 null）。
         */
        @NotNull
        private ExtensionMetadata buildFallbackMetadata() {
            String id = nonNullString(invokeMethod("getId", String.class, extensionId), extensionId);
            String name = nonNullString(invokeMethod("getName", String.class, extensionId), extensionId);
            String version = nonNullString(invokeMethod("getVersion", String.class, "1.0.0"), "1.0.0");
            return ExtensionMetadata.builder()
                    .id(id)
                    .name(name)
                    .version(version)
                    .author(getAuthor())
                    .priority(getPriority())
                    .startPriority(getStartPriority())
                    .build();
        }

        @NotNull
        private static String nonNullString(@Nullable String value, @NotNull String fallback) {
            return value != null ? value : fallback;
        }
        
        @Override
        public @NotNull Path getExtensionFolderPath() {
            Path path = invokeMethod("getExtensionFolderPath", Path.class, null);
            if (path != null) {
                return path;
            }
            return Paths.get("extensions", extensionId);
        }
        
        @Override
        public @NotNull ClassLoader getExtensionClassloader() {
            return extensionClassLoader;
        }
        
        @Override
        public void start() throws Exception {
            invokeVoidMethod("start");
        }
        
        @Override
        public void stop() throws Exception {
            invokeVoidMethod("stop");
        }
        
        /**
         * 调用 void 方法，正确处理异常
         */
        private void invokeVoidMethod(@NotNull String methodName) throws Exception {
            try {
                java.lang.reflect.Method method = extensionInstance.getClass().getMethod(methodName);
                method.setAccessible(true);
                method.invoke(extensionInstance);
            } catch (NoSuchMethodException e) {
                log.debug("Method {} not found in extension {}", methodName, extensionInstance.getClass().getName());
                // void 方法找不到时，不抛出异常，只是记录日志
            } catch (java.lang.reflect.InvocationTargetException e) {
                // 如果方法调用抛出异常，需要重新抛出原始异常
                Throwable cause = e.getCause();
                if (cause instanceof Exception) {
                    throw (Exception) cause;
                }
                throw new Exception("Failed to invoke method: " + methodName, cause != null ? cause : e);
            } catch (Exception e) {
                throw new Exception("Failed to invoke method: " + methodName, e);
            }
        }
        
        @Override
        public boolean isEnabled() {
            return invokeMethod("isEnabled", Boolean.class, true);
        }
        
        @Override
        public void setEnabled(boolean enabled) {
            invokeMethod("setEnabled", void.class, null, enabled);
        }
        
        @Override
        public boolean isStarted() {
            return invokeMethod("isStarted", Boolean.class, false);
        }
        
        @Override
        public boolean isStopped() {
            return invokeMethod("isStopped", Boolean.class, false);
        }
        
        @Override
        public void cleanup(boolean disable) {
            invokeMethod("cleanup", void.class, null, disable);
        }

        // ========== ProtocolExtension（委托扩展类加载器中的真实实例）==========

        @Override
        public @NotNull String getProtocolName() {
            if (!protocolCapable) {
                return "";
            }
            String v = invokeProtocolString("getProtocolName");
            return v != null ? v : "";
        }

        @Override
        public @NotNull String getProtocolVersion() {
            if (!protocolCapable) {
                return "";
            }
            String v = invokeProtocolString("getProtocolVersion");
            return v != null ? v : "";
        }

        @Override
        public int getDefaultPort() {
            if (!protocolCapable) {
                return 0;
            }
            Integer v = invokeProtocolNumber("getDefaultPort");
            return v != null ? v : 0;
        }

        @Override
        public void onConnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
            if (!protocolCapable) {
                return;
            }
            invokeProtocolVoid("onConnect", ChannelHandlerContext.class, String.class, ctx, clientId);
        }

        @Override
        public void onDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
            if (!protocolCapable) {
                return;
            }
            invokeProtocolVoid("onDisconnect", ChannelHandlerContext.class, String.class, ctx, clientId);
        }

        @Override
        public void onMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
            if (!protocolCapable) {
                return;
            }
            invokeProtocolVoid("onMessage", ChannelHandlerContext.class, Object.class, ctx, message);
        }

        @Override
        public void onException(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause) {
            if (!protocolCapable) {
                return;
            }
            invokeProtocolVoid("onException", ChannelHandlerContext.class, Throwable.class, ctx, cause);
        }

        @Override
        public MessageHandler getMessageHandler() {
            if (!protocolCapable) {
                return null;
            }
            try {
                Method m = extensionInstance.getClass().getMethod("getMessageHandler");
                m.setAccessible(true);
                Object r = m.invoke(extensionInstance);
                if (r == null) {
                    return null;
                }
                if (r instanceof MessageHandler mh) {
                    return mh;
                }
            } catch (ReflectiveOperationException e) {
                LoggerFactory.getLogger(NetworkExtensionProxy.class).debug("getMessageHandler: {}", e.toString());
            }
            return null;
        }

        private @Nullable String invokeProtocolString(@NotNull String methodName) {
            try {
                Method m = extensionInstance.getClass().getMethod(methodName);
                m.setAccessible(true);
                Object r = m.invoke(extensionInstance);
                return r != null ? String.valueOf(r) : null;
            } catch (ReflectiveOperationException e) {
                return null;
            }
        }

        private @Nullable Integer invokeProtocolNumber(@NotNull String methodName) {
            try {
                Method m = extensionInstance.getClass().getMethod(methodName);
                m.setAccessible(true);
                Object r = m.invoke(extensionInstance);
                if (r instanceof Integer i) {
                    return i;
                }
                if (r instanceof Number n) {
                    return n.intValue();
                }
            } catch (ReflectiveOperationException e) {
                return null;
            }
            return null;
        }

        private void invokeProtocolVoid(@NotNull String methodName, @NotNull Class<?> p1, @NotNull Class<?> p2,
                @Nullable Object a1, @Nullable Object a2) {
            try {
                Method m = extensionInstance.getClass().getMethod(methodName, p1, p2);
                m.setAccessible(true);
                m.invoke(extensionInstance, a1, a2);
            } catch (ReflectiveOperationException e) {
                LoggerFactory.getLogger(NetworkExtensionProxy.class).warn("Protocol delegate {} failed: {}",
                        methodName, e.toString());
            }
        }

        /**
         * 使用反射调用扩展实例的方法
         */
        @SuppressWarnings("unchecked")
        private <T> T invokeMethod(@NotNull String methodName, @NotNull Class<T> returnType, T defaultValue, Object... args) {
            try {
                Class<?>[] paramTypes = new Class[args.length];
                for (int i = 0; i < args.length; i++) {
                    if (args[i] == null) {
                        paramTypes[i] = Object.class;
                    } else if (args[i] instanceof Boolean) {
                        paramTypes[i] = boolean.class;
                    } else if (args[i] instanceof Integer) {
                        paramTypes[i] = int.class;
                    } else {
                        paramTypes[i] = args[i].getClass();
                    }
                }
                
                java.lang.reflect.Method method = extensionInstance.getClass().getMethod(methodName, paramTypes);
                method.setAccessible(true);
                Object result = method.invoke(extensionInstance, args);
                
                if (returnType == void.class) {
                    return null;
                }
                
                if (result == null) {
                    return defaultValue;
                }
                
                return (T) result;
            } catch (NoSuchMethodException e) {
                log.debug("Method {} not found in extension {}, using default value", methodName, extensionInstance.getClass().getName());
                if (returnType == void.class) {
                    return null; // void 方法找不到时返回 null
                }
                return defaultValue;
            } catch (java.lang.reflect.InvocationTargetException e) {
                // 如果方法调用抛出异常，需要重新抛出原始异常
                Throwable cause = e.getCause();
                log.warn("Failed to invoke method {} on extension {}: {}", methodName, extensionInstance.getClass().getName(), cause != null ? cause.getMessage() : e.getMessage());
                if (returnType == void.class) {
                    // void 方法调用失败时，包装为 RuntimeException
                    throw new RuntimeException("Failed to invoke method: " + methodName, cause != null ? cause : e);
                }
                return defaultValue;
            } catch (Exception e) {
                log.warn("Failed to invoke method {} on extension {}: {}", methodName, extensionInstance.getClass().getName(), e.getMessage());
                if (returnType == void.class) {
                    // void 方法调用失败时，包装为 RuntimeException
                    throw new RuntimeException("Failed to invoke method: " + methodName, e);
                }
                return defaultValue;
            }
        }
    }

    /**
     * 获取扩展的依赖参数
     */
    @NotNull
    private Object[] getDependencyArgs(@NotNull String extensionId) {
        try {
            // 根据扩展ID获取对应的依赖参数
            if ("http-extension".equals(extensionId)) {
                return getHttpExtensionDependencies();
            } else if ("mqtt-extension".equals(extensionId)) {
                return getMqttExtensionDependencies();
            } else if ("tcp-extension".equals(extensionId)) {
                return getTcpExtensionDependencies();
            } else if ("websocket-extension".equals(extensionId)) {
                return getWebSocketExtensionDependencies();
            } else if ("udp-extension".equals(extensionId)) {
                return getUdpExtensionDependencies();
            } else if ("custom-extension".equals(extensionId)) {
                return getCustomExtensionDependencies();
            }
            // 默认返回空参数
            return new Object[0];
        } catch (Exception e) {
            log.warn("Failed to get dependencies for extension: {}, using empty args", extensionId, e);
            return new Object[0];
        }
    }

    /**
     * 获取 HTTP 扩展的依赖参数
     */
    @NotNull
    private Object[] getHttpExtensionDependencies() {
        try {
            log.info("🔍 Attempting to get HTTP extension dependencies from IoC container...");

            // 从 Guice Injector 获取依赖
            Object[] dependencies = new Object[8];

            try {
                dependencies[0] = injector.getInstance(com.dtc.core.network.http.HttpServer.class);
                dependencies[1] = injector.getInstance(com.dtc.core.network.http.HttpRequestHandler.class);
                dependencies[2] = injector.getInstance(com.dtc.core.network.http.HttpResponseHandler.class);
                dependencies[3] = injector.getInstance(com.dtc.core.network.http.HttpRouteManager.class);
                dependencies[4] = injector.getInstance(com.dtc.core.network.http.HttpMiddlewareManager.class);
                dependencies[5] = injector.getInstance(com.dtc.core.messaging.NetworkMessageQueue.class);
                dependencies[6] = injector.getInstance(com.dtc.core.statistics.StatisticsCollector.class);
                dependencies[7] = injector; // 传递 Injector 给扩展以便获取其他依赖

                log.info("✅ Successfully obtained {} HTTP extension dependencies from IoC container",
                        dependencies.length);
                return dependencies;

            } catch (Exception e) {
                log.warn("⚠️  Failed to get HTTP dependencies from IoC container: {}", e.getMessage());
                log.warn("⚠️  This will cause ByteBuddy enhancement to fail and fall back to simple wrapper");
                return new Object[0];
            }

        } catch (Exception e) {
            log.error("Failed to get HTTP extension dependencies", e);
            return new Object[0];
        }
    }

    /**
     * 获取 MQTT 扩展的依赖参数
     */
    @NotNull
    private Object[] getMqttExtensionDependencies() {
        try {
            log.info("🔍 Attempting to get MQTT extension dependencies from IoC container...");

            // 从 IoC 容器中获取 MQTT 扩展的依赖
            Object[] dependencies = new Object[5];

            try {
                dependencies[0] = injector.getInstance(com.dtc.core.network.mqtt.MqttServer.class);
                dependencies[1] = injector.getInstance(com.dtc.core.network.mqtt.MqttMessageHelper.class);
                dependencies[2] = injector.getInstance(com.dtc.core.network.mqtt.MqttConnectionManager.class);
                dependencies[3] = injector.getInstance(com.dtc.core.messaging.NetworkMessageQueue.class);
                dependencies[4] = injector.getInstance(com.dtc.core.statistics.StatisticsCollector.class);

                log.info("✅ Successfully obtained {} MQTT extension dependencies from IoC container",
                        dependencies.length);
                return dependencies;

            } catch (Exception e) {
                log.warn("⚠️  Failed to get MQTT dependencies from IoC container: {}", e.getMessage());
                log.warn("⚠️  This will cause ByteBuddy enhancement to fail and fall back to simple wrapper");
                return new Object[0];
            }

        } catch (Exception e) {
            log.error("Failed to get MQTT extension dependencies", e);
            return new Object[0];
        }
    }

    /**
     * 获取 TCP 扩展的依赖参数
     */
    @NotNull
    private Object[] getTcpExtensionDependencies() {
        try {
            log.info("🔍 Attempting to get TCP extension dependencies from IoC container...");

            // 从 IoC 容器中获取 TCP 扩展的依赖
            Object[] dependencies = new Object[6];

            try {
                dependencies[0] = injector.getInstance(com.dtc.core.network.tcp.TcpServer.class);
                dependencies[1] = injector.getInstance(com.dtc.core.network.tcp.TcpMessageHelper.class);
                dependencies[2] = injector.getInstance(com.dtc.core.network.tcp.TcpConnectionManager.class);
                dependencies[3] = injector.getInstance(com.dtc.core.network.tcp.TcpProtocolHandler.class);
                dependencies[4] = injector.getInstance(com.dtc.core.messaging.NetworkMessageQueue.class);
                dependencies[5] = injector.getInstance(com.dtc.core.statistics.StatisticsCollector.class);

                log.info("✅ Successfully obtained {} TCP extension dependencies from IoC container",
                        dependencies.length);
                return dependencies;

            } catch (Exception e) {
                log.warn("⚠️  Failed to get TCP dependencies from IoC container: {}", e.getMessage());
                log.warn("⚠️  This will cause ByteBuddy enhancement to fail and fall back to simple wrapper");
                return new Object[0];
            }

        } catch (Exception e) {
            log.error("Failed to get TCP extension dependencies", e);
            return new Object[0];
        }
    }

    /**
     * 获取 WebSocket 扩展的依赖参数
     */
    @NotNull
    private Object[] getWebSocketExtensionDependencies() {
        try {
            log.info("🔍 Attempting to get WebSocket extension dependencies from IoC container...");

            // 从 IoC 容器中获取 WebSocket 扩展的依赖
            Object[] dependencies = new Object[5];

            try {
                dependencies[0] = injector.getInstance(com.dtc.core.network.websocket.WebSocketServer.class);
                dependencies[1] = injector.getInstance(com.dtc.core.network.websocket.WebSocketMessageHelper.class);
                dependencies[2] = injector.getInstance(com.dtc.core.network.websocket.WebSocketConnectionManager.class);
                dependencies[3] = injector.getInstance(com.dtc.core.messaging.NetworkMessageQueue.class);
                dependencies[4] = injector.getInstance(com.dtc.core.statistics.StatisticsCollector.class);

                log.info("✅ Successfully obtained {} WebSocket extension dependencies from IoC container",
                        dependencies.length);
                return dependencies;

            } catch (Exception e) {
                log.warn("⚠️  Failed to get WebSocket dependencies from IoC container: {}", e.getMessage());
                log.warn("⚠️  This will cause ByteBuddy enhancement to fail and fall back to simple wrapper");
                return new Object[0];
            }

        } catch (Exception e) {
            log.error("Failed to get WebSocket extension dependencies", e);
            return new Object[0];
        }
    }

    /**
     * 获取 UDP 扩展的依赖参数
     */
    @NotNull
    private Object[] getUdpExtensionDependencies() {
        try {
            log.info("🔍 Attempting to get UDP extension dependencies from IoC container...");

            // 从 IoC 容器中获取 UDP 扩展的依赖
            Object[] dependencies = new Object[5];

            try {
                dependencies[0] = injector.getInstance(com.dtc.core.messaging.handler.UdpMessageHandler.class);
                dependencies[1] = injector.getInstance(com.dtc.core.network.udp.UdpMessageHelper.class);
                dependencies[2] = injector.getInstance(com.dtc.core.network.udp.UdpProtocolHandler.class);
                dependencies[3] = injector.getInstance(com.dtc.core.messaging.NetworkMessageQueue.class);
                dependencies[4] = injector.getInstance(com.dtc.core.statistics.StatisticsCollector.class);

                log.info("✅ Successfully obtained {} UDP extension dependencies from IoC container",
                        dependencies.length);
                return dependencies;

            } catch (Exception e) {
                log.warn("⚠️  Failed to get UDP dependencies from IoC container: {}", e.getMessage());
                log.warn("⚠️  This will cause ByteBuddy enhancement to fail and fall back to simple wrapper");
                return new Object[0];
            }

        } catch (Exception e) {
            log.error("Failed to get UDP extension dependencies", e);
            return new Object[0];
        }
    }

    /**
     * 获取 Custom 扩展的依赖参数
     */
    @NotNull
    private Object[] getCustomExtensionDependencies() {
        try {
            log.info("🔍 Attempting to get Custom extension dependencies from IoC container...");

            // 从 IoC 容器中获取 Custom 扩展的依赖
            Object[] dependencies = new Object[6];

            try {
                dependencies[0] = injector.getInstance(CustomServer.class);
                dependencies[1] = injector.getInstance(com.dtc.core.network.custom.CustomMessageHelper.class);
                dependencies[2] = injector.getInstance(CustomConnectionManager.class);
                dependencies[3] = injector.getInstance(CustomCodecFactory.class);
                dependencies[4] = injector.getInstance(com.dtc.core.messaging.NetworkMessageQueue.class);
                dependencies[5] = injector.getInstance(com.dtc.core.statistics.StatisticsCollector.class);

                log.info("✅ Successfully obtained {} Custom extension dependencies from IoC container",
                        dependencies.length);
                return dependencies;

            } catch (Exception e) {
                log.warn("⚠️  Failed to get Custom dependencies from IoC container: {}", e.getMessage());
                log.warn("⚠️  This will cause ByteBuddy enhancement to fail and fall back to simple wrapper");
                return new Object[0];
            }

        } catch (Exception e) {
            log.error("Failed to get Custom extension dependencies", e);
            return new Object[0];
        }
    }
}
