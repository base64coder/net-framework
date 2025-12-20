# 网络服务模板启动过程详解

## 启动流程概览

网络服务模板采用分层启动架构，确保各个组件按正确顺序启动和初始化。

## 详细启动步骤

### 1. 程序入口 (main 方法)

```java
// NetworkService.main()
public static void main(String[] args) {
    // 1. 创建服务器配置
    ServerConfiguration.Builder configBuilder = ServerConfiguration.builder()
            .serverName("Network Service")
            .serverVersion("1.0.0")
            .dataFolder("data")
            .configFolder("conf")
            .extensionsFolder("extensions");

    // 2. 根据 ServiceConfig 枚举动态添加监听器
    for (ServiceConfig serviceConfig : ServiceConfig.values()) {
        configBuilder.addListener(
                serviceConfig.getServiceId(),
                serviceConfig.getDefaultPort(),
                "0.0.0.0",
                true,
                serviceConfig.getServiceName(),
                serviceConfig.getDescription());
    }

    // 3. 创建并启动服务
    NetworkService service = new NetworkService(config);

    // 4. 添加关闭钩子
    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
        service.stop().get(30, TimeUnit.SECONDS);
    }));

    // 5. 启动服务
    service.start().get();
}
```

### 2. NetworkService 启动

```java
public CompletableFuture<Void> start() {
    return extensionBootstrap.startExtensionSystem()
        .thenCompose(v -> networkLauncher.startServer())
        .thenRun(() -> {
            // 启动消息队列
            messageQueue.start();
            
            // 启动状态显示器
            statusDisplay.startStatusDisplay();
        });
}
```

### 3. 扩展系统启动 (ExtensionBootstrap)

```java
public CompletableFuture<Void> startExtensionSystem() {
    return CompletableFuture.runAsync(() -> {
        // 1. 扫描扩展目录
        List<ExtensionEvent> events = extensionScanner.scanExtensions();
        
        // 2. 处理扩展事件
        extensionLifecycleHandler.handleExtensionEvents(events);
        
        // 3. 启动所有扩展
        extensionManager.startAllExtensions();
    });
}
```

### 4. 网络服务启动 (NetworkServiceLauncher)

```java
public CompletableFuture<Void> startServer() {
    return CompletableFuture.runAsync(() -> {
        // 1. 显示启动横幅
        startupBanner.displayBanner();
        startupBanner.displayServerInfo();
        startupBanner.displaySystemInfo();
        startupBanner.displayEnvironmentInfo();

        // 2. 启动 Netty 服务器
        nettyBootstrap.startServer().join();

        // 3. 启动扩展系统
        extensionBootstrap.startExtensionSystem().join();

        // 4. 显示启动完成信息
        startupBanner.displayStartupComplete();
    });
}
```

### 5. Netty 服务器启动 (NettyBootstrap)

```java
public CompletableFuture<Void> startServer() {
    return CompletableFuture.runAsync(() -> {
        // 1. 创建 Netty 服务器
        NettyServer server = new NettyServer(configuration);
        
        // 2. 配置服务器参数
        server.configure();
        
        // 3. 启动服务器监听
        server.start();
    });
}
```

## 启动时序图

```
时间轴: 0ms → 100ms → 200ms → 300ms → 400ms → 500ms → 600ms → 700ms → 800ms → 900ms → 1000ms

main() 方法
├─ 创建 ServerConfiguration
├─ 配置监听器 (HTTP:8080, WebSocket:8080, MQTT:1883, TCP:9999)
├─ 创建 NetworkService 实例
├─ 添加关闭钩子
└─ 调用 service.start()

NetworkService.start()
├─ extensionBootstrap.startExtensionSystem()
│  ├─ 扫描扩展目录
│  ├─ 加载扩展 JAR
│  ├─ 创建 ClassLoader
│  ├─ 实例化扩展类
│  └─ 调用 extensionStart()
├─ networkLauncher.startServer()
│  ├─ 显示启动横幅
│  ├─ nettyBootstrap.startServer()
│  │  ├─ 创建 Netty 服务器
│  │  ├─ 配置服务器参数
│  │  └─ 启动服务器监听
│  └─ 显示启动完成信息
├─ messageQueue.start()
└─ statusDisplay.startStatusDisplay()
```

## 扩展启动详细过程

### 1. 扩展扫描阶段

```java
// ExtensionScanner.scanExtensions()
public List<ExtensionEvent> scanExtensions() {
    List<ExtensionEvent> events = new ArrayList<>();
    
    // 扫描 extensions 目录
    Path extensionsDir = Paths.get("extensions");
    if (Files.exists(extensionsDir)) {
        Files.walk(extensionsDir)
            .filter(path -> path.toString().endsWith(".jar"))
            .forEach(jarPath -> {
                // 解析 extension.xml
                ExtensionMetadata metadata = parseExtensionXml(jarPath);
                
                // 创建扩展事件
                ExtensionEvent event = new ExtensionEvent(
                    ExtensionEventType.ENABLE,
                    metadata.getId(),
                    metadata
                );
                events.add(event);
            });
    }
    
    return events;
}
```

### 2. 扩展加载阶段

```java
// ExtensionLifecycleHandler.handleExtensionEnable()
private void handleExtensionEnable(ExtensionEvent event) {
    // 1. 获取扩展元数据
    ExtensionMetadata metadata = event.getMetadata();
    
    // 2. 创建扩展 ClassLoader
    ClassLoader extensionClassLoader = createExtensionClassLoader(event.getExtensionId());
    
    // 3. 使用 ByteBuddy 创建增强的扩展实例
    NetworkExtension extension = createCodeBuddyExtension(
        extensionClassLoader, 
        metadata.getMainClass(), 
        event.getExtensionId()
    );
    
    // 4. 注册扩展
    extensionManager.registerExtension(extension, event.getExtensionId());
    
    // 5. 启动扩展
    extensionManager.startExtension(event.getExtensionId()).join();
}
```

### 3. 扩展实例化阶段

```java
// ExtensionCreationManager.createEnhancedExtension()
public <T> T createEnhancedExtension(Class<?> extensionClass, ClassLoader classLoader, 
                               String extensionId, Object[] args) {
    try {
        // 1. 加载扩展类
        Class<?> loadedClass = Class.forName(extensionClass.getName(), true, classLoader);
        
        // 2. 使用 ByteBuddy 增强类
        Class<?> enhancedClass = new ByteBuddy()
            .subclass(loadedClass)
            .method(ElementMatchers.any())
            .intercept(MethodDelegation.to(ExtensionInterceptor.class))
            .make()
            .load(classLoader)
            .getLoaded();
        
        // 3. 创建实例
        Constructor<?> constructor = enhancedClass.getDeclaredConstructor(
            getConstructorParameterTypes(args)
        );
        return (T) constructor.newInstance(args);
        
    } catch (Exception e) {
        throw new RuntimeException("Failed to create extension instance", e);
    }
}
```

## 消息处理启动过程

### 1. 消息队列初始化

```java
// NetworkMessageQueue 初始化
public NetworkMessageQueue(NetworkMessageConsumer messageConsumer) {
    super(1024 * 1024); // 1M buffer
    this.messageConsumer = messageConsumer;
    initializeQueue();
}

private void initializeQueue() {
    // 添加消息消费者
    addConsumer(messageConsumer);
    
    // 配置处理器映射
    protocolHandlers.put("http", httpMessageHandler);
    protocolHandlers.put("websocket", webSocketMessageHandler);
    protocolHandlers.put("mqtt", mqttMessageHandler);
    protocolHandlers.put("tcp", tcpMessageHandler);
    protocolHandlers.put("custom", customMessageHandler);
}
```

### 2. 消息处理流程

```java
// 消息处理流程
public void onMessage(ChannelHandlerContext ctx, Object message) {
    // 1. 创建网络消息事件
    NetworkMessageEvent event = createNetworkMessageEvent(ctx, message);
    
    // 2. 发布到 Disruptor 队列
    boolean published = messageQueue.publish(event);
    
    if (published) {
        log.debug("Message published to queue: {}", event.getEventId());
    } else {
        log.error("Failed to publish message to queue");
        sendErrorResponse(ctx, "Service temporarily unavailable");
    }
}
```

## 启动完成检查

### 1. 服务状态检查

```java
// 启动完成后的状态检查
public boolean isStarted() {
    return started && 
           nettyBootstrap.isStarted() && 
           extensionBootstrap.isStarted() && 
           messageQueue.isStarted();
}
```

### 2. 端口监听检查

```java
// 检查所有端口是否正常监听
public void checkPorts() {
    checkPort(8080, "HTTP/WebSocket");
    checkPort(1883, "MQTT");
    checkPort(9999, "TCP");
}

private void checkPort(int port, String service) {
    try (ServerSocket socket = new ServerSocket(port)) {
        log.info("✅ {} service listening on port {}", service, port);
    } catch (IOException e) {
        log.error("❌ {} service failed to bind to port {}", service, port);
    }
}
```

## 启动日志示例

```
[INFO] Starting Network Service...
[INFO] 🚀 开始启动网络服务组件...
[INFO] 📡 启动 Netty 服务器...
[INFO] ✅ Netty 服务器启动完成
[INFO] 🔌 启动扩展系统...
[INFO] 🔍 扫描扩展目录: extensions/
[INFO] 🔍 发现扩展: http-extension.jar
[INFO] 🔍 发现扩展: websocket-extension.jar
[INFO] 🔍 发现扩展: mqtt-extension.jar
[INFO] 🔍 发现扩展: tcp-extension.jar
[INFO] 🔍 发现扩展: custom-extension.jar
[INFO] 🔍 加载扩展: http-extension
[INFO] 🔍 创建扩展实例: HttpExtension
[INFO] ✅ 扩展 http-extension 启动成功
[INFO] 🔍 加载扩展: websocket-extension
[INFO] 🔍 创建扩展实例: WebSocketExtension
[INFO] ✅ 扩展 websocket-extension 启动成功
[INFO] 🔍 加载扩展: mqtt-extension
[INFO] 🔍 创建扩展实例: MqttExtension
[INFO] ✅ 扩展 mqtt-extension 启动成功
[INFO] 🔍 加载扩展: tcp-extension
[INFO] 🔍 创建扩展实例: TcpExtension
[INFO] ✅ 扩展 tcp-extension 启动成功
[INFO] 🔍 加载扩展: custom-extension
[INFO] 🔍 创建扩展实例: CustomProtocolExtension
[INFO] ✅ 扩展 custom-extension 启动成功
[INFO] ✅ 扩展系统启动完成
[INFO] 🚀 Network message queue started successfully
[INFO] 🎉 网络服务启动成功！所有组件已就绪
[INFO] ✅ HTTP service listening on port 8080
[INFO] ✅ WebSocket service listening on port 8080
[INFO] ✅ MQTT service listening on port 1883
[INFO] ✅ TCP service listening on port 9999
```

## 故障排除

### 1. 常见启动问题

- **端口占用**: 检查端口是否被其他服务占用
- **扩展加载失败**: 检查扩展 JAR 文件和 extension.xml 配置
- **依赖注入失败**: 检查 Guice 模块配置
- **消息队列启动失败**: 检查 Disruptor 配置

### 2. 启动参数调优

```bash
# JVM 参数调优
java -Xms512m -Xmx2g -XX:+UseG1GC \
     -Dio.netty.allocator.type=pooled \
     -Dio.netty.allocator.numHeapArenas=64 \
     -Dio.netty.allocator.numDirectArenas=64 \
     -jar network-service.jar
```

### 3. 监控和诊断

```java
// 启动状态监控
public void monitorStartupStatus() {
    ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    scheduler.scheduleAtFixedRate(() -> {
        log.info("Service Status: {}", isStarted() ? "RUNNING" : "STOPPED");
        log.info("Active Connections: {}", getActiveConnectionCount());
        log.info("Message Queue Size: {}", messageQueue.getQueueSize());
    }, 0, 30, TimeUnit.SECONDS);
}
```
