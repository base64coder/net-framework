# 仅保留4个模块并使用 Google Guice 的可行性分析

> **说明（阶段 G）**：本文为迁移前可行性草稿；当前仓库 **`framework`** 模块集合、**Guice** 装配与 **Protobuf / gRPC** 工具链请以 **`README.md`**、**`删除模块.md`**、**`plan.md`** 及根 **`pom.xml`** 为准。

## 一、保留的模块

1. **framework/net-api** - 基础 API 层
2. **framework/net-annotations** - 注解定义模块
3. **extensions** - 扩展模块（包含所有协议扩展）
4. **core** - 核心业务模块

## 二、需要移除的 Framework 模块

- ❌ **net-beans** - Bean 工厂与定义模块
- ❌ **net-context** - 应用上下文模块
- ❌ **net-aop** - AOP 支持模块
- ❌ **net-web** - Web 支持模块
- ❌ **net-core** - 框架核心功能模块（如果存在）
- ❌ **net-persistent** - 持久化模块（如果存在）

## 三、Core 模块对 Framework 模块的依赖分析

### 3.1 依赖统计

| Framework 模块 | 使用场景 | 使用频率 | 关键类 |
|---------------|---------|---------|--------|
| **net-context** | 应用上下文管理 | ⭐⭐⭐⭐⭐ | `ApplicationContext`, `AnnotationConfigApplicationContext` |
| **net-beans** | 依赖注入配置 | ⭐⭐⭐⭐⭐ | `AbstractModule`, `Module`, `@Inject`, `@Singleton`, `@PostConstruct` |
| **net-aop** | AOP 拦截器 | ⭐⭐⭐ | `MethodInterceptor`, `MethodInvocation`, `@Order` |
| **net-web** | Web 功能 | ⭐⭐ | `DispatcherServlet`, `MessageSource` |

### 3.2 具体使用情况

#### 3.2.1 ApplicationContext (net-context)

**使用位置**（约 20+ 处）：
- `IoCContainerFactory.java` - 创建和管理容器
- `NetworkService.java` - 获取 Bean
- `ExtensionLifecycleHandler.java` - 扩展系统容器
- `MessageHandlerRegistry.java` - 消息处理器注册
- `ComponentScanner.java` - 组件扫描
- `IoCBeanProvider.java` - Bean 提供者
- 等等...

**关键代码**：
```java
// IoCContainerFactory.java
AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
context.registerModule(module);
context.refresh();
return context;

// NetworkService.java
this.applicationContext = IoCContainerFactory.bootstrapInjector(configuration);
this.extensionBootstrap = applicationContext.getBean(ExtensionBootstrap.class);
```

#### 3.2.2 AbstractModule (net-beans)

**使用位置**（约 20 个 Module 类）：
- `NetworkServiceMainModule.java`
- `AopModule.java`
- `WebModule.java`
- `PersistenceModule.java`
- `ValidationModule.java`
- 等等...

**关键代码**：
```java
public class NetworkServiceMainModule extends AbstractModule {
    @Override
    protected void configure() {
        bind(StartupBanner.class).asEagerSingleton();
        bind(NetworkServiceLauncher.class).asEagerSingleton();
        // ...
    }
}
```

#### 3.2.3 @Inject, @Singleton, @PostConstruct (net-beans)

**使用统计**：
- `@Inject`: 152 处（94 个文件）
- `@Singleton`: 多处使用
- `@PostConstruct`: 多处使用

**关键代码**：
```java
@Singleton
public class MessageHandlerInitializer {
    @Inject
    private ApplicationContext applicationContext;
    
    @PostConstruct
    public void initialize() {
        // 初始化逻辑
    }
}
```

#### 3.2.4 AOP (net-aop)

**使用位置**：
- `SmartTransactionInterceptor.java` - 事务拦截器
- `ResponseWrapperAdvice.java` - 响应包装
- `ValidationInterceptor.java` - 验证拦截器
- `AopModule.java` - AOP 配置

**关键代码**：
```java
@Order(1)
public class SmartTransactionInterceptor implements MethodInterceptor {
    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        // 事务处理逻辑
        return invocation.proceed();
    }
}
```

#### 3.2.5 Web (net-web)

**使用位置**：
- `UnifiedHttpRequestHandler.java` - 使用 `DispatcherServlet`
- `WebModule.java` - 使用 `MessageSource`

## 四、使用 Google Guice 的迁移方案

### 4.1 可行性评估

| 功能 | 当前实现 | Guice 替代方案 | 可行性 | 工作量 |
|------|---------|---------------|--------|--------|
| **依赖注入** | `ApplicationContext` | `Injector` | ✅ 可行 | ⭐⭐⭐ |
| **模块配置** | `AbstractModule` | `AbstractModule` (Guice) | ✅ 完全兼容 | ⭐ |
| **注解支持** | `@Inject`, `@Singleton` | Guice 原生支持 | ✅ 完全兼容 | ⭐ |
| **生命周期** | `@PostConstruct` | Guice 扩展或自定义 | ⚠️ 需要适配 | ⭐⭐ |
| **AOP** | 自定义 AOP | Guice AOP | ✅ 可行 | ⭐⭐⭐ |
| **Web 功能** | `DispatcherServlet` | 需要重新实现 | ⚠️ 需要适配 | ⭐⭐⭐⭐ |
| **组件扫描** | `@ComponentScan` | 需要自定义实现 | ⚠️ 需要适配 | ⭐⭐⭐ |

### 4.2 迁移步骤

#### 步骤 1：替换依赖注入容器

**当前代码**：
```java
// IoCContainerFactory.java
AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
context.registerModule(module);
context.refresh();
return context;
```

**Guice 替代**：
```java
// IoCContainerFactory.java
List<com.google.inject.Module> modules = new ArrayList<>();
modules.add(new NetworkServiceMainModule());
// ... 其他模块
Injector injector = Guice.createInjector(modules);
return injector;
```

**需要修改**：
- `IoCContainerFactory.java` - 完全重写
- `NetworkService.java` - 替换 `ApplicationContext` 为 `Injector`
- 所有使用 `applicationContext.getBean()` 的地方改为 `injector.getInstance()`

#### 步骤 2：迁移 Module 类

**当前代码**：
```java
public class NetworkServiceMainModule extends AbstractModule {
    @Override
    protected void configure() {
        bind(StartupBanner.class).asEagerSingleton();
    }
}
```

**Guice 替代**：
```java
public class NetworkServiceMainModule extends com.google.inject.AbstractModule {
    @Override
    protected void configure() {
        bind(StartupBanner.class).asEagerSingleton();
    }
}
```

**工作量**：约 20 个 Module 类需要修改导入语句，逻辑基本不变。

#### 步骤 3：处理 @PostConstruct

**方案 A：使用 Guice 扩展**
```xml
<dependency>
    <groupId>com.google.inject.extensions</groupId>
    <artifactId>guice-servlet</artifactId>
    <version>5.1.0</version>
</dependency>
```

**方案 B：自定义实现**
```java
// 在 Module 中注册 PostConstruct 处理器
bindListener(Matchers.any(), new PostConstructTypeListener());
```

**工作量**：需要实现 `PostConstruct` 处理器，影响所有使用 `@PostConstruct` 的类。

#### 步骤 4：迁移 AOP

**当前代码**：
```java
public class SmartTransactionInterceptor implements MethodInterceptor {
    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        return invocation.proceed();
    }
}
```

**Guice AOP 替代**：
```java
@Singleton
public class SmartTransactionInterceptor implements MethodInterceptor {
    @Inject
    public SmartTransactionInterceptor() {}
    
    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        return invocation.proceed();
    }
}

// 在 Module 中配置
bindInterceptor(
    Matchers.annotatedWith(Transactional.class),
    Matchers.any(),
    new SmartTransactionInterceptor()
);
```

**工作量**：需要重写所有 AOP 拦截器，调整配置方式。

#### 步骤 5：处理 Web 功能

**当前代码**：
```java
import com.dtc.framework.web.servlet.DispatcherServlet;
```

**Guice 替代**：
- 方案 A：使用 `guice-servlet` 扩展
- 方案 B：重新实现 `DispatcherServlet` 功能

**工作量**：较大，需要重新实现 Web 相关功能。

#### 步骤 6：组件扫描

**当前代码**：
```java
@ComponentScan(basePackages = "com.dtc.core")
public class ComponentScanConfig {
}
```

**Guice 替代**：
- 需要自定义实现组件扫描功能
- 或使用第三方库（如 `guice-assistedinject`）

**工作量**：需要实现组件扫描逻辑。

## 五、迁移工作量评估

### 5.1 代码修改统计

| 类型 | 文件数 | 修改复杂度 | 工作量（人天） |
|------|--------|-----------|--------------|
| **IoC 容器替换** | 1 | 高 | 3-5 |
| **Module 类迁移** | 20 | 低 | 1 |
| **@PostConstruct 处理** | 10+ | 中 | 2-3 |
| **AOP 迁移** | 5+ | 高 | 3-5 |
| **Web 功能** | 5+ | 高 | 5-7 |
| **组件扫描** | 3+ | 中 | 2-3 |
| **测试修复** | 20+ | 中 | 3-5 |
| **总计** | 60+ | - | **19-29 人天** |

### 5.2 风险评估

| 风险 | 影响 | 可能性 | 缓解措施 |
|------|------|--------|---------|
| **功能缺失** | 高 | 中 | 充分测试，逐步迁移 |
| **性能下降** | 中 | 低 | 性能测试对比 |
| **兼容性问题** | 高 | 中 | 保持 API 兼容性 |
| **学习曲线** | 中 | 高 | 团队培训 |

## 六、结论与建议

### 6.1 可行性结论

✅ **技术上可行**，但需要大量重构工作。

### 6.2 优势

1. ✅ **简化架构**：减少模块数量，降低复杂度
2. ✅ **成熟框架**：Google Guice 是成熟的 DI 框架
3. ✅ **社区支持**：Guice 有丰富的社区和文档
4. ✅ **性能**：Guice 性能优秀

### 6.3 劣势

1. ❌ **大量重构**：需要修改 60+ 个文件
2. ❌ **功能缺失**：需要重新实现部分功能（如组件扫描）
3. ❌ **学习成本**：团队需要学习 Guice
4. ❌ **测试成本**：需要全面回归测试

### 6.4 建议

#### 方案 A：完全迁移（不推荐）

**理由**：
- 工作量巨大（19-29 人天）
- 风险高
- 收益不明显

#### 方案 B：渐进式迁移（推荐）

**步骤**：
1. **第一阶段**：保持现有框架，但添加 Guice 作为可选方案
2. **第二阶段**：新功能使用 Guice
3. **第三阶段**：逐步迁移旧代码

#### 方案 C：保持现状（最推荐）

**理由**：
1. ✅ 现有框架已经工作良好
2. ✅ 自研框架更符合项目需求
3. ✅ 避免大量重构风险
4. ✅ 保持架构一致性

### 6.5 最终建议

**不建议完全迁移到 Guice**，原因：

1. **工作量巨大**：需要 19-29 人天的工作量
2. **风险高**：可能引入新的 bug
3. **收益不明显**：现有框架已经满足需求
4. **架构一致性**：保持自研框架的一致性更好

**如果确实需要简化架构**，建议：

1. **保留核心模块**：`net-api`, `net-annotations`, `core`, `extensions`
2. **合并框架模块**：将 `net-beans`, `net-context`, `net-aop`, `net-web` 合并为一个 `net-framework` 模块
3. **保持现有实现**：不迁移到 Guice，保持自研框架

这样可以：
- ✅ 减少模块数量（从 8+ 个减少到 5 个）
- ✅ 保持架构一致性
- ✅ 避免大量重构工作
- ✅ 降低风险
