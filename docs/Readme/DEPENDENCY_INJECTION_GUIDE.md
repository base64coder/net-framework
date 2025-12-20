# 网络服务模板依赖注入使用指南

## 概述

本项目使用 **Google Guice** 作为依赖注入框架，采用分层模块化设计，实现了高度解耦和可测试的架构。

## 依赖注入架构

### 1. 核心设计原则

- **分层模块化**: 按功能划分不同的 Guice 模块
- **单例模式**: 核心服务使用 `@Singleton` 和 `asEagerSingleton()`
- **构造函数注入**: 优先使用构造函数注入，避免字段注入
- **接口绑定**: 使用接口绑定实现，便于测试和扩展

### 2. 主要 Guice 模块

```java
// GuiceContainerFactory.java - 主容器配置
public static Injector bootstrapInjector(ServerConfiguration configuration) {
    final ImmutableList.Builder<AbstractModule> modules = ImmutableList.builder();
    
    // 基础模块
    modules.add(
        new SystemInformationModule(configuration),    // 系统信息
        new LazySingletonModule(),                      // 懒加载单例
        new LifecycleModule(),                          // 生命周期管理
        new ConfigurationModule(configuration),         // 配置管理
        new NettyModule(),                              // Netty 网络模块
        new NetworkServiceMainModule(),                 // 网络服务主模块
        new ExtensionModule(),                          // 扩展系统模块
        new ExtensionDependencyModule(),                // 扩展依赖模块
        new MetricsModule(),                            // 指标监控模块
        new SecurityModule(),                           // 安全模块
        new DiagnosticModule(),                         // 诊断模块
        new SerializationModule(),                      // 序列化模块
        new QueueModule(),                              // 队列模块
        new CodecModule(),                              // 编解码器模块
        new ValidationModule()                          // 验证模块
    );
    
    return Guice.createInjector(Stage.PRODUCTION, modules.build());
}
```

## 详细模块说明

### 1. 网络服务主模块 (NetworkServiceMainModule)

```java
public class NetworkServiceMainModule extends AbstractModule {
    @Override
    protected void configure() {
        // 绑定启动横幅显示器
        bind(StartupBanner.class).asEagerSingleton();
        
        // 绑定网络服务启动器
        bind(NetworkServiceLauncher.class).asEagerSingleton();
        
        // 绑定扩展启动器
        bind(ExtensionBootstrap.class).asEagerSingleton();
        
        // 绑定扩展管理器
        bind(ExtensionManager.class).asEagerSingleton();
    }
}
```

### 2. 扩展依赖模块 (ExtensionDependencyModule)

```java
public class ExtensionDependencyModule extends AbstractModule {
    @Override
    protected void configure() {
        // 注册统计收集器
        bind(StatisticsCollector.class).asEagerSingleton();
        
        // 注册网络消息队列
        bind(NetworkMessageQueue.class).asEagerSingleton();
        
        // 注册 MQTT 扩展依赖
        bind(MqttServer.class).asEagerSingleton();
        bind(MqttMessageHandler.class).asEagerSingleton();
        bind(MqttConnectionManager.class).asEagerSingleton();
        
        // 注册 TCP 扩展依赖
        bind(TcpServer.class).asEagerSingleton();
        bind(TcpMessageHandler.class).asEagerSingleton();
        bind(TcpConnectionManager.class).asEagerSingleton();
        bind(TcpProtocolHandler.class).to(GrpcTcpProtocolHandler.class).asEagerSingleton();
        
        // 注册 WebSocket 扩展依赖
        bind(WebSocketServer.class).asEagerSingleton();
        bind(WebSocketMessageHandler.class).asEagerSingleton();
        bind(WebSocketConnectionManager.class).asEagerSingleton();
        
        // 注册 Custom 扩展依赖
        bind(CustomServer.class).asEagerSingleton();
        bind(CustomMessageHandler.class).asEagerSingleton();
        bind(CustomConnectionManager.class).asEagerSingleton();
        bind(CustomCodecFactory.class).to(DefaultCustomCodec.class).asEagerSingleton();
    }
}
```

### 3. 队列模块 (QueueModule)

```java
public class QueueModule extends AbstractModule {
    @Override
    protected void configure() {
        // 绑定网络消息队列相关组件
        bind(NetworkMessageEventFactory.class).asEagerSingleton();
        bind(NetworkMessageConsumer.class).asEagerSingleton();
        bind(NetworkMessageQueue.class).asEagerSingleton();
    }
}
```

### 4. 配置模块 (ConfigurationModule)

```java
public class ConfigurationModule extends AbstractModule {
    private final ServerConfiguration configuration;
    
    public ConfigurationModule(ServerConfiguration configuration) {
        this.configuration = configuration;
    }
    
    @Override
    protected void configure() {
        // 绑定服务器配置
        bind(ServerConfiguration.class).toInstance(configuration);
        
        // 绑定服务器ID
        bind(ServerId.class).toInstance(new ServerId(configuration.getServerId()));
        
        // 绑定配置服务
        bind(ConfigurationService.class).asEagerSingleton();
    }
}
```

## 依赖注入使用方式

### 1. 构造函数注入 (推荐)

```java
@Singleton
public class ExtensionCreationManager {
    private static final Logger log = LoggerFactory.getLogger(ExtensionCreationManager.class);
    
    @Inject
    public ExtensionCreationManager() {
        // 构造函数注入，Guice 会自动注入依赖
    }
}
```

### 2. 字段注入

```java
@Singleton
public class StatisticsAware {
    protected final StatisticsCollector statisticsCollector;
    
    @Inject
    public StatisticsAware(@NotNull StatisticsCollector statisticsCollector) {
        this.statisticsCollector = statisticsCollector;
    }
}
```

### 3. 手动获取实例

```java
public class NetworkService {
    private final Injector injector;
    
    public NetworkService(ServerConfiguration config) {
        // 创建依赖注入容器
        this.injector = GuiceContainerFactory.bootstrapInjector(configuration);
        
        // 手动获取核心组件
        this.extensionBootstrap = injector.getInstance(ExtensionBootstrap.class);
        this.networkLauncher = injector.getInstance(NetworkServiceLauncher.class);
        this.extensionManager = injector.getInstance(ExtensionManager.class);
        this.messageQueue = injector.getInstance(NetworkMessageQueue.class);
        this.messageHandler = injector.getInstance(NetworkMessageHandler.class);
    }
}
```

### 4. 扩展依赖注入

```java
// 在扩展生命周期处理器中获取扩展依赖
private Object[] getCustomExtensionDependencies() {
    try {
        Object[] dependencies = new Object[6];
        
        // 从 Guice 容器中获取 Custom 扩展的依赖
        dependencies[0] = injector.getInstance(CustomServer.class);
        dependencies[1] = injector.getInstance(CustomMessageHandler.class);
        dependencies[2] = injector.getInstance(CustomConnectionManager.class);
        dependencies[3] = injector.getInstance(CustomCodecFactory.class);
        dependencies[4] = injector.getInstance(NetworkMessageQueue.class);
        dependencies[5] = injector.getInstance(StatisticsCollector.class);
        
        return dependencies;
    } catch (Exception e) {
        log.error("Failed to get Custom extension dependencies", e);
        return new Object[0];
    }
}
```

## 依赖注入生命周期

### 1. 容器创建阶段

```java
// 1. 创建主容器
Injector mainInjector = GuiceContainerFactory.bootstrapInjector(configuration);

// 2. 创建扩展系统容器
Injector extensionInjector = GuiceContainerFactory.extensionInjector(configuration);

// 3. 创建持久化系统容器
Injector persistenceInjector = GuiceContainerFactory.persistenceInjector(configuration);
```

### 2. 模块加载顺序

```
1. SystemInformationModule     - 系统信息模块
2. LazySingletonModule        - 懒加载单例模块
3. LifecycleModule           - 生命周期管理模块
4. ConfigurationModule       - 配置管理模块
5. NettyModule               - Netty 网络模块
6. NetworkServiceMainModule  - 网络服务主模块
7. ExtensionModule           - 扩展系统模块
8. ExtensionDependencyModule  - 扩展依赖模块
9. MetricsModule             - 指标监控模块
10. SecurityModule            - 安全模块
11. DiagnosticModule          - 诊断模块
12. SerializationModule       - 序列化模块
13. QueueModule               - 队列模块
14. CodecModule               - 编解码器模块
15. ValidationModule          - 验证模块
```

### 3. 单例模式使用

```java
// 使用 @Singleton 注解
@Singleton
public class NetworkMessageQueue extends DisruptorQueue<NetworkMessageEvent> {
    // 实现
}

// 使用 asEagerSingleton() 绑定
bind(StatisticsCollector.class).asEagerSingleton();
bind(NetworkMessageQueue.class).asEagerSingleton();
```

## 依赖注入最佳实践

### 1. 接口绑定

```java
// 绑定接口到实现
bind(TcpProtocolHandler.class).to(GrpcTcpProtocolHandler.class).asEagerSingleton();
bind(CustomCodecFactory.class).to(DefaultCustomCodec.class).asEagerSingleton();
```

### 2. 实例绑定

```java
// 绑定具体实例
bind(ServerConfiguration.class).toInstance(configuration);
bind(ServerId.class).toInstance(new ServerId(configuration.getServerId()));
```

### 3. 条件绑定

```java
// 根据条件绑定不同实现
if (configuration.isProduction()) {
    bind(Logger.class).to(ProductionLogger.class);
} else {
    bind(Logger.class).to(DevelopmentLogger.class);
}
```

### 4. 循环依赖处理

```java
// 使用 Provider 避免循环依赖
bind(ServiceA.class).toProvider(() -> {
    ServiceB serviceB = injector.getInstance(ServiceB.class);
    return new ServiceA(serviceB);
});
```

## 测试中的依赖注入

### 1. 测试模块

```java
public class TestModule extends AbstractModule {
    @Override
    protected void configure() {
        // 绑定测试用的 Mock 对象
        bind(NetworkMessageQueue.class).to(MockNetworkMessageQueue.class);
        bind(StatisticsCollector.class).to(MockStatisticsCollector.class);
    }
}
```

### 2. 测试注入

```java
@Test
public void testService() {
    // 创建测试容器
    Injector testInjector = Guice.createInjector(new TestModule());
    
    // 获取测试实例
    NetworkService service = testInjector.getInstance(NetworkService.class);
    
    // 执行测试
    assertNotNull(service);
}
```

## 依赖注入配置示例

### 1. 完整的主模块配置

```java
public class NetworkServiceMainModule extends AbstractModule {
    @Override
    protected void configure() {
        // 核心服务
        bind(StartupBanner.class).asEagerSingleton();
        bind(NetworkServiceLauncher.class).asEagerSingleton();
        bind(ExtensionBootstrap.class).asEagerSingleton();
        bind(ExtensionManager.class).asEagerSingleton();
        
        // 消息处理
        bind(NetworkMessageQueue.class).asEagerSingleton();
        bind(NetworkMessageConsumer.class).asEagerSingleton();
        bind(NetworkMessageEventFactory.class).asEagerSingleton();
        
        // 统计监控
        bind(StatisticsCollector.class).asEagerSingleton();
        bind(ServerStatusDisplay.class).asEagerSingleton();
    }
}
```

### 2. 扩展依赖配置

```java
public class ExtensionDependencyModule extends AbstractModule {
    @Override
    protected void configure() {
        // 协议扩展依赖
        configureHttpDependencies();
        configureWebSocketDependencies();
        configureMqttDependencies();
        configureTcpDependencies();
        configureCustomDependencies();
    }
    
    private void configureHttpDependencies() {
        bind(HttpServer.class).asEagerSingleton();
        bind(HttpRequestHandler.class).asEagerSingleton();
        bind(HttpResponseHandler.class).asEagerSingleton();
        bind(HttpRouteManager.class).asEagerSingleton();
        bind(HttpMiddlewareManager.class).asEagerSingleton();
    }
    
    private void configureWebSocketDependencies() {
        bind(WebSocketServer.class).asEagerSingleton();
        bind(WebSocketMessageHandler.class).asEagerSingleton();
        bind(WebSocketConnectionManager.class).asEagerSingleton();
    }
    
    // ... 其他协议配置
}
```

## 故障排除

### 1. 常见问题

- **循环依赖**: 使用 Provider 或重新设计依赖关系
- **绑定缺失**: 检查模块配置，确保所有依赖都已绑定
- **作用域冲突**: 避免在单例中注入非单例对象
- **初始化顺序**: 使用 `asEagerSingleton()` 确保初始化顺序

### 2. 调试技巧

```java
// 启用 Guice 调试
Injector injector = Guice.createInjector(
    Stage.DEVELOPMENT,  // 使用开发模式
    modules
);

// 检查绑定
Set<Binding<?>> bindings = injector.getBindings().entrySet();
for (Map.Entry<Key<?>, Binding<?>> entry : bindings) {
    System.out.println("Bound: " + entry.getKey() + " -> " + entry.getValue());
}
```

### 3. 性能优化

```java
// 使用懒加载减少启动时间
bind(ExpensiveService.class).in(Scopes.SINGLETON);

// 使用 Provider 延迟创建
bind(ExpensiveService.class).toProvider(ExpensiveServiceProvider.class);
```

## 总结

本项目采用 Google Guice 作为依赖注入框架，通过分层模块化设计实现了：

1. **高度解耦**: 各组件通过接口依赖，便于测试和扩展
2. **生命周期管理**: 使用单例模式确保资源合理使用
3. **配置灵活**: 支持不同环境的配置绑定
4. **扩展友好**: 为扩展系统提供了完整的依赖注入支持

这种设计使得整个系统具有良好的可维护性、可测试性和可扩展性。
