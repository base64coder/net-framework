# HTTP 框架整合方案

## 背景

当前项目中存在两套 HTTP 处理机制：

1. **net-framework/net-web**：基于 Servlet API 的注解驱动框架，类似 Spring MVC

   - 使用 `@RestController`、`@RequestMapping` 等注解
   - 使用 `DispatcherServlet` 进行请求分发
   - 支持 `HandlerMapping`、`HandlerAdapter`、`HandlerInterceptor`

2. **core 模块**：基于 Netty 的插件式 HTTP 处理框架
   - 使用 `HttpRequestEx`/`HttpResponseEx` 作为请求/响应抽象
   - 使用 `HttpRequestHandler` 进行请求处理
   - 支持路由管理器、中间件、过滤器、拦截器

## 整合目标

1. **保留注解驱动的便捷性**：开发者可以使用 `@RestController`、`@GetMapping` 等注解快速开发
2. **保留插件模式的灵活性**：支持中间件、过滤器、拦截器等扩展机制
3. **统一请求处理流程**：两种方式可以协同工作，不冲突

## 整合方案

### 架构设计

```
┌─────────────────────────────────────────────────────────────┐
│                    HTTP 请求入口                              │
│              (Netty FullHttpRequest)                         │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│              HttpRequestEx 转换层                            │
│  (将 Netty FullHttpRequest 转换为 HttpRequestEx)             │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│              HttpRequestHandler (core)                       │
│  - Filter 链执行                                             │
│  - 中间件执行                                                │
│  - 路由查找                                                  │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ├──────────────────┬──────────────────┐
                       ▼                  ▼                  ▼
        ┌──────────────────┐  ┌──────────────────┐  ┌──────────────────┐
        │   路由处理器      │  │  DispatcherServlet│  │   插件处理器     │
        │  (HttpRoute)     │  │  (net-web)       │  │  (Extension)    │
        └──────────────────┘  └──────────────────┘  └──────────────────┘
                       │                  │                  │
                       └──────────────────┴──────────────────┘
                                       │
                                       ▼
                          ┌──────────────────────┐
                          │  HandlerAdapter      │
                          │  (注解方法调用)       │
                          └──────────────────────┘
                                       │
                                       ▼
                          ┌──────────────────────┐
                          │  Interceptor 链      │
                          │  (后置处理)          │
                          └──────────────────────┘
                                       │
                                       ▼
                          ┌──────────────────────┐
                          │  HttpResponseEx      │
                          │  (统一响应对象)       │
                          └──────────────────────┘
```

### 核心组件

#### 1. HttpRequestExToServletAdapter

将 `HttpRequestEx` 适配为 `HttpServletRequest`，让 `DispatcherServlet` 可以处理请求。

```java
public class HttpRequestExToServletAdapter extends HttpServletRequestWrapper {
    private final HttpRequestEx requestEx;

    // 实现所有 HttpServletRequest 方法，从 HttpRequestEx 获取数据
}
```

#### 2. ServletToHttpResponseExAdapter

将 `HttpServletResponse` 的写入操作捕获，转换为 `HttpResponseEx`。

```java
public class ServletToHttpResponseExAdapter extends HttpServletResponseWrapper {
    private ByteArrayOutputStream outputStream;

    // 捕获写入操作，构建 HttpResponseEx
}
```

#### 3. UnifiedHttpRequestHandler

统一的 HTTP 请求处理器，整合两种处理方式：

```java
public class UnifiedHttpRequestHandler {
    private final HttpRequestHandler coreHandler;  // core 模块的处理器
    private final DispatcherServlet servletDispatcher;  // net-web 的 DispatcherServlet

    public HttpResponseEx handleRequest(HttpRequestEx request) {
        // 1. 执行 Filter 链
        // 2. 执行中间件
        // 3. 尝试使用 DispatcherServlet 处理（注解驱动）
        // 4. 如果 DispatcherServlet 未处理，使用路由管理器
        // 5. 执行 Interceptor 链
    }
}
```

### 实现步骤

#### 步骤 1：创建适配器类

1. **HttpRequestExToServletAdapter**

   - 位置：`core/src/main/java/com/dtc/core/web/adapter/HttpRequestExToServletAdapter.java`
   - 功能：将 `HttpRequestEx` 适配为 `HttpServletRequest`

2. **ServletToHttpResponseExAdapter**
   - 位置：`core/src/main/java/com/dtc/core/web/adapter/ServletToHttpResponseExAdapter.java`
   - 功能：捕获 `HttpServletResponse` 写入，转换为 `HttpResponseEx`

#### 步骤 2：创建统一处理器

3. **UnifiedHttpRequestHandler**
   - 位置：`core/src/main/java/com/dtc/core/network/http/UnifiedHttpRequestHandler.java`
   - 功能：整合两种处理方式

#### 步骤 3：集成到现有流程

4. **修改 HttpRequestHandler**

   - 在 `HttpRequestHandler` 中集成 `UnifiedHttpRequestHandler`
   - 保持向后兼容

5. **注册 DispatcherServlet**
   - 在 IoC 容器中注册 `DispatcherServlet` 和相关组件
   - 确保 `RequestMappingHandlerMapping` 可以扫描到 `@RestController`

#### 步骤 4：路由优先级

6. **路由查找顺序**
   - 首先尝试使用 `DispatcherServlet` 处理（注解驱动）
   - 如果未找到处理器，使用路由管理器（插件模式）
   - 支持两种方式共存

### 使用方式

#### 方式 1：注解驱动（推荐用于简单场景）

```java
@RestController
@RequestMapping("/api")
public class UserController {

    @GetMapping("/users/{id}")
    public User getUser(@PathVariable Long id) {
        return userService.findById(id);
    }

    @PostMapping("/users")
    public User createUser(@RequestBody User user) {
        return userService.save(user);
    }
}
```

#### 方式 2：插件模式（推荐用于复杂场景）

```java
// 通过路由管理器注册
routeManager.registerRoute("GET", "/api/users/{id}", (request) -> {
    Long id = Long.parseLong(request.getPathParameters().get("id"));
    return HttpResponseEx.ok().json(userService.findById(id));
});
```

#### 方式 3：混合使用

两种方式可以同时使用，优先级：

1. 注解驱动的处理器（DispatcherServlet）
2. 路由管理器注册的处理器

### 优势

1. **便捷性**：开发者可以使用熟悉的注解方式快速开发
2. **灵活性**：支持插件模式，可以动态注册路由
3. **统一性**：所有请求都经过统一的 Filter、中间件、Interceptor 链
4. **兼容性**：保持向后兼容，现有代码无需修改

### 注意事项

1. **性能**：适配器会有一定的性能开销，但可以通过缓存优化
2. **线程安全**：确保适配器是线程安全的
3. **错误处理**：统一的错误处理机制
4. **测试**：需要充分测试两种方式的集成

## 实施计划

1. ✅ 创建适配器类
2. ✅ 创建统一处理器
3. ✅ 集成到现有流程
4. ✅ 编写测试用例
5. ✅ 更新文档
