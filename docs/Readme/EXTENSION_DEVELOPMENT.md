# 扩展开发指南

## 概述

本指南将帮助您开发自定义扩展，为网络服务模板添加新的协议支持或功能。

## 扩展架构

### 扩展类型

1. **协议扩展** - 实现特定网络协议（如 HTTP、MQTT、TCP、WebSocket）
2. **功能扩展** - 添加业务功能（如认证、日志、监控）
3. **中间件扩展** - 提供请求处理中间件

### 扩展接口层次

```
ExtensionMain (基础生命周期)
    ↓
ProtocolExtension (协议处理)
    ↓
NetworkExtension (网络管理)
    ↓
GracefulShutdownExtension (优雅关闭)
    ↓
StatisticsAware (统一统计基类)
```

## 创建新扩展

### 1. 项目结构

```
extensions/my-extension/
├── pom.xml                 # Maven 配置
├── src/main/java/
│   └── com/dtc/my/
│       └── MyExtension.java
├── src/main/resources/
│   └── extension.xml       # 扩展配置
└── README.md              # 扩展说明
```

### 2. Maven 配置

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>com.dtc</groupId>
        <artifactId>extensions</artifactId>
        <version>1.0-SNAPSHOT</version>
    </parent>
    
    <artifactId>my-extension</artifactId>
    <packaging>jar</packaging>
    
    <dependencies>
        <dependency>
            <groupId>com.dtc</groupId>
           <artifactId>net-api</artifactId>
            <version>1.0-SNAPSHOT</version>
        </dependency>
        <dependency>
            <groupId>com.dtc</groupId>
            <artifactId>core</artifactId>
            <version>1.0-SNAPSHOT</version>
        </dependency>
    </dependencies>
</project>
```

### 3. 扩展配置

```xml
<!-- extension.xml -->
<?xml version="1.0" encoding="UTF-8"?>
<extension>
    <id>my-extension</id>
    <name>My Custom Extension</name>
    <version>1.0.0</version>
    <author>Your Name</author>
    <description>Custom protocol extension</description>
    <main-class>com.dtc.my.MyExtension</main-class>
    <priority>100</priority>
    <start-priority>1000</start-priority>
    <dependencies>
        <dependency>com.dtc.core.MyServer</dependency>
        <dependency>com.dtc.core.MyMessageHandler</dependency>
        <dependency>com.dtc.core.MyConnectionManager</dependency>
    </dependencies>
</extension>
```

## 实现扩展类

### 基础扩展实现

```java
package com.dtc.my;

import com.dtc.api.ExtensionMain;
import com.dtc.api.MessageHandler;
import com.dtc.api.ProtocolExtension;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.api.parameter.ExtensionStartInput;
import com.dtc.api.parameter.ExtensionStartOutput;
import com.dtc.api.parameter.ExtensionStopInput;
import com.dtc.api.parameter.ExtensionStopOutput;
import com.dtc.core.extensions.NetworkExtension;
import com.dtc.core.extensions.GracefulShutdownExtension;
import com.dtc.core.statistics.StatisticsAware;
import com.dtc.core.my.MyServer;
import com.dtc.core.my.MyMessageHandler;
import com.dtc.core.my.MyConnectionManager;
import io.netty.channel.ChannelHandlerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 自定义扩展示例
 * 实现完整的扩展功能
 */
@Singleton
public class MyExtension implements ExtensionMain, ProtocolExtension, NetworkExtension,
        GracefulShutdownExtension {

    private static final Logger log = LoggerFactory.getLogger(MyExtension.class);

    // 依赖注入
    private final MyServer myServer;
    private final MyMessageHandler messageHandler;
    private final MyConnectionManager connectionManager;

    // 状态管理
    private volatile boolean started = false;
    private volatile boolean enabled = true;
    private volatile boolean shutdownPrepared = false;

    // 请求统计
    private final AtomicLong totalProcessedRequests = new AtomicLong(0);
    private final AtomicLong errorRequestCount = new AtomicLong(0);
    private final AtomicLong activeRequestCount = new AtomicLong(0);
    private final AtomicLong totalProcessingTime = new AtomicLong(0);

    // 连接管理
    private final ConcurrentHashMap<String, ChannelHandlerContext> activeConnections = new ConcurrentHashMap<>();

    @Inject
    public MyExtension(@NotNull MyServer myServer,
                      @NotNull MyMessageHandler messageHandler,
                      @NotNull MyConnectionManager connectionManager) {
        this.myServer = myServer;
        this.messageHandler = messageHandler;
        this.connectionManager = connectionManager;
    }

    // ========== ExtensionMain 实现 ==========

    @Override
    public void extensionStart(@NotNull ExtensionStartInput input, @NotNull ExtensionStartOutput output) {
        log.info("Starting My Extension v{}", input.getExtensionVersion());

        try {
            // 初始化扩展
            initializeExtension();

            started = true;
            log.info("My Extension started successfully");
        } catch (Exception e) {
            log.error("Failed to start My Extension", e);
            output.preventStartup("Failed to initialize: " + e.getMessage());
        }
    }

    @Override
    public void extensionStop(@NotNull ExtensionStopInput input, @NotNull ExtensionStopOutput output) {
        log.info("Stopping My Extension v{}", input.getExtensionVersion());

        try {
            // 清理扩展资源
            cleanupExtension();

            started = false;
            log.info("My Extension stopped successfully");
        } catch (Exception e) {
            log.error("Failed to stop My Extension", e);
            output.preventStop("Failed to cleanup: " + e.getMessage());
        }
    }

    // ========== ProtocolExtension 实现 ==========

    @Override
    @NotNull
    public String getProtocolName() {
        return "MyProtocol";
    }

    @Override
    @NotNull
    public String getProtocolVersion() {
        return "1.0.0";
    }

    @Override
    public int getDefaultPort() {
        return 9999;
    }

    @Override
    public void onConnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
        log.info("Client connected: {} from {}", clientId, ctx.channel().remoteAddress());

        // 添加连接到活跃连接管理
        activeConnections.put(clientId, ctx);
        connectionManager.addConnection(clientId, ctx);

        // 处理连接事件
        handleClientConnect(ctx, clientId);
    }

    @Override
    public void onDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
        log.info("Client disconnected: {}", clientId);

        // 从活跃连接中移除
        activeConnections.remove(clientId);
        connectionManager.removeConnection(clientId);

        // 处理断开连接事件
        handleClientDisconnect(ctx, clientId);
    }

    @Override
    public void onMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        log.debug("Message received from client: {}", ctx.channel().remoteAddress());

        // 记录请求开始处理
        recordRequestStart();
        long startTime = System.currentTimeMillis();

        try {
            // 处理消息
            processMessage(ctx, message);

            // 记录请求处理完成
            long processingTime = System.currentTimeMillis() - startTime;
            recordRequestComplete(processingTime);

        } catch (Exception e) {
            // 记录请求处理错误
            recordRequestError();
            log.error("Error processing message", e);
        }
    }

    @Override
    public void onException(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause) {
        log.error("Protocol error from client: {}", ctx.channel().remoteAddress(), cause);

        // 处理异常
        handleException(ctx, cause);
    }

    @Override
    @Nullable
    public MessageHandler getMessageHandler() {
        return new MyMessageHandler();
    }

    // ========== NetworkExtension 实现 ==========

    @Override
    @NotNull
    public String getId() {
        return "my-extension";
    }

    @Override
    @NotNull
    public String getName() {
        return "My Custom Extension";
    }

    @Override
    @NotNull
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    @NotNull
    public String getAuthor() {
        return "Your Name";
    }

    @Override
    public int getPriority() {
        return 100;
    }

    @Override
    public int getStartPriority() {
        return 1000;
    }

    @Override
    @NotNull
    public com.dtc.core.extensions.model.ExtensionMetadata getMetadata() {
        return com.dtc.core.extensions.model.ExtensionMetadata.builder()
                .id(getId())
                .name(getName())
                .version(getVersion())
                .author(getAuthor())
                .description("Custom protocol extension")
                .priority(getPriority())
                .startPriority(getStartPriority())
                .mainClass("com.dtc.my.MyExtension")
                .build();
    }

    @Override
    @NotNull
    public Path getExtensionFolderPath() {
        return Paths.get("extensions", getId());
    }

    @Override
    @Nullable
    public ClassLoader getExtensionClassloader() {
        return this.getClass().getClassLoader();
    }

    @Override
    public void start() {
        if (!started) {
            log.info("Starting My Extension...");
            started = true;
            log.info("My Extension started successfully");
        }
    }

    @Override
    public void stop() {
        if (started) {
            log.info("Stopping My Extension...");
            started = false;
            log.info("My Extension stopped successfully");
        }
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        log.info("My Extension {} {}", getId(), enabled ? "enabled" : "disabled");
    }

    @Override
    public boolean isStarted() {
        return started;
    }

    @Override
    public boolean isStopped() {
        return !started;
    }

    @Override
    public void cleanup(boolean disable) {
        log.info("Cleaning up My Extension: {} (disable: {})", getId(), disable);
        if (disable) {
            setEnabled(false);
        }
    }

    // ========== GracefulShutdownExtension 实现 ==========

    @Override
    public void prepareForShutdown() throws Exception {
        log.info("Preparing My Extension for shutdown...");
        shutdownPrepared = true;

        // 停止接收新连接
        stopAcceptingNewConnections();

        // 等待现有请求完成
        waitForPendingRequests(30000); // 30秒超时

        log.info("My Extension prepared for shutdown");
    }

    @Override
    public boolean canShutdownSafely() {
        return activeRequestCount.get() == 0 && activeConnections.isEmpty();
    }

    @Override
    public int getActiveRequestCount() {
        return (int) activeRequestCount.get();
    }

    @Override
    public boolean waitForRequestsToComplete(long timeoutMs) {
        long startTime = System.currentTimeMillis();

        while (activeRequestCount.get() > 0 && (System.currentTimeMillis() - startTime) < timeoutMs) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }

        return activeRequestCount.get() == 0;
    }

    // ========== 统计功能已移至StatisticsAware基类 ==========

    @Override
    public int getPendingRequestCount() {
        return getActiveRequestCount();
    }

    @Override
    public long getTotalProcessedRequests() {
        return totalProcessedRequests.get();
    }

    @Override
    public long getErrorRequestCount() {
        return errorRequestCount.get();
    }

    @Override
    public double getAverageProcessingTime() {
        long total = totalProcessedRequests.get();
        if (total == 0) {
            return 0.0;
        }
        return (double) totalProcessingTime.get() / total;
    }

    @Override
    public void resetStatistics() {
        totalProcessedRequests.set(0);
        errorRequestCount.set(0);
        activeRequestCount.set(0);
        totalProcessingTime.set(0);
        log.info("My Extension statistics reset");
    }

    // ========== 私有方法 ==========

    private void initializeExtension() {
        log.info("Initializing My Extension...");
        // 初始化逻辑
    }

    private void cleanupExtension() {
        log.info("Cleaning up My Extension...");
        // 清理逻辑
    }

    private void handleClientConnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
        // 处理客户端连接
        log.debug("Handling client connect: {}", clientId);
    }

    private void handleClientDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
        // 处理客户端断开连接
        log.debug("Handling client disconnect: {}", clientId);
    }

    private void processMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        // 处理消息
        log.debug("Processing message: {}", message);
    }

    private void handleException(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause) {
        // 处理异常
        log.error("Handling exception", cause);
    }

    private void stopAcceptingNewConnections() {
        // 停止接收新连接
        log.info("Stopping accepting new connections");
    }

    private void waitForPendingRequests(long timeoutMs) {
        // 等待待处理请求完成
        log.info("Waiting for pending requests to complete");
    }

    // ========== 统计方法 ==========

    public void recordRequestStart() {
        activeRequestCount.incrementAndGet();
    }

    public void recordRequestComplete(long processingTimeMs) {
        activeRequestCount.decrementAndGet();
        totalProcessedRequests.incrementAndGet();
        totalProcessingTime.addAndGet(processingTimeMs);
    }

    public void recordRequestError() {
        activeRequestCount.decrementAndGet();
        errorRequestCount.incrementAndGet();
    }

    // ========== 连接管理 ==========

    public int getActiveConnectionCount() {
        return activeConnections.size();
    }

    public void gracefulCloseAllConnections() {
        log.info("Gracefully closing {} active connections", activeConnections.size());

        for (String clientId : activeConnections.keySet()) {
            try {
                ChannelHandlerContext ctx = activeConnections.get(clientId);
                if (ctx != null && ctx.channel().isActive()) {
                    ctx.close();
                }
            } catch (Exception e) {
                log.warn("Failed to close connection for client: {}", clientId, e);
            }
        }

        activeConnections.clear();
        log.info("All connections closed gracefully");
    }

    // ========== 消息处理器 ==========

    private static class MyMessageHandler implements MessageHandler {

        @Override
        @Nullable
        public Object handleMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
            log.debug("Handling message: {}", message.getClass().getSimpleName());
            return null; // 继续处理链
        }

        @Override
        @Nullable
        public Object handleOutboundMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
            log.debug("Handling outbound message: {}", message.getClass().getSimpleName());
            return message; // 发送消息
        }

        @Override
        public int getPriority() {
            return 50; // 中等优先级
        }

        @Override
        public boolean supports(@NotNull Class<?> messageType) {
            return true; // 支持所有消息类型
        }
    }
}
```

## 依赖类实现

### 1. 服务器类

```java
package com.dtc.core.my;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Singleton;

@Singleton
public class MyServer {
    private static final Logger log = LoggerFactory.getLogger(MyServer.class);
    
    private volatile boolean started = false;
    private int port = 9999;
    private String host = "0.0.0.0";
    
    public MyServer() {
        log.info("Creating MyServer instance");
    }
    
    public void start() {
        if (!started) {
            log.info("Starting MyServer on {}:{}", host, port);
            started = true;
            log.info("MyServer started successfully");
        }
    }
    
    public void stop() {
        if (started) {
            log.info("Stopping MyServer...");
            started = false;
            log.info("MyServer stopped successfully");
        }
    }
    
    public boolean isStarted() {
        return started;
    }
    
    public int getPort() {
        return port;
    }
    
    public void setPort(int port) {
        this.port = port;
    }
    
    public String getHost() {
        return host;
    }
    
    public void setHost(String host) {
        this.host = host;
    }
}
```

### 2. 消息处理器类

```java
package com.dtc.core.my;

import com.dtc.api.annotations.NotNull;
import io.netty.channel.ChannelHandlerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Singleton;

@Singleton
public class MyMessageHandler {
    private static final Logger log = LoggerFactory.getLogger(MyMessageHandler.class);
    
    public MyMessageHandler() {
        log.info("Creating MyMessageHandler instance");
    }
    
    public void handleConnect(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        log.debug("Handling connect message");
        // 处理连接消息
    }
    
    public void handleMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        log.debug("Handling message");
        // 处理普通消息
    }
    
    public void handleDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        log.debug("Handling disconnect message");
        // 处理断开连接消息
    }
    
    public void sendMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        log.debug("Sending message");
        // 发送消息
    }
    
    public void broadcastMessage(@NotNull Object message) {
        log.debug("Broadcasting message");
        // 广播消息
    }
}
```

### 3. 连接管理器类

```java
package com.dtc.core.my;

import com.dtc.api.annotations.NotNull;
import io.netty.channel.ChannelHandlerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Singleton;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Singleton
public class MyConnectionManager {
    private static final Logger log = LoggerFactory.getLogger(MyConnectionManager.class);
    
    private final ConcurrentHashMap<String, ChannelHandlerContext> connections = new ConcurrentHashMap<>();
    
    public MyConnectionManager() {
        log.info("Creating MyConnectionManager instance");
    }
    
    public void addConnection(@NotNull String clientId, @NotNull ChannelHandlerContext ctx) {
        connections.put(clientId, ctx);
        log.debug("Added connection for client: {}", clientId);
    }
    
    public void removeConnection(@NotNull String clientId) {
        connections.remove(clientId);
        log.debug("Removed connection for client: {}", clientId);
    }
    
    public ChannelHandlerContext getConnection(@NotNull String clientId) {
        return connections.get(clientId);
    }
    
    public boolean isConnected(@NotNull String clientId) {
        return connections.containsKey(clientId);
    }
    
    public int getActiveConnectionCount() {
        return connections.size();
    }
    
    public Set<String> getActiveClientIds() {
        return connections.keySet();
    }
    
    public void closeAllConnections() {
        log.info("Closing all connections...");
        for (String clientId : connections.keySet()) {
            try {
                ChannelHandlerContext ctx = connections.get(clientId);
                if (ctx != null && ctx.channel().isActive()) {
                    ctx.close();
                }
            } catch (Exception e) {
                log.warn("Failed to close connection for client: {}", clientId, e);
            }
        }
        connections.clear();
        log.info("All connections closed");
    }
    
    public void gracefulCloseAllConnections() {
        log.info("Gracefully closing all connections...");
        // 实现优雅关闭逻辑
        closeAllConnections();
    }
}
```

## Guice 模块配置

### 1. 创建依赖模块

```java
package com.dtc.core.my;

import com.google.inject.AbstractModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MyExtensionDependencyModule extends AbstractModule {
    private static final Logger log = LoggerFactory.getLogger(MyExtensionDependencyModule.class);
    
    @Override
    protected void configure() {
        log.info("Configuring My Extension dependencies...");
        
        // 注册依赖
        bind(MyServer.class).asEagerSingleton();
        bind(MyMessageHandler.class).asEagerSingleton();
        bind(MyConnectionManager.class).asEagerSingleton();
        
        log.info("My Extension dependencies configured successfully");
    }
}
```

### 2. 注册到主模块

```java
// 在 GuiceContainerFactory 中添加
modules.add(new MyExtensionDependencyModule());
```

## 测试

### 1. 单元测试

```java
package com.dtc.my;

import com.dtc.api.parameter.ExtensionStartInput;
import com.dtc.api.parameter.ExtensionStartOutput;
import com.dtc.core.my.MyServer;
import com.dtc.core.my.MyMessageHandler;
import com.dtc.core.my.MyConnectionManager;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class MyExtensionTest {
    
    @Mock
    private MyServer myServer;
    
    @Mock
    private MyMessageHandler messageHandler;
    
    @Mock
    private MyConnectionManager connectionManager;
    
    private MyExtension extension;
    
    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        extension = new MyExtension(myServer, messageHandler, connectionManager);
    }
    
    @Test
    public void testExtensionStart() {
        // 准备测试数据
        ExtensionStartInput input = new ExtensionStartInput("1.0.0");
        ExtensionStartOutput output = new ExtensionStartOutput();
        
        // 执行测试
        extension.extensionStart(input, output);
        
        // 验证结果
        assertTrue(extension.isStarted());
        assertFalse(output.isStartupPrevented());
    }
    
    @Test
    public void testProtocolInfo() {
        assertEquals("MyProtocol", extension.getProtocolName());
        assertEquals("1.0.0", extension.getProtocolVersion());
        assertEquals(9999, extension.getDefaultPort());
    }
    
    @Test
    public void testExtensionMetadata() {
        var metadata = extension.getMetadata();
        assertEquals("my-extension", metadata.getId());
        assertEquals("My Custom Extension", metadata.getName());
        assertEquals("1.0.0", metadata.getVersion());
    }
}
```

### 2. 集成测试

```java
package com.dtc.my;

import com.dtc.core.extensions.ExtensionManager;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;

public class MyExtensionIntegrationTest {
    
    private ExtensionManager extensionManager;
    
    @Before
    public void setUp() {
        // 初始化扩展管理器
        extensionManager = new ExtensionManager();
    }
    
    @After
    public void tearDown() {
        // 清理资源
        if (extensionManager != null) {
            extensionManager.shutdown();
        }
    }
    
    @Test
    public void testExtensionLifecycle() throws Exception {
        // 启动扩展
        extensionManager.startExtension("my-extension").get();
        
        // 验证扩展状态
        assertTrue(extensionManager.isExtensionStarted("my-extension"));
        
        // 停止扩展
        extensionManager.stopExtension("my-extension").get();
        
        // 验证扩展已停止
        assertFalse(extensionManager.isExtensionStarted("my-extension"));
    }
}
```

## 部署

### 1. 构建扩展

```bash
# 编译扩展
mvn clean compile -pl extensions/my-extension

# 打包扩展
mvn clean package -pl extensions/my-extension
```

### 2. 安装扩展

```bash
# 将扩展 JAR 文件复制到扩展目录
cp extensions/my-extension/target/my-extension-1.0-SNAPSHOT.jar extensions/

# 启动服务
java -jar distribution/target/distribution-1.0-SNAPSHOT.jar
```

### 3. 验证扩展

```bash
# 检查扩展状态
curl http://localhost:8080/api/extensions

# 查看扩展日志
tail -f logs/application.log | grep "My Extension"
```

## 最佳实践

### 1. 扩展设计

- **单一职责** - 每个扩展只负责一个协议或功能
- **接口分离** - 实现必要的接口，避免不必要的依赖
- **依赖注入** - 使用构造函数注入，避免静态依赖
- **错误处理** - 实现完整的异常处理和恢复机制

### 2. 性能优化

- **连接池** - 使用连接池管理网络连接
- **异步处理** - 异步处理耗时操作
- **资源管理** - 及时释放资源，避免内存泄漏
- **统计监控** - 实现请求统计和性能监控

### 3. 安全考虑

- **输入验证** - 验证所有输入数据
- **身份认证** - 实现适当的身份认证机制
- **数据加密** - 使用加密传输敏感数据
- **访问控制** - 实现细粒度的访问控制

### 4. 测试策略

- **单元测试** - 为每个方法编写单元测试
- **集成测试** - 测试扩展与系统的集成
- **性能测试** - 测试扩展的性能表现
- **压力测试** - 测试扩展在高负载下的表现

## 故障排除

### 常见问题

1. **扩展启动失败**
   - 检查依赖注入配置
   - 验证构造函数参数
   - 查看日志错误信息

2. **ByteBuddy 增强失败**
   - 确保扩展类有无参构造函数
   - 检查依赖类是否正确注册
   - 验证 Guice 模块配置

3. **连接管理问题**
   - 检查连接生命周期管理
   - 验证连接清理逻辑
   - 查看内存泄漏

### 调试技巧

```java
// 启用调试日志
log.debug("Extension state: started={}, enabled={}", isStarted(), isEnabled());
log.debug("Active connections: {}", getActiveConnectionCount());
log.debug("Request statistics: total={}, active={}, errors={}", 
          getTotalProcessedRequests(), getActiveRequestCount(), getErrorRequestCount());
```

## 总结

本指南提供了完整的扩展开发流程，包括：

1. **项目结构** - 标准的 Maven 项目结构
2. **扩展实现** - 完整的扩展类实现
3. **依赖管理** - 依赖类的实现和注入
4. **测试策略** - 单元测试和集成测试
5. **部署流程** - 构建、安装和验证
6. **最佳实践** - 设计、性能、安全和测试建议

遵循这些指南，您可以开发出高质量、可维护的扩展，为网络服务模板添加新的功能。
