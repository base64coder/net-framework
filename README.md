# Network Service Template

基于 Netty 和 LMAX Disruptor 的高性能、模块化网络服务框架模板。它不仅支持网络协议的热插拔扩展，还内置了强大的持久化层和分布式事务支持，旨在为开发者提供一个低延迟、高吞吐、易扩展的下一代网络应用基座。

## 🚀 项目特性

- **⚡ 极致性能**

  - **Netty 驱动** - 基于 Netty 4.x 的异步非阻塞 IO 模型。
  - **Disruptor 核心** - 引入 [LMAX Disruptor](https://lmax-exchange.github.io/disruptor/) 无锁环形队列作为核心消息总线，实现纳秒级消息分发。
  - **零拷贝** - 优化的缓冲区管理和高效的 Protobuf 序列化支持。

- **💾 强大的持久化层 (Robust Persistence)**

  - **多方言支持** - 内置 MySQL, PostgreSQL, H2 等多种数据库方言适配 (`Dialect`)。
  - **读写分离** - 支持主从 (`Master-Slave`) 多数据源智能路由，通过 `@Transactional(readOnly=true)` 自动切换。
  - **分布式事务** - 内置轻量级分布式事务管理器，支持跨服务的全局事务协调 (`@DistributedTransactional`)。

- **🏗️ Guice 与模块化边界**
            
  - **依赖注入** - 使用 **Google Guice** 组装 `core` 与各框架模块；支持 `jakarta.inject`、SPI（`ModuleProvider` / `com.google.inject.Module`）扩展。
  - **横切与事务** - 事务、响应包装、校验等以 **Guice `bindInterceptor` + AOP Alliance `MethodInterceptor`** 为主（见 `PersistenceModule`、`ValidationModule` 等）。
  - **HTTP 与 Web 栈解耦** - 内核通过 **`net-api`** 的 **`HttpRequestDispatching`** 派发 HTTP；**`net-netty-servlet`** 提供 `RequestEntity` 与 Servlet API 适配；可选 **`net-http-mvc`** 串联 **`net-web`** 的 `DispatcherServlet`（**`core` 不依赖 `net-web`**）。

- **🌐 全栈协议支持**

  - **多协议接入** - 内置 HTTP/HTTPS, WebSocket, TCP, MQTT, UDP 支持。
  - **热插拔扩展** - 协议层采用 SPI 设计，支持运行时动态加载/卸载协议扩展。

- **🛠️ 开发者友好**
  - **注解驱动** - 使用 `@RestController`, `@GetMapping`, `@PostMapping`, `@Inject`, `@Repository`, `@Transactional` 等注解简化开发。
  - **Web 框架** - 类似 Spring Boot 的注解驱动 Web 开发体验。
  - **模块化设计** - 清晰的 **`framework/net-api`**、`core`、`framework/*` 与 **`extensions/*`** 分层；协议与 SPI 定义见 **`com.dtc.api`**（`net-api` 模块）。
  - **完备的监控** - 内置指标收集 (`Metrics`)、健康检查 (`HealthCheck`) 和系统诊断。

## 📁 项目结构

**目标架构**（依赖方向：扩展 → `framework` / `core`；详见 [架构重组设计](docs/ARCHITECTURE_REDESIGN.md)、**`删除模块.md`**（Guice 迁移与已删除模块））：

```
net-framework/                       # 仓库根（Maven 聚合工程）
├── core/                            # 核心：Netty、Disruptor、消息队列、Guice 启动模块、HTTP 路由等
├── framework/
│   ├── net-annotations/             # 统一注解（Web、持久化、配置等）
│   ├── net-api/                     # 协议无关 API / SPI（含 HTTP 派发契约 HttpRequestDispatching 等）
│   ├── net-cluster/                 # 集群与 RPC（cluster-common、cluster-rpc、cluster-raft 等）
│   ├── net-persistent/              # 持久化（Repository、事务、Dialect 等）
│   ├── net-netty-servlet/           # RequestEntity ↔ Servlet API 适配（不依赖 net-web）
│   ├── net-web/                     # Servlet 前端控制器、HandlerMapping/Adapter 等（Guice 装配）
│   └── net-http-mvc/                # 可选：Servlet MVC 与内核路由串联（ModuleProvider；依赖 net-web）
├── extensions/                      # 协议扩展（HTTP、MQTT、WebSocket、TCP、UDP、Custom 等）
└── docs/                            # 架构与流程文档
```

**设计原则**：**`core`** 负责运行时与消息主链，**不**再直接依赖 **`net-web`**；需要注解 Servlet MVC 路径时在 classpath 上加入 **`net-http-mvc`**（参见 **`plan.md`** 阶段 A5）。持久化由 **`net-persistent`** 提供；扩展依赖 **`net-api`** / **`core`** 等已声明的模块。

## 🏗️ 核心架构

### 系统分层

依赖方向为**自上而下**（上层依赖下层，下层不依赖上层）：

```mermaid
graph TD
    User[用户业务代码] --> Extension[扩展层 extensions/*]
    Extension --> Api[net-api 契约与 SPI]
    Extension --> Core[core 运行时与队列]
    Api --> Core
    FrameworkOther[framework: net-persistent / net-web / …] --> Core
    Extension --> FrameworkOther
```

- **核心层（`core`）**：Netty、Disruptor、消息消费与协议 Handler、Guice 组装；**默认** HTTP 派发实现仅走路由（`HttpRequestDispatching` 绑定见 `HttpDispatchModuleProvider`）。
- **持久化（`net-persistent`）**：JDBC、事务、方言等（可被子模块依赖）。
- **Web（`net-web`）**：Servlet 调度与 MVC 相关类型；**可选集成模块 `net-http-mvc`** 将其与 **`core`** HTTP 路由串联。
- **扩展层**：各协议 JAR，依赖 **`net-api`** / **`core`** 等；详见各 `extensions/*-extension/pom.xml`。

### 消息处理流水线

采用了 Reactor + Disruptor 模式，将 IO 线程与业务线程彻底解耦：

1.  **Netty IO Threads**: 负责连接接入、协议编解码 (Codec)。
2.  **Disruptor RingBuffer**: 无锁高性能队列，缓冲并通过内存屏障传递消息。
3.  **Worker Threads**: 消费者从队列获取消息，路由到具体的 `@MessageHandler` 执行业务逻辑。
4.  **统一实体类**: 所有协议使用 RequestEntity 和 ResponseEntity，协议无关。
5.  **统一异常处理**: GlobalExceptionHandler 统一处理所有异常，返回 ResponseEntity。
6.  **统一响应包装**: ResponseWrapperAdvice 自动包装返回值为 ResponseEntity。

## 🚀 快速开始

### 1. 环境要求

- JDK 17+ (推荐 21)
- Maven 3.8+

**Protobuf / gRPC 代码生成**：父 POM 对齐 **`protobuf-java` / `protoc`** 与 **`grpc-*`**（当前 **gRPC 1.74+**、**Protobuf 4.29.x**）。**`protoc-gen-grpc-java`** 在 1.74 起默认不在存根上生成 **`javax.annotation.Generated`**，而使用 **`@io.grpc.stub.annotations.GrpcGenerated`**；本仓库在 **`protobuf-maven-plugin`** 中仍传入 **`@generated=omit`** 以与旧版插件行为一致。**`core` 不再依赖 `javax.annotation-api`**；若业务代码使用 **`jakarta.annotation.PostConstruct`** 等，由 **`jakarta.annotation-api`** 提供。

### 2. 构建项目

```bash
# 克隆项目
git clone <repository-url>
cd network-service-template

# 构建并运行测试
mvn clean install
```

### 3. 运行服务

```bash
# 进入发行包目录
cd distribution/target/network-service-1.0.0

# 启动服务
./bin/start.sh
```

## 🔧 开发指南

### 1. 声明持久化 Repository

框架提供了类似 Spring Data 的 `JdbcRepository`：

```java
// 1. 定义实体
@Table(name = "users")
public class User {
    @Id(keyType = KeyType.AUTO)
    private Long id;
    private String username;
}

// 2. 声明 Repository
@Repository
public class UserRepository extends JdbcRepository<User, Long> {
    @Inject
    public UserRepository(DataSourceProvider provider) { super(provider); }
}

// 3. 使用事务 (支持读写分离)
@Service
public class UserService {
    @Inject UserRepository userRepo;

    @Transactional(readOnly = false) // 自动路由到主库，并在异常时回滚
    public void createUser(User user) {
        userRepo.save(user);
    }

    @DistributedTransactional // 开启分布式全局事务
    public void createGlobalUser(User user) {
        // ...
    }
}
```

### 2. 使用 Web 框架（类似 Spring Boot）

框架提供了注解驱动的 Web 开发体验：

```java
@RestController
@RequestMapping("/api/users")
public class UserController {

    @Inject
    private UserService userService;

    @GetMapping("/{id}")
    public ResponseEntity<User> getUser(@PathVariable Long id) {
        User user = userService.findById(id);
        return ResponseEntity.ok(user);
    }

    @PostMapping
    public ResponseEntity<User> createUser(@RequestBody User user) {
        User saved = userService.save(user);
        return ResponseEntity.ok(saved);
    }
}
```

### 3. 自定义协议扩展

实现一个自定义协议只需三步：

1.  **定义协议**: 实现 `ProtocolExtension` 接口。
2.  **实现协议扩展**: 实现 `ProtocolRequestExtension` 和 `ProtocolResponseExtension` 接口，支持 RequestEntity/ResponseEntity 双向转换。
3.  **编写处理器**: 使用注解标记业务逻辑，支持返回 ResponseEntity。
4.  **注册扩展**: 通过 SPI 或 IoC 容器注册。

**示例**：

```java
// 1. 实现协议扩展
public class CustomRequestExtension implements ProtocolRequestExtension {
    @Override
    public RequestEntity<?> fromProtocolRequest(Object protocolRequest) {
        // 从自定义协议请求创建 RequestEntity
        return RequestEntity.of("CUSTOM", path, headers, body, contentType);
    }

    @Override
    public Object toProtocolRequest(RequestEntity<?> requestEntity) {
        // 将 RequestEntity 转换为自定义协议请求
        return convertToCustomRequest(requestEntity);
    }
}

// 2. 编写处理器（支持返回 ResponseEntity）
@MessageHandler("custom")
public ResponseEntity<Data> handleCustom(RequestEntity<Data> request) {
    // 处理请求，返回 ResponseEntity
    // ResponseWrapperAdvice 会自动处理国际化
    return ResponseEntity.ok(processData(request.getBody()));
}

// 3. 统一异常处理（支持 RequestEntity 参数）
@ControllerAdvice
public class CustomExceptionHandler {
    @ExceptionHandler(CustomException.class)
    public ResponseEntity<ErrorResponse> handleCustom(
            CustomException ex,
            RequestEntity<?> request) {
        // 协议无关的异常处理，支持 RequestEntity 参数
        return ResponseEntity.status(500)
            .businessCode(BusinessCode.INTERNAL_ERROR.getCode())
            .message(BusinessCode.INTERNAL_ERROR.getMessageKey())
            .build();
    }
}
```

## 📊 监控和观测

框架内置了全面的观测指标：

- **JVM 指标**: 内存、GC、线程状态。
- **网络指标**: 连接数、吞吐量、包大小分布。
- **Disruptor 指标**: 队列深度、消费延迟、生产速率。

可以通过 `DiagnosticService` 或暴露的 HTTP 端点获取。

## 🔄 统一处理架构

### 核心设计理念

框架采用**统一处理架构**，所有协议（HTTP、TCP、UDP、WebSocket、MQTT、Custom）都遵循相同的处理流程：

1. **异步消息队列** - 所有协议通过 Disruptor 队列进行异步处理
2. **统一实体类** - RequestEntity 和 ResponseEntity 支持所有协议
3. **统一异常处理** - GlobalExceptionHandler 统一处理所有异常
4. **统一响应包装** - ResponseWrapperAdvice 自动包装为 ResponseEntity
5. **协议扩展机制** - ProtocolExtensionRegistry 支持协议特定扩展

### 处理流程

```
客户端请求 → 协议扩展层 → Disruptor 队列 → 协议处理器 → 业务处理
    ↓                                                              ↓
统一异常处理 ← 异常发生                                   正常返回
    ↓                                                              ↓
统一响应包装 ← ResponseWrapperAdvice ← 返回值
    ↓
协议扩展层转换 → 发送响应
```

详细处理流程请参考：

- [HTTP 请求处理逻辑](docs/HTTP_REQUEST_PROCESSING_LOGIC.md) - 完整的处理流程和统一设计分析
- [TCP 请求处理逻辑](docs/TCP_REQUEST_PROCESSING_LOGIC.md) - TCP 协议处理流程
- [HTTP 处理流程更新](docs/HTTP_PROCESSING_FLOW_UPDATE.md) - HTTP 处理流程更新说明

## 💡 项目现状与设计验证

### 核心功能实现状态

| 设计目标               | 实现状态    | 具体实现分析                                                                                                                     |
| :--------------------- | :---------- | :------------------------------------------------------------------------------------------------------------------------------- |
| **基于 Netty**         | ✅ 已实现   | 核心通信层 (`core/network/netty`) 封装了 Netty，提供了健壮的 NIO 通信基座。                                                      |
| **高性能 (High Perf)** | ✅ 超预期   | 引入 **LMAX Disruptor** (`core/queue/DisruptorQueue`) 作为核心消息总线，实现了 IO 线程与业务线程的无锁解耦，已实现背压处理机制。 |
| **持久化与事务**       | ✅ 已实现   | 实现了多方言 JDBC 封装、**读写分离** (`RoutingDataSource`) 和 **分布式事务** (`GlobalTransactionManager`)。                      |
| **模块化/热插拔**      | ✅ 已实现   | 工程结构清晰；**Guice** 模块化组装 + **SPI**（`ModuleProvider`）扩展。                                                          |
| **多协议支持**         | ✅ 已实现   | 内置 HTTP, TCP, WebSocket, MQTT, UDP 及 Custom 协议支持。                                                                        |
| **Web 框架**           | ✅ 已实现   | 注解驱动的 Web 框架，支持 `@RestController`, `@GetMapping`, `@PostMapping` 等注解。                                              |
| **IoC / 组装**         | ✅ 已迁移   | **Google Guice**（`core/bootstrap/ioc`）；已移除自研 **`net-beans` / `net-context` / `net-aop`** 等（见 **`删除模块.md`**）。        |
| **异常处理**           | ✅ 已实现   | ✅ 已实现 `@ControllerAdvice` 和 `@ExceptionHandler`，协议无关的统一异常处理。                                                   |
| **数据验证**           | ✅ 已实现   | ✅ Bean Validation 已完整集成，支持 `@Valid` 和所有验证注解。                                                                    |
| **AOP 支持**           | ⚠️ 演进中  | 事务/校验/包装等多以 **AOP Alliance `MethodInterceptor` + Guice** 实现；**AspectJ 风格注解栈**与仓库实际能力请以代码与测试为准。 |
| **关系映射**           | ✅ 已实现   | ✅ @OneToOne、@OneToMany、@ManyToOne、@ManyToMany 已实现，支持外键和中间表关联。                                                 |
| **统一实体**           | ✅ 已实现   | ✅ RequestEntity 和 ResponseEntity 已实现，协议无关，支持所有协议扩展。                                                          |
| **国际化**             | ⚠️ 部分实现 | 已有 `MessageSource` 接口和实现，但需要完善 Web 层集成。                                                                         |

### 最新改进

- ✅ **UDP 支持** - 完整实现 UDP 协议扩展
- ✅ **Web 框架注解驱动** - 实现 `@RestController`, `@GetMapping`, `@PostMapping` 等注解
- ✅ **Disruptor 背压处理** - 实现超时、拒绝策略、监控指标
- ✅ **分布式事务检测** - 实现 RPC 调用上下文检测机制
- ✅ **AOP 注解支持** - 实现完整的 AspectJ 风格 AOP 注解（@Aspect、@Before、@Around 等）
- ✅ **关系映射注解** - 实现 @OneToOne、@OneToMany、@ManyToOne、@ManyToMany，支持外键和中间表关联
- ✅ **统一实体类** - 实现协议无关的 RequestEntity 和 ResponseEntity，支持所有协议扩展
- ✅ **统一异常处理** - 实现协议无关的 GlobalExceptionHandler，支持 @ControllerAdvice
- ✅ **统一响应包装** - 实现 ResponseWrapperAdvice，自动包装为 ResponseEntity
- ✅ **AOP 代理修复** - 修复 ByteBuddy 代理初始化问题
- ✅ **Guice 迁移** - 自研 IoC/AOP 模块已移除，启动路径统一为 **Guice** + **`GuiceApplicationContext` 门面**（见 **`删除模块.md`**）
- ✅ **HTTP 与 net-web 解耦** - **`HttpRequestDispatching`**（`net-api`）+ **`net-netty-servlet`** + 可选 **`net-http-mvc`**

### 已知限制

- ⚠️ **文件上传** - 暂不支持 `multipart/form-data` 和 `MultipartFile`
- ⚠️ **视图模板** - 暂不支持视图模板引擎（Thymeleaf、FreeMarker 等）
- ⚠️ **测试框架** - 暂缺少类似 Spring Boot Test 的测试支持
- ⚠️ **安全框架** - 暂未集成认证授权框架
- ⚠️ **缓存抽象** - 暂未提供缓存抽象层

## 📊 功能完整性概览

### 核心功能实现状态

| 功能模块       | 完成度 | 状态说明                                                                                                  |
| -------------- | ------ | --------------------------------------------------------------------------------------------------------- |
| **Web 框架**   | 90%    | ✅ 注解驱动、全局异常处理、数据验证等主要在 **`core` + `net-web`** 路径；缺少文件上传和视图模板；**Servlet MVC 串联**见可选模块 **`net-http-mvc`** |
| **IoC / 组装** | —      | ✅ **Guice** 为主；**`ApplicationContext`** 为薄门面（`GuiceApplicationContext`）；扩展与扫描逐步 **`Injector`** 化（见 **`plan.md`**） |
| **AOP 支持**   | —      | ⚠️ **Guice 拦截器 + AOP Alliance** 与校验/事务等已接；**AspectJ 全注解栈**以仓库实际代码为准                                                |
| **持久化**     | 85%    | ✅ 多方言支持、读写分离、分布式事务已实现，关系映射注解已实现（支持外键和中间表关联）                     |
| **关系映射**   | 90%    | ✅ @OneToOne、@OneToMany、@ManyToOne、@ManyToMany 已实现，支持 `useForeignKey` 属性（默认使用中间表关联） |
| **异常处理**   | 95%    | ✅ 全局异常处理已实现（@ControllerAdvice、@ExceptionHandler），协议无关的统一异常处理器已实现             |
| **数据验证**   | 90%    | ✅ Bean Validation 已完整集成，支持 @Valid 和所有验证注解                                                 |
| **统一实体**   | 90%    | ✅ RequestEntity 和 ResponseEntity 已实现，HTTP 扩展已完成，其他协议扩展待实现                            |
| **响应包装**   | 95%    | ✅ ResponseWrapperAdvice 已实现，自动包装为 ResponseEntity 格式                                           |
| **多协议支持** | 85%    | ✅ HTTP、TCP、WebSocket、MQTT、UDP 已实现，协议扩展机制已实现                                             |
| **配置管理**   | 80%    | ✅ 配置绑定、多环境、YAML 已实现，缺少配置中心集成                                                        |
| **分布式事务** | 70%    | ⚠️ 基础功能已实现，RPC 检测已实现，需要完善 2PC 或 Saga 模式                                              |

### 与 Spring Framework 对比

| 功能模块       | Spring Framework | Network Service Template | 差距     |
| -------------- | ---------------- | ------------------------ | -------- |
| **IoC 容器**   | ⭐⭐⭐⭐⭐       | ⭐⭐⭐⭐（Guice）        | 小       |
| **AOP**        | ⭐⭐⭐⭐⭐       | ⭐⭐⭐（Guice 拦截器）   | 中       |
| **Web MVC**    | ⭐⭐⭐⭐⭐       | ⭐⭐⭐⭐                 | 中等     |
| **数据验证**   | ⭐⭐⭐⭐⭐       | ⭐⭐⭐⭐⭐               | **无**   |
| **异常处理**   | ⭐⭐⭐⭐⭐       | ⭐⭐⭐⭐⭐               | **无**   |
| **关系映射**   | ⭐⭐⭐⭐⭐       | ⭐⭐⭐⭐                 | 小       |
| **多协议支持** | ⭐⭐⭐           | ⭐⭐⭐⭐⭐               | **优势** |
| **性能**       | ⭐⭐⭐⭐         | ⭐⭐⭐⭐⭐               | **优势** |

### 已实现的核心特性

1. ⚠️ **AOP** - 以 **Guice + AOP Alliance** 为事实路径；AspectJ 风格注解能力请对照源码与测试
2. ✅ **关系映射注解** - @OneToOne、@OneToMany、@ManyToOne、@ManyToMany，支持外键和中间表关联（`useForeignKey` 属性）
3. ✅ **统一实体类** - 协议无关的 RequestEntity 和 ResponseEntity，支持所有协议扩展
4. ✅ **统一异常处理** - 协议无关的 GlobalExceptionHandler，支持 @ControllerAdvice 和 @ExceptionHandler
5. ✅ **统一响应包装** - ResponseWrapperAdvice 自动包装为 ResponseEntity
6. ✅ **Web 框架注解驱动** - @RestController、@GetMapping、@PostMapping 等完整支持
7. ✅ **数据验证集成** - Bean Validation 完整集成，支持 @Valid 和所有验证注解
8. ✅ **Guice 组装** - **`core/bootstrap/ioc`** 模块化 + **`ModuleProvider`** SPI；门面 **`ApplicationContext`**
9. ✅ **多协议支持** - HTTP、WebSocket、TCP、UDP、MQTT 统一支持
10. ✅ **高性能架构** - 基于 Disruptor 和 Netty 的高性能设计

### 待完善的功能

1. ⚠️ **文件上传支持** - 需要实现 multipart/form-data 解析
2. ⚠️ **视图模板引擎** - 需要支持 Thymeleaf、FreeMarker 等
3. ⚠️ **测试框架集成** - 需要类似 Spring Boot Test 的测试支持
4. ⚠️ **分布式事务增强** - 需要实现 2PC 或 Saga 模式
5. ⚠️ **协议扩展能力** - 各协议扩展目录已存在，能力与测试覆盖仍不均衡（以 **`extensions/*`** 与文档为准）
6. ⚠️ **安全框架** - 需要集成认证授权框架
7. ⚠️ **缓存抽象** - 需要提供缓存抽象层

## 🔄 请求处理流程

### 统一处理架构

所有协议（HTTP、TCP、UDP、WebSocket、MQTT、Custom）均采用相同的异步消息队列架构：

```
客户端请求
  ↓
协议扩展层 (Extension Layer)
  ├─ 接收消息（Netty Channel）
  ├─ 创建 NetworkMessageEvent
  └─ 发布到 Disruptor 队列
  ↓
NetworkMessageQueue (Disruptor RingBuffer)
  ├─ 高性能异步队列
  ├─ 支持背压处理
  └─ 支持超时机制
  ↓
NetworkMessageConsumer (队列消费者)
  ├─ 根据 protocolType 分发
  └─ 支持重试机制
  ↓
协议处理器层 (Handler Layer)
  ├─ 转换为协议特定请求对象
  ├─ 可选：转换为 RequestEntity（统一实体类）
  └─ 执行业务逻辑
  ↓
业务处理层 (Business Layer)
  ├─ 控制器方法执行
  ├─ 可能返回 ResponseEntity（统一实体类）
  ├─ 可能返回普通对象（自动包装为 ResponseEntity）
  └─ 可能抛出异常（统一异常处理）
  ↓
统一响应包装 (ResponseWrapperAdvice)
  ├─ 自动包装为 ResponseEntity
  └─ 处理国际化
  ↓
统一异常处理 (GlobalExceptionHandler)
  ├─ 捕获异常
  ├─ 转换为 ApiException
  ├─ 国际化处理
  └─ 构建 ResponseEntity
  ↓
协议扩展层 (ProtocolResponseExtension)
  ├─ 将 ResponseEntity 转换为协议特定格式
  └─ 序列化处理（JSON/二进制等）
  ↓
响应发送到客户端
```

### 关键特性

1. **统一实体类**：

   - `RequestEntity<T>` - 协议无关的通用请求实体
   - `ResponseEntity<T>` - 协议无关的通用响应实体，支持业务字段（businessCode、message、errors）

2. **统一异常处理**：

   - `GlobalExceptionHandler` - 协议无关的统一异常处理器
   - 支持 `@ControllerAdvice` 和 `@ExceptionHandler` 注解
   - 统一返回 `ResponseEntity<ApiResponse<T>>` 格式

3. **统一响应包装**：

   - `ResponseWrapperAdvice` - 自动包装返回值为 `ResponseEntity`
   - 支持国际化处理
   - 协议无关，支持所有协议

4. **协议扩展机制**：
   - `ProtocolRequestExtension` - 协议请求扩展接口
   - `ProtocolResponseExtension` - 协议响应扩展接口
   - `ProtocolExtensionRegistry` - 协议扩展注册表

详细处理流程请参考：

- [HTTP 请求处理逻辑](docs/HTTP_REQUEST_PROCESSING_LOGIC.md) - HTTP 协议详细处理流程
- [TCP 请求处理逻辑](docs/TCP_REQUEST_PROCESSING_LOGIC.md) - TCP 协议详细处理流程
- [HTTP 处理流程更新](docs/HTTP_PROCESSING_FLOW_UPDATE.md) - HTTP 处理流程更新说明

## 📚 相关文档

- [**删除模块.md**](删除模块.md) - 已移除的自研 IoC/AOP **Maven 模块**（删除线标注）、Guice 迁移清单与 **`framework` 当前模块**说明
- [**plan.md**](plan.md) - Guice 迁移后续阶段计划（含阶段 A 完成状态）
- [架构重组设计](docs/ARCHITECTURE_REDESIGN.md) - 基于 README 核心理念的架构与模块重新规划（分层、依赖、迁移步骤）
- [编译期 Bean 生成设计](docs/COMPILE_TIME_BEAN_GENERATION.md) - 编译期生成 BeanDefinition 或工厂类、实现 Micronaut 风格零反射 IoC 的设计与最佳实践
- [DSL 表达式引擎设计](docs/DSL_EXPRESSION_DESIGN.md) - @Value("#{...}") 受限 DSL、编译期验证与代码生成、与实现对照
- [设计分析报告](docs/DESIGN_ANALYSIS_REPORT.md) - 项目设计和功能完整性分析
- [问题清单](docs/DESIGN_ANALYSIS_ISSUES.md) - 已发现的问题和修复状态
- [Spring Framework 对比](docs/Network%20Service%20Template%20vs%20Spring%20Framework%20对比分析报告.md) - 与 Spring Framework 的详细对比
- [HTTP 请求处理逻辑](docs/HTTP_REQUEST_PROCESSING_LOGIC.md) - HTTP 协议详细处理流程和统一设计
- [TCP 请求处理逻辑](docs/TCP_REQUEST_PROCESSING_LOGIC.md) - TCP 协议详细处理流程
- [HTTP 处理流程更新](docs/HTTP_PROCESSING_FLOW_UPDATE.md) - HTTP 处理流程更新说明
- [注解清单](docs/ANNOTATION_INVENTORY.md) - 所有注解的定义和使用状态（50 个注解，45 个已实现）
- [关系映射分析](docs/RELATIONSHIP_MAPPING_ANALYSIS.md) - 关系映射注解分析和实现状态
- [关系映射关联方式](docs/RELATIONSHIP_MAPPING_ASSOCIATION_TYPES.md) - 外键关联和中间表关联说明
- [AOP 注解使用指南](docs/AOP_ANNOTATION_USAGE.md) - AOP 注解使用指南
- [IoC 容器实现](docs/NETWORK_CONTAINER_IMPLEMENTATION.md) - IoC 容器设计文档
- [Web 框架使用示例](docs/WEB_FRAMEWORK_USAGE_EXAMPLE.md) - Web 框架使用指南
