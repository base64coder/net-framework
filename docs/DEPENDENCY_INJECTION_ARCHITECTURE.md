# 依赖注入架构图

## Guice 容器架构

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           Guice 依赖注入容器                                    │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        GuiceContainerFactory                        │    │
│  │  • bootstrapInjector() - 主容器                                       │    │
│  │  • extensionInjector() - 扩展系统容器                                  │    │
│  │  • persistenceInjector() - 持久化系统容器                              │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                   │                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        主容器模块                                      │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ SystemInfo      │  │ LazySingleton   │  │ Lifecycle       │        │    │
│  │  │ Module          │  │ Module          │  │ Module          │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  │                                                                         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ Configuration   │  │ Netty           │  │ NetworkService   │        │    │
│  │  │ Module          │  │ Module          │  │ MainModule       │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  │                                                                         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ Extension       │  │ Extension       │  │ Metrics         │        │    │
│  │  │ Module          │  │ Dependency      │  │ Module          │        │    │
│  │  │                 │  │ Module          │  │                 │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  │                                                                         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ Security        │  │ Diagnostic      │  │ Serialization   │        │    │
│  │  │ Module          │  │ Module          │  │ Module          │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  │                                                                         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ Queue            │  │ Codec           │  │ Validation      │        │    │
│  │  │ Module           │  │ Module          │  │ Module          │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
```

## 依赖注入流程图

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           依赖注入流程                                        │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  1. 程序启动                                                                   │
│     │                                                                           │
│     ▼                                                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                    NetworkService.main()                               │    │
│  │  • 创建 ServerConfiguration                                           │    │
│  │  • 调用 GuiceContainerFactory.bootstrapInjector()                     │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│     │                                                                           │
│     ▼                                                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                    GuiceContainerFactory                               │    │
│  │  • 创建模块列表                                                        │    │
│  │  • 按顺序加载所有模块                                                   │    │
│  │  • 创建 Guice 容器                                                     │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│     │                                                                           │
│     ▼                                                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        模块加载                                        │    │
│  │  • SystemInformationModule                                            │    │
│  │  • LazySingletonModule                                               │    │
│  │  • LifecycleModule                                                   │    │
│  │  • ConfigurationModule                                               │    │
│  │  • NettyModule                                                       │    │
│  │  • NetworkServiceMainModule                                          │    │
│  │  • ExtensionModule                                                   │    │
│  │  • ExtensionDependencyModule                                         │    │
│  │  • MetricsModule                                                     │    │
│  │  • SecurityModule                                                    │    │
│  │  • DiagnosticModule                                                  │    │
│  │  • SerializationModule                                               │    │
│  │  • QueueModule                                                       │    │
│  │  • CodecModule                                                       │    │
│  │  • ValidationModule                                                  │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│     │                                                                           │
│     ▼                                                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        依赖解析                                        │    │
│  │  • 解析 @Inject 注解                                                   │    │
│  │  • 创建依赖关系图                                                       │    │
│  │  │                                                                     │    │
│  │  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐    │    │
│  │  │  │   NetworkService │  │ ExtensionBootstrap│  │ NetworkService  │    │    │
│  │  │  │                 │  │                 │  │ Launcher        │    │    │
│  │  │  └─────────────────┘  └─────────────────┘  └─────────────────┘    │    │
│  │  │           │                   │                   │                │    │
│  │  │           └───────────────────┼───────────────────┘                │    │
│  │  │                               │                                    │    │
│  │  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐    │    │
│  │  │  │ ExtensionManager│  │ NetworkMessage  │  │ Statistics       │    │    │
│  │  │  │                 │  │ Queue          │  │ Collector       │    │    │
│  │  │  └─────────────────┘  └─────────────────┘  └─────────────────┘    │    │
│  │  └─────────────────────────────────────────────────────────────────────────┘    │
│     │                                                                           │
│     ▼                                                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        实例创建                                        │    │
│  │  • 按依赖顺序创建实例                                                   │    │
│  │  • 注入依赖关系                                                        │    │
│  │  • 初始化单例对象                                                      │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│     │                                                                           │
│     ▼                                                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        服务就绪                                        │    │
│  │  • 所有依赖已注入                                                       │    │
│  │  • 服务可以正常使用                                                     │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
```

## 模块依赖关系图

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           模块依赖关系                                        │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        基础模块                                        │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ SystemInfo      │  │ LazySingleton   │  │ Lifecycle       │        │    │
│  │  │ Module          │  │ Module          │  │ Module          │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                   │                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        配置模块                                        │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ Configuration   │  │ Netty           │  │ NetworkService   │        │    │
│  │  │ Module          │  │ Module          │  │ MainModule       │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                   │                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        扩展模块                                        │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ Extension       │  │ Extension       │  │ Metrics          │        │    │
│  │  │ Module           │  │ Dependency      │  │ Module           │        │    │
│  │  │                  │  │ Module          │  │                  │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                   │                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        功能模块                                        │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ Security        │  │ Diagnostic      │  │ Serialization   │        │    │
│  │  │ Module          │  │ Module          │  │ Module          │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  │                                                                         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ Queue           │  │ Codec           │  │ Validation      │        │    │
│  │  │ Module          │  │ Module          │  │ Module          │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
```

## 依赖注入使用示例

### 1. 构造函数注入

```java
@Singleton
public class NetworkMessageQueue extends DisruptorQueue<NetworkMessageEvent> {
    private final NetworkMessageConsumer messageConsumer;
    
    @Inject
    public NetworkMessageQueue(@NotNull NetworkMessageConsumer messageConsumer) {
        super(1024 * 1024); // 1M buffer
        this.messageConsumer = messageConsumer;
        initializeQueue();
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

## 绑定配置示例

### 1. 单例绑定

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

### 2. 接口绑定

```java
// 绑定接口到实现
bind(TcpProtocolHandler.class).to(GrpcTcpProtocolHandler.class).asEagerSingleton();
bind(CustomCodecFactory.class).to(DefaultCustomCodec.class).asEagerSingleton();
```

### 3. 实例绑定

```java
// 绑定具体实例
bind(ServerConfiguration.class).toInstance(configuration);
bind(ServerId.class).toInstance(new ServerId(configuration.getServerId()));
```

### 4. 条件绑定

```java
// 根据条件绑定不同实现
if (configuration.isProduction()) {
    bind(Logger.class).to(ProductionLogger.class);
} else {
    bind(Logger.class).to(DevelopmentLogger.class);
}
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

## 总结

本项目使用 Google Guice 作为依赖注入框架，通过分层模块化设计实现了：

1. **高度解耦**: 各组件通过接口依赖，便于测试和扩展
2. **生命周期管理**: 使用单例模式确保资源合理使用
3. **配置灵活**: 支持不同环境的配置绑定
4. **扩展友好**: 为扩展系统提供了完整的依赖注入支持

这种设计使得整个系统具有良好的可维护性、可测试性和可扩展性。
