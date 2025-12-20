# 网络服务模板

一个基于 Java 的网络服务模板项目，支持多种网络协议（HTTP、MQTT、TCP、WebSocket、Custom），采用模块化架构设计，支持动态扩展和依赖注入。

## 特性

- 🚀 **多协议支持** - HTTP、MQTT、TCP、WebSocket、自定义协议
- 🔧 **模块化架构** - 基于 Maven 的多模块项目结构
- 💉 **依赖注入** - 使用 Guice 进行依赖管理
- 🎭 **动态代理** - 使用 ByteBuddy 生成动态代理
- 🔄 **优雅关闭** - 支持扩展的优雅启动和关闭
- 📊 **请求统计** - 内置请求统计和性能监控
- 🛡️ **安全机制** - 支持身份认证和访问控制
- 📝 **完整日志** - 基于 SLF4J + Logback 的日志系统

## 快速开始

### 环境要求

- JDK 11 或更高版本
- Maven 3.8.6 或更高版本
- 至少 4GB 可用内存

### 构建项目

```bash
# 克隆项目
git clone <repository-url>
cd network-service-template

# 编译项目
mvn clean compile

# 运行测试
mvn test

# 打包项目
mvn clean package
```

### 运行服务

```bash
# 运行主服务
java -jar distribution/target/distribution-1.0-SNAPSHOT.jar

# 或者使用 Maven 运行
mvn exec:java -pl distribution
```

## 项目结构

```
network-service-template/
├── api/                    # API 接口定义
├── core/                   # 核心模块
│   ├── bootstrap/         # 启动引导
│   ├── extensions/        # 扩展系统
│   ├── http/             # HTTP 协议支持
│   ├── mqtt/             # MQTT 协议支持
│   ├── tcp/              # TCP 协议支持
│   ├── websocket/        # WebSocket 协议支持
│   ├── custom/           # 自定义协议支持
│   └── netty/            # Netty 网络框架
├── extensions/            # 扩展实现
│   ├── http-extension/   # HTTP 扩展
│   ├── mqtt-extension/  # MQTT 扩展
│   ├── tcp-extension/   # TCP 扩展
│   ├── websocket-extension/ # WebSocket 扩展
│   └── custom-extension/ # 自定义扩展
├── distribution/          # 分发模块
├── docs/                  # 文档
└── scripts/              # 脚本文件
```

## 协议支持

### HTTP 协议

支持 RESTful API 和中间件系统。

```java
// 创建路由处理器
@Singleton
public class MyRouteHandler implements HttpRouteHandler {
    @Override
    public HttpResponseEx handle(@NotNull HttpRequestEx request) {
        return HttpResponseEx.builder()
                .status(200)
                .body("Hello World")
                .build();
    }
}
```

### MQTT 协议

支持消息发布/订阅模式。

```java
// 处理 MQTT 消息
@Override
public void onMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
    if (message instanceof MqttMessage) {
        MqttMessage mqttMsg = (MqttMessage) message;
        String topic = mqttMsg.topic();
        String payload = mqttMsg.payload().toString();
        processMqttMessage(topic, payload);
    }
}
```

### TCP 协议

支持 gRPC + Protobuf 协议。

```java
// 自定义协议处理器
@Singleton
public class MyTcpProtocolHandler extends TcpProtocolHandler {
    @Override
    public void handleMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        // 处理 TCP 消息
        processTcpMessage(ctx, message);
    }
}
```

### WebSocket 协议

支持实时双向通信。

```java
// 处理 WebSocket 消息
@Override
public void onMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
    if (message instanceof TextWebSocketFrame) {
        String text = ((TextWebSocketFrame) message).text();
        processWebSocketMessage(ctx, text);
    }
}
```

### 自定义协议

支持用户定义的协议和编解码器。

```java
// 自定义编解码器
@Singleton
public class MyCustomCodec extends CustomCodec {
    @Override
    public void decode(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf in, 
                      @NotNull java.util.List<Object> out) throws Exception {
        // 实现自定义解码逻辑
    }
    
    @Override
    public void encode(@NotNull ChannelHandlerContext ctx, @NotNull Object msg, 
                      @NotNull ByteBuf out) throws Exception {
        // 实现自定义编码逻辑
    }
}
```

## 扩展开发

### 创建新扩展

1. **创建扩展模块**
```bash
mkdir extensions/my-extension
cd extensions/my-extension
```

2. **实现扩展类**
```java
@Singleton
public class MyExtension implements ExtensionMain, ProtocolExtension, NetworkExtension,
        GracefulShutdownExtension {
    
    private final MyServer myServer;
    private final MyMessageHandler messageHandler;
    private final MyConnectionManager connectionManager;
    
    @Inject
    public MyExtension(@NotNull MyServer myServer,
                      @NotNull MyMessageHandler messageHandler,
                      @NotNull MyConnectionManager connectionManager) {
        this.myServer = myServer;
        this.messageHandler = messageHandler;
        this.connectionManager = connectionManager;
    }
    
    // 实现接口方法...
}
```

### 扩展接口

- **ExtensionMain** - 扩展生命周期管理
- **ProtocolExtension** - 协议处理逻辑
- **NetworkExtension** - 网络管理功能
- **GracefulShutdownExtension** - 优雅关闭功能
- **StatisticsAware** - 统一统计功能（基类）

## 配置管理

### 服务器配置

```java
@Singleton
public class ServerConfiguration {
    private int httpPort = 8080;
    private int mqttPort = 1883;
    private int tcpPort = 9999;
    private int websocketPort = 8081;
    private int customPort = 9999;
    
    // getters and setters...
}
```

### 扩展配置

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
</extension>
```

## 优雅关闭

### 实现优雅关闭

```java
@Override
public void prepareForShutdown() throws Exception {
    log.info("Preparing extension for shutdown...");
    
    // 停止接收新连接
    stopAcceptingNewConnections();
    
    // 等待现有请求完成
    waitForPendingRequests(30000); // 30秒超时
    
    // 关闭所有连接
    closeAllConnections();
}

@Override
public boolean canShutdownSafely() {
    return getActiveRequestCount() == 0 && getActiveConnectionCount() == 0;
}
```

### 请求统计

```java
// 记录请求开始
public void recordRequestStart() {
    activeRequestCount.incrementAndGet();
}

// 记录请求完成
public void recordRequestComplete(long processingTimeMs) {
    activeRequestCount.decrementAndGet();
    totalProcessedRequests.incrementAndGet();
    totalProcessingTime.addAndGet(processingTimeMs);
}

// 记录请求错误
public void recordRequestError() {
    activeRequestCount.decrementAndGet();
    errorRequestCount.incrementAndGet();
}
```

## 测试

### 单元测试

```java
@Test
public void testExtensionStart() {
    // 创建测试实例
    MyExtension extension = new MyExtension(mockServer, mockHandler, mockManager);
    
    // 测试启动
    ExtensionStartInput input = new ExtensionStartInput("1.0.0");
    ExtensionStartOutput output = new ExtensionStartOutput();
    
    extension.extensionStart(input, output);
    
    // 验证结果
    assertTrue(extension.isStarted());
    assertFalse(output.isStartupPrevented());
}
```

### 集成测试

```java
@Test
public void testExtensionLifecycle() {
    // 启动扩展
    extensionManager.startExtension("my-extension");
    
    // 验证扩展状态
    assertTrue(extensionManager.isExtensionStarted("my-extension"));
    
    // 停止扩展
    extensionManager.stopExtension("my-extension");
    
    // 验证扩展已停止
    assertFalse(extensionManager.isExtensionStarted("my-extension"));
}
```

## 性能优化

### 连接池管理

```java
// 使用连接池
private final ConcurrentHashMap<String, ChannelHandlerContext> connections = 
    new ConcurrentHashMap<>();

public void addConnection(String clientId, ChannelHandlerContext ctx) {
    connections.put(clientId, ctx);
}

public void removeConnection(String clientId) {
    connections.remove(clientId);
}
```

### 消息处理优化

```java
// 异步处理消息
@Override
public void onMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
    // 记录请求开始
    recordRequestStart();
    
    // 异步处理
    CompletableFuture.runAsync(() -> {
        try {
            processMessage(ctx, message);
            recordRequestComplete(System.currentTimeMillis() - startTime);
        } catch (Exception e) {
            recordRequestError();
            log.error("Error processing message", e);
        }
    });
}
```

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

## 最佳实践

### 1. 扩展设计
- 使用接口定义扩展功能
- 实现优雅关闭机制
- 添加请求统计功能
- 使用依赖注入管理依赖

### 2. 错误处理
- 捕获并记录所有异常
- 提供有意义的错误信息
- 实现重试机制
- 优雅处理连接断开

### 3. 性能考虑
- 使用连接池管理连接
- 异步处理耗时操作
- 实现请求限流
- 监控资源使用情况

### 4. 安全考虑
- 验证输入数据
- 实现身份认证
- 使用 HTTPS/WSS
- 防止注入攻击

## 文档

- [开发者指南](docs/DEVELOPER_GUIDE.md) - 详细的开发指南
- [API 参考](docs/API_REFERENCE.md) - 完整的 API 文档
- [扩展开发指南](docs/EXTENSION_DEVELOPMENT.md) - 扩展开发指南
- [自定义编解码器指南](docs/CUSTOM_CODEC_GUIDE.md) - 自定义编解码器使用指南

## 贡献

### 开发流程

1. Fork 项目
2. 创建功能分支
3. 实现功能并添加测试
4. 提交 Pull Request

### 代码规范

- 使用 Java 8+ 特性
- 遵循 Google Java Style
- 添加完整的 JavaDoc
- 编写单元测试

### 提交信息

```
feat: 添加新功能
fix: 修复问题
docs: 更新文档
style: 代码格式调整
refactor: 代码重构
test: 添加测试
chore: 构建配置更新
```

## 许可证

本项目采用 MIT 许可证。详情请查看 [LICENSE](LICENSE) 文件。

## 联系方式

- 项目主页: [GitHub Repository]
- 问题反馈: [GitHub Issues]
- 文档: [Documentation]

---

**注意**: 本文档会随着项目发展持续更新，请定期查看最新版本。
