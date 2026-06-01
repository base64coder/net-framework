# Network Service Template

基于 Netty 和 LMAX Disruptor 的高性能、模块化网络服务框架模板。它支持网络协议的热插拔扩展，旨在为开发者提供一个低延迟、高吞吐、易扩展的下一代**长连接网关**基座。业务持久化建议由独立服务承担（如 MyBatis-Flex），本仓库不再内置 ORM / 事务栈。

> **game-gateway 分支**：本仓库已移除 HTTP/Servlet 垂直栈（`http-extension`、`net-web`、`net-http-mvc`、`net-netty-servlet` 及 `core/network/http`）。默认构建为**游戏网关**：TCP / WebSocket / MQTT / UDP / Custom。Account/Admin REST 建议独立 HTTP 服务（见 [项目改造计划.md](项目改造计划.md)、[棋牌游戏后端架构设计.md](棋牌游戏后端架构设计.md)）。

## 🚀 项目特性

- **⚡ 极致性能**

  - **Netty 驱动** - 基于 Netty 4.x 的异步非阻塞 IO 模型。
  - **Disruptor 核心** - 引入 [LMAX Disruptor](https://lmax-exchange.github.io/disruptor/) 无锁环形队列作为核心消息总线，实现纳秒级消息分发。
  - **零拷贝** - 优化的缓冲区管理和高效的 Protobuf 序列化支持。

- **🏗️ Guice 与模块化边界**
            
  - **依赖注入** - 使用 **Google Guice** 组装 `core` 与各框架模块；支持 `jakarta.inject`、SPI（`ModuleProvider` / `com.google.inject.Module`）扩展。
  - **显式处理链** - 响应包装与异常转换在协议 Handler 内直接调用 `ResponseEnvelopeSupport` / `NetworkMessageExceptionSupport`，**不使用 Guice AOP 拦截**。
  - **协议无关实体** - `RequestEntity` / `ResponseEntity`、`GlobalExceptionHandler`、JSON 信封供 TCP/WebSocket 等共用。

- **🌐 全栈协议支持**

  - **多协议接入** - 内置 WebSocket、TCP、MQTT、UDP、Custom 支持（HTTP REST 栈已自 game-gateway 分支移除）。
  - **热插拔扩展** - 协议层采用 SPI 设计，支持运行时动态加载/卸载协议扩展。

- **🛠️ 开发者友好**
  - **注解驱动** - 使用 `@TcpHandler`、`@Inject`、`@Repository`（IoC 标记）等注解；组件扫描与 Guice 组装见 `core/bootstrap/ioc`。
  - **模块化设计** - 清晰的 **`framework/net-api`**、`core`、`framework/*` 与 **`extensions/*`** 分层。
  - **完备的监控** - 内置指标收集 (`Metrics`)、健康检查 (`HealthCheck`) 和系统诊断。

## 📁 项目结构

**目标架构**（依赖方向：扩展 → `framework` / `core`；详见 [架构重组设计](docs/ARCHITECTURE_REDESIGN.md)、**`删除模块.md`**（Guice 迁移与已删除模块））：

```
net-framework/                       # 仓库根（Maven 聚合工程）
├── core/                            # 核心：Netty、Disruptor、消息队列、Guice、协议 Handler
├── framework/
│   ├── net-annotations/             # 统一注解（配置、协议 Handler 等）
│   ├── net-api/                     # 协议无关 API / SPI（ProtocolExtension 等）
│   └── net-cluster/                 # 集群与 RPC
├── extensions/                      # TCP、MQTT、WebSocket、UDP、Custom 协议扩展
└── docs/                            # 架构与流程文档
```

**设计原则**：**`core`** 负责运行时与消息主链；扩展依赖 **`net-api`** / **`core`**；业务库访问在网关进程外独立实现。

## 🏗️ 核心架构

### 系统分层

依赖方向为**自上而下**（上层依赖下层，下层不依赖上层）：

```mermaid
graph TD
    User[用户业务代码] --> Extension[扩展层 extensions/*]
    Extension --> Api[net-api 契约与 SPI]
    Extension --> Core[core 运行时与队列]
    Api --> Core
    FrameworkOther[framework: net-cluster / …] --> Core
    Extension --> FrameworkOther
```

- **核心层（`core`）**：Netty、Disruptor、消息消费与协议 Handler、Guice 组装。
- **扩展层**：各协议 JAR，依赖 **`net-api`** / **`core`** 等；详见各 `extensions/*-extension/pom.xml`。

### 消息处理流水线

采用了 Reactor + Disruptor 模式，将 IO 线程与业务线程彻底解耦：

1.  **Netty IO Threads**: 负责连接接入、协议编解码 (Codec)。
2.  **Disruptor RingBuffer**: 无锁高性能队列，缓冲并通过内存屏障传递消息。
3.  **Worker Threads**: 消费者从队列获取消息，路由到具体的 `@MessageHandler` 执行业务逻辑。
4.  **统一实体类**: 所有协议使用 RequestEntity 和 ResponseEntity，协议无关。
5.  **统一异常处理**: GlobalExceptionHandler 统一处理所有异常，返回 ResponseEntity。
6.  **统一响应包装**: `ResponseEnvelopeSupport` 在协议 Handler 内显式收尾返回值。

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

### 1. 协议 Handler（TCP 示例）

```java
@TcpHandler("login")
public ResponseEntity<String> login(ChannelHandlerContext ctx, String payload) {
    // 解析 payload，执行业务…
    return ResponseEntity.ok("{\"ok\":true}");
}
```

更多协议见 [TCP 请求处理逻辑](TCP_REQUEST_PROCESSING_LOGIC.md) 与各 `extensions/*-extension`。

### 2. 配置（仅 YAML）

- **应用配置**：`application.yml` 或 `application.yaml`（classpath 与 `conf/` 目录）；Profile 变体 `application-{profile}.yml` / `.yaml` 后加载覆盖。
- **扩展描述**：各扩展目录下的 `extension.yml` / `extension.yaml`（不再使用 `extension.xml`）。
- **敏感项**：在 YAML 中写 `{enc-aes}…` / `{enc-rsa}…`，由 `dtc.config.app-key`、`dtc.config.app-public-key` 解密后注入。
- **热刷新**：调用 `ConfigurationService.reloadConfiguration()`；带 `@RefreshScope` 的 `@ConfigurationProperties` Bean 会重新绑定到内存单例。

```yaml
dtc:
  config:
    app-key: ${APP_KEY}
    app-public-key: ${APP_PUBLIC_KEY}
  services:
    tcp:
      port: 9999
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
    // 处理请求，返回 ResponseEntity（i18n 由 ResponseEnvelopeSupport 处理）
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

可以通过 `DiagnosticService` 或自定义监控扩展获取。

## 🔄 统一处理架构

### 核心设计理念

框架采用**统一处理架构**，长连接协议（TCP、UDP、WebSocket、MQTT、Custom）遵循相同的 Disruptor 异步处理流程：

1. **异步消息队列** - 所有协议通过 Disruptor 队列进行异步处理
2. **统一实体类** - RequestEntity 和 ResponseEntity 支持所有协议
3. **统一异常处理** - GlobalExceptionHandler 统一处理所有异常
4. **统一响应包装** - `ResponseEnvelopeSupport` 在协议 Handler 内显式包装为 ResponseEntity
5. **协议扩展机制** - ProtocolExtensionRegistry 支持协议特定扩展

### 处理流程

```
客户端请求 → 协议扩展层 → Disruptor 队列 → 协议处理器 → 业务处理
    ↓                                                              ↓
统一异常处理 ← 异常发生                                   正常返回
    ↓                                                              ↓
统一响应包装 ← ResponseEnvelopeSupport ← 返回值
    ↓
协议扩展层转换 → 发送响应
```

详细处理流程请参考 [TCP 请求处理逻辑](TCP_REQUEST_PROCESSING_LOGIC.md)。

## 💡 项目现状与设计验证

### 核心功能实现状态

| 设计目标               | 实现状态    | 具体实现分析                                                                                                                     |
| :--------------------- | :---------- | :------------------------------------------------------------------------------------------------------------------------------- |
| **基于 Netty**         | ✅ 已实现   | 核心通信层 (`core/network/netty`) 封装了 Netty，提供了健壮的 NIO 通信基座。                                                      |
| **高性能 (High Perf)** | ✅ 超预期   | 引入 **LMAX Disruptor** (`core/queue/DisruptorQueue`) 作为核心消息总线，实现了 IO 线程与业务线程的无锁解耦，已实现背压处理机制。 |
| **持久化与事务**       | ❌ 已移除   | 自研 `JdbcRepository`、读写分离、分布式事务已删除；业务库请用独立服务（如 MyBatis-Flex） |
| **模块化/热插拔**      | ✅ 已实现   | 工程结构清晰；**Guice** 模块化组装 + **SPI**（`ModuleProvider`）扩展。                                                          |
| **多协议支持**         | ✅ 已实现   | TCP、WebSocket、MQTT、UDP、Custom（HTTP REST 栈已移除）。                                                                        |
| **网关 Handler**       | ✅ 演进中  | `@TcpHandler` 等注解路由；opcode/Protobuf 路由见 [项目改造计划.md](项目改造计划.md) G1。                                              |
| **IoC / 组装**         | ✅ 已迁移   | **Google Guice**（`core/bootstrap/ioc`）；已移除自研 **`net-beans` / `net-context` / `net-aop`** 等（见 **`删除模块.md`**）。        |
| **异常处理**           | ✅ 已实现   | ✅ 已实现 `@ControllerAdvice` 和 `@ExceptionHandler`，协议无关的统一异常处理。                                                   |
| **数据验证**           | ✅ 已实现   | ✅ Bean Validation 已完整集成，支持 `@Valid` 和所有验证注解。                                                                    |
| **AOP 支持**           | ❌ 已移除   | Guice `bindInterceptor` / AOP Alliance 切面已删除；网关采用显式调用链 |
| **关系映射**           | ❌ 已移除   | 自研 `@OneToOne` / `@ManyToMany` 等 ORM 注解已删除 |
| **统一实体**           | ✅ 已实现   | ✅ RequestEntity 和 ResponseEntity 已实现，协议无关，支持所有协议扩展。                                                          |
| **国际化**             | ⚠️ 部分实现 | 已有 `MessageSource` 接口和实现，但需要完善 Web 层集成。                                                                         |

### 最新改进

- ✅ **UDP 支持** - 完整实现 UDP 协议扩展
- ✅ **Guice 迁移** - 自研 IoC/AOP 模块已移除，启动路径统一为 **Guice** + **`GuiceApplicationContext` 门面**（见 **`删除模块.md`**）
- ✅ **game-gateway** - 移除 HTTP/Servlet 垂直栈，默认长连接网关（见 [项目改造计划.md](项目改造计划.md) §2.5）
- ✅ **移除 Guice AOP** - 删除 `ValidationModule`、`ResponseWrapperAdvice` 等 aopalliance 切面；热路径零代理开销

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
| **网关 / Handler** | —      | ✅ TCP 帧与 `@TcpHandler`；G1 opcode 路由待做（见 **项目改造计划**） |
| **IoC / 组装** | —      | ✅ **Guice** 为主；**`ApplicationContext`** 为薄门面（`GuiceApplicationContext`）；扩展与扫描逐步 **`Injector`** 化（见 **`plan.md`**） |
| **AOP 支持**   | —      | ❌ 已移除；响应/异常在 Handler 内显式调用 `ResponseEnvelopeSupport` 等 |
| **持久化**     | —      | ❌ 已移除；业务库由独立服务承担 |
| **关系映射**   | —      | ❌ 已随自研 ORM 一并移除 |
| **异常处理**   | 95%    | ✅ 全局异常处理已实现（@ControllerAdvice、@ExceptionHandler），协议无关的统一异常处理器已实现             |
| **数据验证**   | 90%    | ✅ Bean Validation 已完整集成，支持 @Valid 和所有验证注解                                                 |
| **统一实体**   | 90%    | ✅ RequestEntity 和 ResponseEntity 已实现，TCP 等协议已落地                            |
| **响应包装**   | 95%    | ✅ ResponseEnvelopeSupport / GlobalExceptionHandler JSON 信封                           |
| **多协议支持** | 85%    | ✅ TCP、WebSocket、MQTT、UDP、Custom；HTTP REST 已移除                                             |
| **配置管理**   | 80%    | ✅ 配置绑定、多环境、YAML 已实现，缺少配置中心集成                                                        |
| **分布式事务** | —      | ❌ 已移除 |

### 与 Spring Framework 对比

| 功能模块       | Spring Framework | Network Service Template | 差距     |
| -------------- | ---------------- | ------------------------ | -------- |
| **IoC 容器**   | ⭐⭐⭐⭐⭐       | ⭐⭐⭐⭐（Guice）        | 小       |
| **AOP**        | ⭐⭐⭐⭐⭐       | —（已移除）              | —        |
| **Web MVC**    | ⭐⭐⭐⭐⭐       | ⭐⭐⭐⭐                 | 中等     |
| **数据验证**   | ⭐⭐⭐⭐⭐       | ⭐⭐⭐⭐⭐               | **无**   |
| **异常处理**   | ⭐⭐⭐⭐⭐       | ⭐⭐⭐⭐⭐               | **无**   |
| **关系映射**   | ⭐⭐⭐⭐⭐       | ⭐⭐⭐⭐                 | 小       |
| **多协议支持** | ⭐⭐⭐           | ⭐⭐⭐⭐⭐               | **优势** |
| **性能**       | ⭐⭐⭐⭐         | ⭐⭐⭐⭐⭐               | **优势** |

### 已实现的核心特性

1. ✅ **统一实体类** - 协议无关的 RequestEntity 和 ResponseEntity，支持所有协议扩展
2. ✅ **统一异常处理** - 协议无关的 GlobalExceptionHandler，支持 @ControllerAdvice 和 @ExceptionHandler
3. ✅ **统一响应包装** - `ResponseEnvelopeSupport` 在协议 Handler 内显式包装为 ResponseEntity
4. ✅ **协议 Handler** - `@TcpHandler` 等注解驱动路由
5. ✅ **数据验证** - `GlobalExceptionHandler` 映射 `ConstraintViolationException`；业务 Handler 可手动校验
6. ✅ **Guice 组装** - **`core/bootstrap/ioc`** 模块化 + **`ModuleProvider`** SPI；门面 **`ApplicationContext`**
7. ✅ **多协议支持** - WebSocket、TCP、UDP、MQTT、Custom
8. ✅ **高性能架构** - 基于 Disruptor 和 Netty 的高性能设计

### 待完善的功能

1. ⚠️ **文件上传支持** - 需要实现 multipart/form-data 解析
2. ⚠️ **视图模板引擎** - 需要支持 Thymeleaf、FreeMarker 等
3. ⚠️ **测试框架集成** - 需要类似 Spring Boot Test 的测试支持
4. ⚠️ **协议扩展能力** - 各协议扩展目录已存在，能力与测试覆盖仍不均衡（以 **`extensions/*`** 与文档为准）
6. ⚠️ **安全框架** - 需要集成认证授权框架
7. ⚠️ **缓存抽象** - 需要提供缓存抽象层

## 🔄 请求处理流程

### 统一处理架构

所有长连接协议（TCP、UDP、WebSocket、MQTT、Custom）均采用相同的异步消息队列架构：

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
统一响应包装 (ResponseEnvelopeSupport)
  ├─ 在 TcpMessageHandler 等协议 Handler 内显式调用 finalize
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

   - `ResponseEnvelopeSupport` - 在协议 Handler 内显式包装返回值为 `ResponseEntity`
   - 支持国际化处理
   - 协议无关，TCP/WebSocket 等均已落地

4. **协议扩展机制**：
   - `ProtocolRequestExtension` - 协议请求扩展接口
   - `ProtocolResponseExtension` - 协议响应扩展接口
   - `ProtocolExtensionRegistry` - 协议扩展注册表

详细处理流程请参考：

详细处理流程请参考 [TCP 请求处理逻辑](TCP_REQUEST_PROCESSING_LOGIC.md)。

