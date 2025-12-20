# 网络服务模板 - 开发者指南

## 📖 **项目概述**

这是一个基于Netty和Disruptor的高性能网络服务模板，支持多种协议（HTTP、WebSocket、MQTT、TCP、自定义协议）的统一处理。

### **核心特性**
- 🚀 **高性能架构**：基于Netty + Disruptor的异步消息处理
- 🔌 **多协议支持**：HTTP、WebSocket、MQTT、TCP、自定义协议
- 🏗️ **模块化设计**：可插拔的协议扩展系统
- 📊 **统一监控**：完整的统计和监控体系
- 🔧 **依赖注入**：基于Guice的IoC容器

## 🏗️ **架构设计**

### **整体架构**
```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   客户端连接     │    │   Netty I/O     │    │  Disruptor队列  │
│   (HTTP/WS/MQTT)│───▶│   事件循环      │───▶│   异步处理      │
└─────────────────┘    └─────────────────┘    └─────────────────┘
                                │                        │
                                ▼                        ▼
                       ┌─────────────────┐    ┌─────────────────┐
                       │   协议扩展       │    │  消息处理器     │
                       │  (HttpExtension)│    │ (MessageHandler)│
                       └─────────────────┘    └─────────────────┘
```

### **核心组件**

#### **1. 网络层 (Netty)**
- `NettyServer`：Netty服务器主类
- `NettyServerHandler`：连接和消息处理
- `PipelineConfigurer`：管道配置

#### **2. 消息队列层 (Disruptor)**
- `NetworkMessageQueue`：Disruptor消息队列
- `NetworkMessageEvent`：消息事件封装
- `NetworkMessageConsumer`：消息消费者

#### **3. 协议扩展层**
- `HttpExtension`：HTTP协议处理
- `WebSocketExtension`：WebSocket协议处理
- `MqttExtension`：MQTT协议处理
- `TcpExtension`：TCP协议处理
- `CustomProtocolExtension`：自定义协议处理

#### **4. 消息处理层**
- `HttpMessageHandler`：HTTP消息处理
- `WebSocketMessageHandler`：WebSocket消息处理
- `MqttMessageHandler`：MQTT消息处理
- `TcpMessageHandler`：TCP消息处理
- `CustomMessageHandler`：自定义消息处理

## 🚀 **快速开始**

### **环境要求**
- Java 11+
- Maven 3.6+
- 内存：建议4GB+

### **构建项目**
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

### **启动服务**
```bash
# 启动网络服务
java -jar distribution/target/distribution-1.0-SNAPSHOT.jar

# 或使用Maven启动
mvn exec:java -pl distribution
```

## 🔧 **开发指南**

### **添加新的协议扩展**

#### **1. 创建扩展类**
```java
@Singleton
public class MyProtocolExtension extends StatisticsAware 
    implements ExtensionMain, ProtocolExtension, NetworkExtension {
    
    private final NetworkMessageQueue messageQueue;
    
    @Inject
    public MyProtocolExtension(@NotNull NetworkMessageQueue messageQueue,
                              @NotNull StatisticsCollector statisticsCollector) {
        super(statisticsCollector);
        this.messageQueue = messageQueue;
    }
    
    @Override
    public void onMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        // 创建网络消息事件
        NetworkMessageEvent event = createNetworkMessageEvent(ctx, message);
        
        // 发布到Disruptor队列
        messageQueue.publish(event);
    }
}
```

#### **2. 创建消息处理器**
```java
@Singleton
public class MyMessageHandler {
    
    public void handleMessage(@NotNull NetworkMessageEvent event) {
        // 处理消息逻辑
    }
}
```

#### **3. 注册依赖**
在`ExtensionDependencyModule`中添加依赖绑定：
```java
bind(MyMessageHandler.class).asEagerSingleton();
```

### **配置服务**

#### **服务配置**
```java
ServerConfiguration config = ServerConfiguration.builder()
    .serverName("My Network Service")
    .serverVersion("1.0.0")
    .addListener("HTTP", 8080, "0.0.0.0", true, "HTTP API", "REST API服务")
    .addListener("WebSocket", 8081, "0.0.0.0", true, "WebSocket", "实时通信服务")
    .build();
```

#### **端口配置**
```java
// 在ServiceConfig枚举中定义
MY_PROTOCOL("MyProtocol", "myprotocol", 9997, 6, 50, "我的协议服务");
```

### **消息处理流程**

#### **1. 消息接收**
```java
// 在协议扩展中
@Override
public void onMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
    // 创建网络消息事件
    NetworkMessageEvent event = NetworkMessageEvent.builder()
        .protocolType("myprotocol")
        .message(message)
        .channelContext(ctx)
        .messageType("MY_MESSAGE")
        .build();
    
    // 发布到队列
    messageQueue.publish(event);
}
```

#### **2. 消息处理**
```java
// 在消息处理器中
public void handleMessage(@NotNull NetworkMessageEvent event) {
    Object message = event.getMessage();
    ChannelHandlerContext ctx = event.getChannelContext();
    
    // 处理消息
    processMessage(message, ctx);
}
```

## 📊 **监控和统计**

### **统计信息**
```java
// 获取统计信息
StatisticsCollector collector = injector.getInstance(StatisticsCollector.class);
StatisticsInfo info = collector.getStatisticsInfo();

// 查看统计信息
System.out.println("总请求数: " + info.getTotalRequests());
System.out.println("成功请求数: " + info.getSuccessfulRequests());
System.out.println("错误请求数: " + info.getErrorRequests());
```

### **性能监控**
```java
// 获取队列状态
NetworkMessageQueue.QueueStatus status = messageQueue.getStatus();
System.out.println("队列使用率: " + status.getUsagePercentage());
System.out.println("处理速度: " + status.getProcessingRate());
```

## 🧪 **测试指南**

### **单元测试**
```java
@Test
public void testMessageProcessing() {
    // 创建测试消息
    NetworkMessageEvent event = NetworkMessageEvent.builder()
        .protocolType("test")
        .message("test message")
        .build();
    
    // 测试消息处理
    messageHandler.handleMessage(event);
    
    // 验证结果
    assertTrue(processed);
}
```

### **集成测试**
```java
@Test
public void testFullIntegration() {
    // 启动服务
    NetworkService service = new NetworkService(config);
    service.start().get(5, TimeUnit.SECONDS);
    
    // 发送测试消息
    NetworkMessageHandler handler = service.getMessageHandler();
    handler.handleRawData("test data".getBytes());
    
    // 验证处理结果
    NetworkMessageHandler.HandlerStats stats = handler.getStats();
    assertEquals(1, stats.getReceivedCount());
}
```

## 🔍 **调试指南**

### **日志配置**
```xml
<!-- logback.xml -->
<configuration>
    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>
    
    <logger name="com.dtc.core" level="DEBUG"/>
    <logger name="com.dtc.http" level="DEBUG"/>
    
    <root level="INFO">
        <appender-ref ref="STDOUT"/>
    </root>
</configuration>
```

### **常见问题**

#### **1. ByteBuddy增强失败**
```
❌ ByteBuddy enhancement failed for: com.dtc.mqtt.MqttExtension
```
**解决方案**：检查依赖注入配置，确保所有必需的依赖都已注册。

#### **2. 端口冲突**
```
❌ Port 8080 is already in use
```
**解决方案**：修改配置文件中的端口号，或停止占用端口的进程。

#### **3. 消息处理失败**
```
❌ Failed to publish message to Disruptor queue
```
**解决方案**：检查队列状态，确保队列未满，检查消息格式。

## 📚 **API参考**

### **核心类**

#### **NetworkService**
```java
public class NetworkService {
    public CompletableFuture<Void> start();
    public CompletableFuture<Void> stop();
    public NetworkMessageHandler getMessageHandler();
    public NetworkMessageHandler.HandlerStats getMessageStats();
}
```

#### **NetworkMessageQueue**
```java
public class NetworkMessageQueue {
    public void start();
    public void stop();
    public boolean publish(NetworkMessageEvent event);
    public QueueStatus getStatus();
}
```

#### **NetworkMessageEvent**
```java
public class NetworkMessageEvent {
    public static Builder builder();
    public String getEventId();
    public String getProtocolType();
    public Object getMessage();
    public ChannelHandlerContext getChannelContext();
}
```

## 🎯 **最佳实践**

### **1. 性能优化**
- 使用对象池减少GC压力
- 合理设置Disruptor队列大小
- 避免在I/O线程中执行耗时操作

### **2. 错误处理**
- 实现优雅的错误处理机制
- 记录详细的错误日志
- 提供错误恢复机制

### **3. 监控和运维**
- 实现健康检查接口
- 提供性能指标监控
- 支持动态配置更新

### **4. 测试策略**
- 编写全面的单元测试
- 实现集成测试
- 进行性能测试

## 📞 **支持与贡献**

### **问题反馈**
- 提交Issue到项目仓库
- 提供详细的错误信息和复现步骤
- 包含系统环境信息

### **贡献代码**
- Fork项目仓库
- 创建功能分支
- 提交Pull Request
- 遵循代码规范

### **文档更新**
- 保持文档与代码同步
- 提供清晰的示例代码
- 定期更新API文档

---

**网络服务模板 - 让高性能网络服务开发变得简单！** 🚀