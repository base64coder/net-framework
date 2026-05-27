# HTTP Filter 与 AOP 实现说明

> 本文档基于 `net-framework` 源码梳理，用于回顾 HTTP 请求链上的 **Filter**、**Middleware**、**HandlerInterceptor** 与 **Guice AOP** 的分工与现状。  
> **最后更新**：2026-05-28

## 1. 总体调用链

HTTP 采用 **Netty IO → Disruptor 队列 → 业务线程** 异步架构，业务侧入口为 `HttpMessageHandler`。

```mermaid
sequenceDiagram
    participant Netty as Netty IO
    participant Queue as Disruptor Queue
    participant Consumer as NetworkMessageConsumer
    participant HMH as HttpMessageHandler
    participant Dispatch as HttpRequestDispatching
    participant HRH as HttpRequestHandler
    participant Route as WebControllerScanner 路由

    Netty->>Queue: FullHttpRequest 入队
    Queue->>Consumer: consume(event)
    Consumer->>HMH: handleMessage (protocol=HTTP)
    HMH->>HMH: FullHttpRequest → RequestEntity
    HMH->>Dispatch: dispatch(request)
    Dispatch->>HRH: handleRequest (默认 CoreRouting)
    HRH->>HRH: Filter 链
    HRH->>HRH: Middleware → 路由 → HandlerInterceptor
    HRH->>Route: HttpRouteHandler.handle
    Route-->>HRH: ResponseEntity
    HRH-->>HMH: finalize 信封
    HMH->>Netty: ResponseEntity → FullHttpResponse
```

### 1.1 关键类与路径

| 阶段 | 类 | 路径 |
|------|-----|------|
| 协议转换 | `HttpMessageHandler` | `core/.../messaging/handler/HttpMessageHandler.java` |
| 派发契约 | `HttpRequestDispatching` | `framework/net-api`（SPI） |
| 默认派发 | `CoreRoutingHttpRequestDispatching` | `core/.../network/http/CoreRoutingHttpRequestDispatching.java` |
| 请求编排 | `HttpRequestHandler` | `core/.../network/http/HttpRequestHandler.java` |
| 路由注册 | `WebControllerScanner` | `core/.../web/WebControllerScanner.java` |
| 响应收尾 | `ResponseEnvelopeSupport` | `core/.../network/response/ResponseEnvelopeSupport.java` |

### 1.2 可选：Servlet MVC 路径

若 classpath 包含 **`net-http-mvc`**，可将 `HttpRequestDispatching` 绑定为 `ServletMvcUnifiedHttpRequestDispatching`：

1. 先走 `framework/net-web` 的 `DispatcherServlet`
2. 若返回 **404** 或异常，再回落到内核 `HttpRequestHandler`

与默认内核路由是**并行存在的另一套 Web 栈**，其 `HandlerInterceptor` 来自 `net-web`，与 `core` 的 `HandlerInterceptorRegistry` 不是同一套类型。

---

## 2. 请求链上的四层横切机制

在 `HttpRequestHandler` 中，横切逻辑按**由外到内**大致分为四层（后三层在 `processRequestInternal` 内）：

```
请求进入 handleRequest
│
├─ [1] Filter 链              Servlet 风格，FilterRegistry + DefaultFilterChain
├─ [2] HttpMiddleware         CORS / Auth / 限流等（HttpExtension 注册）
├─ [3] HandlerInterceptor     MVC 风格 preHandle / postHandle / afterCompletion
├─ [4] HttpRouteHandler       路由命中后的 Controller 调用（WebControllerScanner）
│    ├─ 显式 Bean Validation（web.validation.ValidationInterceptor）
│    ├─ Method.invoke(Controller)
│    └─ handleReturnValue 响应包装
│
└─ ResponseEnvelopeSupport.finalize  统一 JSON 信封（HTTP 层最外层也会调用一次）
```

### 2.1 对比表

| 机制 | 接口 / 类 | 注册方式 | 执行位置 | 当前状态 |
|------|-----------|----------|----------|----------|
| **Filter** | `com.dtc.core.web.filter.Filter` | `FilterRegistry.registerFilter()` | `HttpRequestHandler.handleRequest` 最外层 | 基础设施已就绪；仓库内**无内置 Filter 实现**，也未见启动时自动注册 |
| **Middleware** | `HttpMiddleware` | `HttpMiddlewareManager.addMiddleware()` | `processRequestInternal` 路由前后 | **已使用**：`HttpExtension` 注册 CORS、Logging、Auth、RateLimit |
| **HandlerInterceptor** | `com.dtc.core.web.interceptor.HandlerInterceptor` | `HandlerInterceptorRegistry.addInterceptor()` | 路由匹配后、Handler 调用前后 | 注册表已实现；**对 @RestController 路由基本未生效**（见 §2.3） |
| **Guice AOP** | `org.aopalliance.intercept.MethodInterceptor` | `bindInterceptor`（各 Module） | Guice 管理的 Bean 方法调用 | 事务、全局校验等；Controller 另有显式逻辑（见 §3） |

---

## 3. Filter 实现

### 3.1 设计模型（类 Servlet Filter 链）

- **`Filter`**：`boolean doFilter(request, response, chain)`，返回 `false` 则中断链。
- **`FilterChain`**：`void doFilter(request, response)`，推进下一个 Filter 或终点。
- **`DefaultFilterChain`**：维护 `currentIndex`，递归调用 Filter，全部执行完后调用 `targetChain`。
- **`FilterRegistry`**：`CopyOnWriteArrayList` 存储 Filter，按 `getOrder()` 排序后执行。

`DefaultFilterChain` 核心逻辑：

```java
// core/.../web/filter/DefaultFilterChain.java
if (currentIndex < filters.size()) {
    Filter filter = filters.get(currentIndex++);
    boolean continueChain = filter.doFilter(request, response, this);
    if (!continueChain) return;
} else {
    targetChain.doFilter(request, response);  // 进入 processRequestInternal
}
```

### 3.2 挂载点

`HttpRequestHandler.handleRequest` 在业务处理外包一层 Filter：

```java
FilterChain targetChain = (req, resp) -> {
    finalResponse[0] = processRequestInternal(req);
};
filterRegistry.doFilter(request, finalResponse[0], targetChain);
```

### 3.3 如何扩展

1. 实现 `Filter` 接口（实现 `getOrder()` 控制顺序）。
2. 在启动阶段获取 `FilterRegistry`（Guice 单例，见 `QueueModule`）并调用 `registerFilter(filter)`。

**注意**：当前代码库中未发现 `registerFilter` 的调用方，Filter 需业务或扩展自行注册。

---

## 4. HttpMiddleware 实现

### 4.1 接口语义

- **`beforeRequest`**：路由前执行；返回非 `null` 的 `ResponseEntity` 则**短路**，不再走路由。
- **`afterRequest`**：路由后执行；可修改响应。
- **`getPriority()`**：数值越小优先级越高（`HttpMiddlewareManager` 按添加顺序遍历，CORS 等在扩展里设置 priority）。

### 4.2 注册位置

`extensions/http-extension/.../HttpExtension.java` 在 HTTP 扩展初始化时：

- 手动构造 `CorsMiddleware`（依赖 `HttpServiceConfiguration`）
- 从 Guice 加载 `LoggingMiddleware`、`AuthMiddleware`、`RateLimitMiddleware` 等自定义实现

相关类路径：

- `core/.../network/http/middleware/HttpMiddleware.java`
- `core/.../network/http/HttpMiddlewareManager.java`
- `core/.../network/http/middleware/CorsMiddleware.java` 等

### 4.3 与 Filter 的区别

| | Filter | HttpMiddleware |
|---|--------|----------------|
| 链式协议 | 必须调用 `chain.doFilter` 才能继续 | `beforeRequest` 可直接返回响应结束 |
| 典型用途 | 通用 Servlet 风格过滤器 | HTTP 专用：CORS、鉴权、限流 |
| 现状 | 无默认实现 | CORS 等已在 HttpExtension 接入 |

---

## 5. HandlerInterceptor 实现

### 5.1 接口语义（类似 Spring MVC）

- **`preHandle`**：Handler 执行前；返回 `false` 中断。
- **`postHandle`**：Handler 执行后（逆序）。
- **`afterCompletion`**：请求完成回调，含异常（逆序）。

实现类：`HandlerInterceptorRegistry`（`core/.../web/interceptor/`）。

### 5.2 挂载点

在 `HttpRequestHandler.processRequestInternal` 中，路由匹配后、调用 `route.getHandler().handle(request)` 前后触发。

### 5.3 已知限制：对 @RestController 基本不生效

`HandlerInterceptor` 分支判断的是：

```java
handler = route.getHandler();
if (handler instanceof HandlerMethod) { ... }
```

而 `WebControllerScanner` 注册的路由 handler 是 **`HttpRouteHandler` 类型的 lambda**，不是 `HandlerMethod` 实例。因此通过注解扫描注册的 Controller **不会**走 `HandlerInterceptorRegistry`。

若要让拦截器生效，需要改造路由注册（例如在 `HttpRoute` 中同时保存 `HandlerMethod`，或在拦截点从 route 元数据取出）。

---

## 6. AOP 实现（Guice + AOP Alliance）

项目中的「AOP」**不是 AspectJ 织入**。生产代码以 **Guice `bindInterceptor` + `MethodInterceptor`** 为主；测试目录中有 `@Aspect` 示例（`LoggingAspect`），**未接入 HTTP 主路径**。

### 6.1 Guice 全局拦截

| Guice Module | 拦截器 | 匹配规则 |
|--------------|--------|----------|
| `ValidationModule` | `com.dtc.core.validation.ValidationInterceptor` | 几乎所有类的方法；**排除** `CoreRoutingHttpRequestDispatching`、持久化包、`com.dtc.core.network.netty.*` |
| `PersistenceModule` | `SmartTransactionInterceptor` | 带 `@Transactional` 或 `@DistributedTransactional` 的方法或类 |

配置示例：

```java
// ValidationModule
bindInterceptor(VALIDATION_CLASS_MATCHER, Matchers.any(), new ValidationInterceptor());

// PersistenceModule
bindInterceptor(Matchers.any(), TRANSACTIONAL_METHOD, smartInterceptor);
```

对通过 `injector.getInstance(Clazz)` 获取的 `@Service` / `@Repository` 等 Bean，在正常方法调用时会走 Guice 生成的子类，从而触发事务、注解校验等拦截。

### 6.2 Controller 路径：显式横切（非 Guice 链）

`WebControllerScanner.createRouteHandler` 在 lambda 内**直接**完成：

1. **`HandlerMethodArgumentResolverComposite`** 解析参数  
2. **`com.dtc.core.web.validation.ValidationInterceptor`**（Bean Validation + `@Valid`）— 与 Guice 的 `com.dtc.core.validation.ValidationInterceptor` **同名不同类**  
3. **`Method.invoke(bean, args)`** 调用 Controller  
4. **`handleReturnValue`**：包装 `ResponseEntity`、i18n、`ApiResponseConverter`  
5. 异常 → **`ExceptionHandlerResolver`**（`@ControllerAdvice` / `@ExceptionHandler`）

因此 Controller 入口的校验与响应包装是**显式调用**，不依赖 `ResponseWrapperAdvice` 的 Guice 拦截。

### 6.3 ResponseWrapperAdvice 状态

| 项 | 说明 |
|----|------|
| 类 | `core/.../network/advice/ResponseWrapperAdvice.java` |
| 实现 | `MethodInterceptor`（包装返回值、i18n） |
| Guice | `WebModule` 仅 `bind(...).in(Singleton.class)` |
| **未** | `bindInterceptor(..., ResponseWrapperAdvice)` |

**结论**：HTTP 主路径的响应统一包装由 `WebControllerScanner.handleReturnValue` + `ResponseEnvelopeSupport.finalize` 完成，`ResponseWrapperAdvice` 当前**未挂接**到 Guice 拦截链。

### 6.4 异常处理（协议级，非 AOP）

- `GlobalExceptionHandler`：协议无关异常 → `ResponseEntity`
- `ExceptionHandlerResolver`：扫描 `@ControllerAdvice`，在 Controller `invoke` 的 catch 中解析

属于**显式异常解析器**，不是方法拦截器。

### 6.5 Controller 上的 @Transactional 说明

Controller 实例来自 `injector.getInstance(clazz)`（Guice 增强子类）。`WebControllerScanner` 使用 `Method.invoke(enhancedBean, args)`：

- 若 Guice 子类覆盖了该方法，反射调用仍可能触发增强逻辑（与 JVM 分发有关）。
- **更可靠**的做法：将 `@Transactional` 放在 Service 层，通过注入的 Guice Bean 正常调用。

---

## 7. 响应收尾：ResponseEnvelopeSupport

无论内核路由还是异常路径，HTTP 在 `HttpMessageHandler` / `HttpRequestHandler` 外层通常会调用：

```java
responseEnvelopeSupport.finalize(request, response);
```

职责：将 body 转为统一 JSON 信封（`{"code":...}`），并结合 `GlobalExceptionHandler`、`ApiResponseConverter`、i18n。

路径：`core/.../network/response/ResponseEnvelopeSupport.java`。

---

## 8. 源码索引（快速定位）

```
core/src/main/java/com/dtc/core/
├── network/http/
│   ├── HttpRequestHandler.java          # Filter + Middleware + Interceptor 编排
│   ├── HttpRouteManager.java
│   ├── CoreRoutingHttpRequestDispatching.java
│   └── middleware/                      # CORS、Auth 等
├── messaging/handler/HttpMessageHandler.java
├── web/
│   ├── filter/                          # Filter、FilterRegistry、DefaultFilterChain
│   ├── interceptor/                     # HandlerInterceptor、Registry
│   ├── WebControllerScanner.java        # 路由 + 显式校验/包装
│   └── validation/ValidationInterceptor.java  # Controller 专用 BV
├── network/advice/ResponseWrapperAdvice.java  # 未 bindInterceptor
└── bootstrap/ioc/
    ├── ValidationModule.java
    ├── PersistenceModule.java
    ├── WebModule.java
    └── QueueModule.java                 # FilterRegistry 绑定

extensions/http-extension/.../HttpExtension.java   # Middleware 注册、Controller 扫描

framework/net-http-mvc/.../ServletMvcUnifiedHttpRequestDispatching.java  # 可选 MVC
framework/net-web/.../DispatcherServlet.java                             # Servlet 栈
```

---

## 9. 扩展与改造建议

| 需求 | 推荐方式 |
|------|----------|
| 全链路前置/后置（鉴权、日志） | 优先 **HttpMiddleware** 或实现 **Filter** 并 `registerFilter` |
| 仅针对某个 Controller 方法 | 改造 **HandlerInterceptor** 与路由的 `handler` 类型关联，或方法内处理 |
| 事务、Repository 校验 | **Guice** `@Transactional` + `ValidationModule` |
| Controller 参数 `@Valid` | 已由 **web.validation.ValidationInterceptor** 在 `WebControllerScanner` 中调用 |
| 统一响应包装 | 使用 **`handleReturnValue` / `ResponseEnvelopeSupport`**；若要用 `ResponseWrapperAdvice`，需在 Module 中增加 `bindInterceptor` |
| 需要 Spring 式完整 MVC | classpath 加入 **`net-http-mvc`**，走 `DispatcherServlet` |

---

## 10. 相关文档

- [HTTP 请求处理逻辑](HTTP_REQUEST_PROCESSING_LOGIC.md)
- [HTTP 处理流程更新](HTTP_PROCESSING_FLOW_UPDATE.md)
- [README - Guice 与模块化边界](README.md)
