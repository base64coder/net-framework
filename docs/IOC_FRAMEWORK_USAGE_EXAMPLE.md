# IoC框架使用示例

## 📋 概述

本文档展示如何使用增强后的IoC框架，包括模块化配置和编译期校验功能。

## 🚀 基础使用

### **1. 创建应用上下文**
```java
// 创建应用上下文
NetworkApplicationContext context = new DefaultNetworkApplicationContext();

// 添加模块
ModuleManager moduleManager = new ModuleManager();
moduleManager.addModule(new NetworkServiceModule());
moduleManager.addModule(new ExtensionModule());

// 配置模块
moduleManager.configureModules(context);

// 刷新容器
context.refresh();
```

### **2. 使用Bean**
```java
// 获取Bean
HttpRequestHandler handler = context.getBean(HttpRequestHandler.class);
StatisticsCollector collector = context.getBean(StatisticsCollector.class);

// 使用Bean
handler.handleRequest(request);
collector.collectStatistics(data);
```

## 🔧 模块化配置

### **1. 创建自定义模块**
```java
public class CustomModule extends AbstractIoCModule {
    
    @Override
    public void configure(NetworkApplicationContext context) {
        // 绑定接口到实现
        bind(context, UserService.class, UserServiceImpl.class);
        
        // 绑定单例
        bind(context, "userRepository", new UserRepositoryImpl());
        
        // 绑定配置
        bindInstance(context, "databaseConfig", createDatabaseConfig());
    }
    
    @Override
    public String getModuleName() {
        return "CustomModule";
    }
    
    @Override
    public String[] getDependencies() {
        return new String[]{"NetworkServiceModule"};
    }
}
```

### **2. 模块依赖管理**
```java
// 模块管理器会自动处理依赖关系
ModuleManager moduleManager = new ModuleManager();

// 添加模块（顺序不重要，会自动按依赖排序）
moduleManager.addModule(new DatabaseModule());
moduleManager.addModule(new NetworkServiceModule());
moduleManager.addModule(new CustomModule());

// 配置模块
moduleManager.configureModules(context);
```

## 🔍 编译期校验

### **1. 验证类依赖**
```java
// 验证类的依赖关系
ValidationResult result = CompileTimeValidator.validateDependencies(NetworkService.class);

if (result.isValid()) {
    System.out.println("✅ Dependencies are valid");
} else {
    System.out.println("❌ Validation errors:");
    for (String error : result.getErrors()) {
        System.out.println("  - " + error);
    }
}
```

### **2. 注解驱动的依赖注入**
```java
@Component
public class NetworkService {
    
    @Autowired
    private HttpRequestHandler requestHandler;
    
    @Autowired
    private StatisticsCollector statisticsCollector;
    
    @Value("${server.port:8080}")
    private int serverPort;
    
    @PostConstruct
    public void initialize() {
        // 初始化逻辑
    }
    
    @PreDestroy
    public void cleanup() {
        // 清理逻辑
    }
}
```

## 📊 与Guice对比

### **1. 模块配置对比**

#### **Guice方式**
```java
public class NetworkServiceModule extends AbstractModule {
    @Override
    protected void configure() {
        bind(HttpRequestHandler.class).to(HttpRequestHandlerImpl.class);
        bind(StatisticsCollector.class).in(Singleton.class);
        bind(String.class).annotatedWith(Names.named("server.port")).toInstance("8080");
    }
}
```

#### **新IoC框架方式**
```java
public class NetworkServiceModule extends AbstractIoCModule {
    @Override
    public void configure(NetworkApplicationContext context) {
        bind(context, HttpRequestHandler.class, HttpRequestHandlerImpl.class);
        bind(context, "statisticsCollector", StatisticsCollector.class);
        bindInstance(context, "server.port", "8080");
    }
}
```

### **2. 依赖注入对比**

#### **Guice方式**
```java
@Inject
private HttpRequestHandler requestHandler;

@Inject
public NetworkService(HttpRequestHandler handler, StatisticsCollector collector) {
    // 构造函数注入
}
```

#### **新IoC框架方式**
```java
@Autowired
private HttpRequestHandler requestHandler;

@Autowired
public NetworkService(HttpRequestHandler handler, StatisticsCollector collector) {
    // 构造函数注入
}
```

## 🎯 高级功能

### **1. 条件绑定**
```java
public class ConditionalModule extends AbstractIoCModule {
    @Override
    public void configure(NetworkApplicationContext context) {
        // 根据条件绑定不同的实现
        if (isProduction()) {
            bind(context, DatabaseService.class, ProductionDatabaseService.class);
        } else {
            bind(context, DatabaseService.class, TestDatabaseService.class);
        }
    }
}
```

### **2. 动态模块加载**
```java
// 动态加载模块
ModuleManager moduleManager = new ModuleManager();
moduleManager.addModule(new NetworkServiceModule());

// 运行时添加新模块
moduleManager.addModule(new DynamicModule());
moduleManager.configureModules(context);
```

### **3. 模块信息查询**
```java
// 获取模块信息
List<ModuleManager.ModuleInfo> modules = moduleManager.getModuleInfo();
for (ModuleManager.ModuleInfo module : modules) {
    System.out.println("Module: " + module.getName());
    System.out.println("Version: " + module.getVersion());
    System.out.println("Description: " + module.getDescription());
}
```

## 🏆 优势总结

### **1. 模块化配置**
- ✅ **类似Guice**: 提供模块化配置功能
- ✅ **依赖管理**: 自动处理模块依赖关系
- ✅ **灵活配置**: 支持条件绑定和动态加载

### **2. 编译期校验**
- ✅ **类型安全**: 编译期检查类型兼容性
- ✅ **循环依赖检测**: 编译期发现循环依赖
- ✅ **性能优化**: 编译期优化，运行时性能更好

### **3. 开发体验**
- ✅ **注解驱动**: 使用熟悉的注解语法
- ✅ **IDE支持**: 完整的IDE支持和代码提示
- ✅ **调试友好**: 清晰的错误信息和调试支持

### **4. 性能优势**
- ✅ **编译期优化**: 编译期进行依赖解析
- ✅ **运行时性能**: 减少运行时反射使用
- ✅ **内存优化**: 更高效的内存使用

## 🚀 迁移指南

### **从Guice迁移**
1. **替换Module**: 将Guice Module替换为IoCModule
2. **更新注解**: 将@Inject替换为@Autowired
3. **配置迁移**: 将Guice配置迁移到新框架
4. **测试验证**: 确保功能正常

### **迁移示例**
```java
// 原Guice代码
public class OldModule extends AbstractModule {
    @Override
    protected void configure() {
        bind(Service.class).to(ServiceImpl.class);
    }
}

// 新IoC框架代码
public class NewModule extends AbstractIoCModule {
    @Override
    public void configure(NetworkApplicationContext context) {
        bind(context, Service.class, ServiceImpl.class);
    }
}
```

新的IoC框架完全支持模块化配置和编译期校验依赖，提供了与Guice相当甚至更好的开发体验！🎉
