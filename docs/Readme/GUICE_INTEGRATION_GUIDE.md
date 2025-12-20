# Network Framework 与 Guice 集成指南

## 📋 概述

Network Framework 深度集成Google Guice依赖注入框架，与现有网络服务模板的Guice架构无缝协作，提供Spring风格的ApplicationContext功能，同时保持高性能的网络服务特性。

## 🏗️ 架构设计

### 1. **双容器架构**

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           双容器架构设计                                          │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        网络服务容器 (Network Service Container)         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ NetworkService │  │ ExtensionManager│  │ StatisticsCollector│      │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  │                                                                         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ NetworkMessageQueue│ │ TcpServer      │  │ HttpServer      │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                   │                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        框架容器 (Framework Container)                    │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ ApplicationContext│ │ BeanFactory    │  │ ComponentScanner│        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  │                                                                         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ UserService     │  │ UserController  │  │ UserRepository  │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
```

### 2. **集成层次**

| 层次 | 网络服务容器 | 框架容器 | 集成方式 |
|------|-------------|----------|----------|
| **基础设施** | GuiceContainerFactory | GuiceFrameworkBootstrap | 双容器启动 |
| **Bean管理** | 网络服务Bean | 框架Bean | 跨容器访问 |
| **依赖注入** | @Inject | @Autowired | 注解兼容 |
| **生命周期** | Guice Scope | Spring Lifecycle | 统一管理 |

## 🔧 核心实现

### 1. **GuiceApplicationContext**

```java
// 基于Guice的应用上下文
public class GuiceApplicationContext implements ConfigurableApplicationContext {
    
    private final ServerConfiguration configuration;
    private final Injector injector;
    private final BeanDefinitionRegistry registry;
    private final BeanFactory beanFactory;
    
    @Override
    public <T> T getBean(Class<T> beanType) {
        return injector.getInstance(beanType);
    }
    
    @Override
    public void refresh() {
        // 1. 创建Guice模块
        // 2. 创建Guice注入器
        // 3. 初始化单例Bean
    }
}
```

### 2. **框架模块系统**

```java
// 框架核心模块
public class FrameworkModule extends AbstractModule {
    @Override
    protected void configure() {
        bind(ApplicationContext.class).to(GuiceApplicationContext.class);
        bind(BeanDefinitionRegistry.class).in(Scopes.SINGLETON);
        bind(BeanFactory.class).in(Scopes.SINGLETON);
    }
}

// 组件扫描模块
public class ComponentScanModule extends AbstractModule {
    @Provides
    @Singleton
    public ComponentScanner provideComponentScanner() {
        ComponentScanner scanner = new ComponentScanner();
        scanner.scanComponents("com.dtc.framework.example");
        return scanner;
    }
}
```

### 3. **网络服务集成模块**

```java
// 网络服务集成模块
public class NetworkServiceIntegrationModule extends AbstractModule {
    
    private final Injector networkInjector;
    
    @Override
    protected void configure() {
        // 绑定网络服务组件到框架容器
        bind(NetworkServiceLauncher.class)
            .toProvider(() -> networkInjector.getInstance(NetworkServiceLauncher.class));
        
        bind(ExtensionManager.class)
            .toProvider(() -> networkInjector.getInstance(ExtensionManager.class));
        
        bind(StatisticsCollector.class)
            .toProvider(() -> networkInjector.getInstance(StatisticsCollector.class));
    }
}
```

## 🚀 使用方式

### 1. **基础使用**

```java
// 创建配置
ServerConfiguration config = ServerConfiguration.builder()
        .serverName("Network Framework with Guice")
        .build();

// 创建应用上下文（集成现有Guice架构）
ApplicationContext context = GuiceFrameworkBootstrap.createApplicationContext(
        config, 
        "com.dtc.framework.example"  // 扫描包路径
);

// 获取Bean
UserService userService = context.getBean(UserService.class);
```

### 2. **服务层开发**

```java
@Service
public class UserService {
    
    @Autowired
    private UserRepository userRepository;
    
    // 可以注入网络服务组件
    @Autowired
    private StatisticsCollector statisticsCollector;
    
    @Autowired
    private NetworkMessageQueue messageQueue;
    
    public User findById(Long id) {
        // 记录统计信息
        statisticsCollector.onRequestStart();
        
        User user = userRepository.findById(id);
        
        // 发送消息到队列
        if (user != null) {
            messageQueue.publish(createUserEvent(user));
        }
        
        return user;
    }
}
```

### 3. **Web控制器开发**

```java
@RestController
@RequestMapping("/api/users")
public class UserController {
    
    @Autowired
    private UserService userService;
    
    // 可以注入网络服务组件
    @Autowired
    private ExtensionManager extensionManager;
    
    @GetMapping("/{id}")
    public User getUser(@PathVariable Long id) {
        return userService.findById(id);
    }
}
```

## 📊 功能对比

### 1. **与纯Spring框架对比**

| 功能 | Spring Framework | Network Framework + Guice | 优势 |
|------|------------------|---------------------------|------|
| **IoC容器** | ApplicationContext | GuiceApplicationContext | 基于Guice高性能 |
| **依赖注入** | @Autowired | @Autowired + @Inject | 双重注解支持 |
| **Bean管理** | Spring BeanFactory | Guice + BeanFactory | 高性能Bean管理 |
| **组件扫描** | @ComponentScan | ComponentScanModule | 基于Guice模块 |
| **网络服务** | 需要额外配置 | 原生集成 | 无缝集成 |

### 2. **与纯Guice对比**

| 功能 | 纯Guice | Network Framework + Guice | 优势 |
|------|---------|---------------------------|------|
| **开发体验** | 命令式 | 声明式 | Spring风格注解 |
| **Web开发** | 需要手动配置 | 自动配置 | 零配置Web MVC |
| **组件扫描** | 手动注册 | 自动扫描 | 自动发现组件 |
| **生命周期** | Guice Scope | Spring Lifecycle | 统一生命周期管理 |

## 🎯 技术优势

### 1. **高性能架构**

- **基于Guice**: 轻量级、高性能的依赖注入
- **双容器设计**: 网络服务容器 + 框架容器
- **零配置启动**: 自动扫描和注册组件
- **内存优化**: 共享网络服务组件

### 2. **无缝集成**

- **现有架构兼容**: 完全兼容现有网络服务模板
- **渐进式采用**: 可以逐步采用框架功能
- **向后兼容**: 保持现有API不变
- **性能无损**: 不影响网络服务性能

### 3. **现代化开发**

- **声明式编程**: 基于注解的开发方式
- **自动依赖注入**: 减少样板代码
- **组件自动扫描**: 零配置组件注册
- **统一异常处理**: 简化错误处理

## 🔧 高级功能

### 1. **跨容器Bean访问**

```java
@Service
public class BusinessService {
    
    // 注入框架Bean
    @Autowired
    private UserRepository userRepository;
    
    // 注入网络服务Bean
    @Autowired
    private StatisticsCollector statisticsCollector;
    
    // 注入消息队列
    @Autowired
    private NetworkMessageQueue messageQueue;
    
    public void processUser(User user) {
        // 业务逻辑
        userRepository.save(user);
        
        // 统计信息
        statisticsCollector.onRequestComplete(100);
        
        // 发送消息
        messageQueue.publish(createEvent(user));
    }
}
```

### 2. **自定义Guice模块**

```java
// 自定义业务模块
public class BusinessModule extends AbstractModule {
    @Override
    protected void configure() {
        bind(UserService.class).in(Scopes.SINGLETON);
        bind(EmailService.class).in(Scopes.SINGLETON);
        
        // 绑定接口实现
        bind(NotificationService.class).to(EmailNotificationService.class);
    }
}

// 在启动时注册
ApplicationContext context = GuiceFrameworkBootstrap.createApplicationContext(
        config, 
        new BusinessModule(),  // 自定义模块
        "com.dtc.framework.example"
);
```

### 3. **条件化Bean注册**

```java
// 条件化配置
public class ConditionalModule extends AbstractModule {
    @Override
    protected void configure() {
        if (isWebEnabled()) {
            bind(WebController.class).in(Scopes.SINGLETON);
        }
        
        if (isDatabaseEnabled()) {
            bind(DatabaseService.class).in(Scopes.SINGLETON);
        }
    }
}
```

## 📈 性能优化

### 1. **Bean缓存策略**

```java
// 单例Bean缓存
private final Map<String, Object> singletonBeans = new ConcurrentHashMap<>();

// 原型Bean不缓存，每次创建新实例
public Object getBean(String beanName) {
    if (isSingleton(beanName)) {
        return singletonBeans.computeIfAbsent(beanName, this::createBean);
    } else {
        return createBean(beanName);
    }
}
```

### 2. **延迟初始化**

```java
// 懒加载Bean
@Lazy
@Service
public class HeavyService {
    // 只有在实际使用时才初始化
}
```

### 3. **作用域优化**

```java
// 不同作用域的Bean
@Singleton  // 单例
@Service
public class UserService { }

@RequestScoped  // 请求作用域
@Component
public class RequestContext { }
```

## 🎯 最佳实践

### 1. **模块化设计**

```java
// 按功能划分模块
public class UserModule extends AbstractModule {
    @Override
    protected void configure() {
        bind(UserService.class).in(Scopes.SINGLETON);
        bind(UserRepository.class).in(Scopes.SINGLETON);
    }
}

public class NotificationModule extends AbstractModule {
    @Override
    protected void configure() {
        bind(EmailService.class).in(Scopes.SINGLETON);
        bind(SmsService.class).in(Scopes.SINGLETON);
    }
}
```

### 2. **配置外部化**

```java
// 使用@Value注入配置
@Service
public class ConfigurableService {
    
    @Value("${app.name:DefaultApp}")
    private String appName;
    
    @Value("${app.version:1.0.0}")
    private String appVersion;
}
```

### 3. **异常处理**

```java
// 统一异常处理
@ControllerAdvice
public class GlobalExceptionHandler {
    
    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleUserNotFound(UserNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse("USER_NOT_FOUND", ex.getMessage()));
    }
}
```

## 📊 总结

Network Framework 与 Guice 的深度集成为网络服务模板提供了：

1. **完整的IoC容器**: 基于Guice的高性能Bean管理
2. **Spring风格开发**: 声明式编程和自动依赖注入
3. **无缝网络服务集成**: 与现有架构完美协作
4. **高性能架构**: 保持网络服务的高性能特性
5. **现代化开发体验**: 提供与Spring框架相当的开发体验

这种设计既保持了网络服务模板的高性能特性，又提供了现代化的开发框架支持！🚀
