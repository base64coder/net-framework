# HTTP 中间件使用指南

## 📋 概述

本文档说明如何使用和自定义 HTTP 中间件。框架提供了三种抽象中间件类供开发者继承实现，以及一个可配置的 CORS 中间件。

---

## 🏗️ 中间件架构

### 中间件类型

1. **抽象中间件**（需要开发者实现）：

   - `AuthMiddleware` - 认证中间件
   - `LoggingMiddleware` - 日志记录中间件
   - `RateLimitMiddleware` - 速率限制中间件

2. **可配置中间件**（框架提供，通过配置文件配置）：
   - `CorsMiddleware` - CORS 跨域资源共享中间件

---

## 🔧 使用抽象中间件

### 1. 认证中间件 (AuthMiddleware)

**抽象方法**：

- `isValidToken(String token)` - 验证令牌
- `isAdminToken(String token)` - 检查是否为管理员令牌

**使用示例**：

```java
package com.example.middleware;

import com.dtc.core.network.http.middleware.AuthMiddleware;
import com.dtc.core.network.http.HttpRequestEx;
import com.dtc.core.network.http.HttpResponseEx;
import com.dtc.framework.beans.annotation.Component;
import jakarta.inject.Inject;

@Component
public class CustomAuthMiddleware extends AuthMiddleware {

    @Inject
    private JwtService jwtService;

    @Inject
    private UserService userService;

    /**
     * 验证令牌
     */
    @Override
    protected boolean isValidToken(String token) {
        // 使用 JWT 服务验证令牌
        return jwtService.validate(token);
    }

    /**
     * 检查是否为管理员令牌
     */
    @Override
    protected boolean isAdminToken(String token) {
        // 从令牌中提取用户信息并检查是否为管理员
        String userId = jwtService.extractUserId(token);
        return userService.isAdmin(userId);
    }

    /**
     * 可选：自定义公开路径和管理员路径
     */
    public CustomAuthMiddleware() {
        super(
            new String[] { "/", "/health", "/status", "/api/public" },
            new String[] { "/api/admin", "/api/system" }
        );
    }
}
```

### 2. 日志记录中间件 (LoggingMiddleware)

**可重写方法**：

- `logRequest(HttpRequestEx request)` - 记录请求信息
- `logResponse(HttpRequestEx request, HttpResponseEx response)` - 记录响应信息

**使用示例**：

```java
package com.example.middleware;

import com.dtc.core.network.http.middleware.LoggingMiddleware;
import com.dtc.core.network.http.HttpRequestEx;
import com.dtc.core.network.http.HttpResponseEx;
import com.dtc.framework.beans.annotation.Component;
import jakarta.inject.Inject;

@Component
public class CustomLoggingMiddleware extends LoggingMiddleware {

    @Inject
    private AuditLogService auditLogService;

    /**
     * 自定义请求日志记录
     */
    @Override
    protected void logRequest(HttpRequestEx request) {
        // 调用父类方法记录标准日志
        super.logRequest(request);

        // 记录审计日志
        auditLogService.logRequest(
            request.getClientId(),
            request.getMethod(),
            request.getPath(),
            request.getTimestamp()
        );
    }

    /**
     * 自定义响应日志记录
     */
    @Override
    protected void logResponse(HttpRequestEx request, HttpResponseEx response) {
        // 调用父类方法记录标准日志
        super.logResponse(request, response);

        // 记录审计日志
        long duration = System.currentTimeMillis() - request.getTimestamp();
        auditLogService.logResponse(
            request.getClientId(),
            response.getStatusCode(),
            duration
        );
    }
}
```

### 3. 速率限制中间件 (RateLimitMiddleware)

**可重写方法**：

- `getClientIdentifier(HttpRequestEx request)` - 获取客户端标识符
- `shouldRateLimit(String clientId, int requestCount, long windowMs)` - 判断是否应该进行速率限制

**使用示例**：

```java
package com.example.middleware;

import com.dtc.core.network.http.middleware.RateLimitMiddleware;
import com.dtc.core.network.http.HttpRequestEx;
import com.dtc.framework.beans.annotation.Component;
import jakarta.inject.Inject;

@Component
public class CustomRateLimitMiddleware extends RateLimitMiddleware {

    @Inject
    private UserService userService;

    /**
     * 使用 IP 地址作为客户端标识符
     */
    public CustomRateLimitMiddleware() {
        super(200, 60000); // 每分钟 200 个请求
    }

    /**
     * 自定义客户端标识符获取逻辑
     */
    @Override
    protected String getClientIdentifier(HttpRequestEx request) {
        // 使用 IP 地址作为客户端标识符
        return request.getRemoteAddress();
    }

    /**
     * 自定义速率限制判断逻辑
     * 例如：VIP 用户可以有更高的速率限制
     */
    @Override
    protected boolean shouldRateLimit(String clientId, int requestCount, long windowMs) {
        // 检查是否为 VIP 用户
        if (userService.isVipUser(clientId)) {
            // VIP 用户允许更高的速率（例如 500 个请求/分钟）
            return requestCount >= 500;
        }

        // 普通用户使用默认限制
        return super.shouldRateLimit(clientId, requestCount, windowMs);
    }
}
```

---

## ⚙️ 配置 CORS 中间件

CORS 中间件通过 `application.yml` 配置文件进行配置，无需编写代码。

### 配置示例

```yaml
dtc:
  services:
    http:
      # 启用/禁用 CORS
      cors-enabled: true

      # 允许的源（多个源用逗号分隔，或使用 "*" 允许所有源）
      cors-origins: "https://example.com,https://api.example.com"

      # 允许的 HTTP 方法
      cors-methods: "GET, POST, PUT, DELETE, OPTIONS, PATCH"

      # 允许的请求头
      cors-headers: "Content-Type, Authorization, X-Requested-With"
```

### 默认配置

如果未配置，将使用以下默认值：

- `cors-enabled`: `true`
- `cors-origins`: `"*"`
- `cors-methods`: `"GET, POST, PUT, DELETE, OPTIONS"`
- `cors-headers`: `"Content-Type, Authorization"`

---

## ⏰ 配置读取和匹配时机

### 1. 配置读取时机

CORS 配置参数在以下时机被读取：

#### **应用启动时（一次性读取）**

1. **IoC 容器初始化阶段**：

   - 框架扫描并创建所有带有 `@ConfigurationProperties` 注解的 Bean
   - `HttpServiceConfiguration` 被创建并注册到 IoC 容器

2. **配置属性绑定阶段**：

   - `ConfigurationPropertiesBindingPostProcessor` 作为 `BeanPostProcessor` 执行
   - 在 `HttpServiceConfiguration` Bean 初始化**之前**（`postProcessBeforeInitialization`）
   - 从 `application.yml` 读取配置值（如 `dtc.services.http.cors-enabled`、`dtc.services.http.cors-origins` 等）
   - 将配置值绑定到 `HttpServiceConfiguration` 对象的字段中
   - 如果配置文件中没有对应值，使用类中定义的默认值

3. **CORS 中间件创建阶段**：
   - HTTP 扩展启动时调用 `HttpExtension.initializeMiddleware()`
   - 从 IoC 容器获取 `CorsMiddleware` Bean（通过依赖注入）
   - `CorsMiddleware` 构造函数接收已绑定配置的 `HttpServiceConfiguration` 实例
   - 配置值被保存到 `CorsMiddleware` 的 `httpConfig` 字段中

**时间线**：

```
应用启动
  ↓
IoC 容器初始化
  ↓
创建 HttpServiceConfiguration Bean
  ↓
ConfigurationPropertiesBindingPostProcessor 读取 application.yml
  ↓
绑定配置到 HttpServiceConfiguration 字段
  ↓
HttpServiceConfiguration Bean 初始化完成
  ↓
HTTP 扩展启动
  ↓
创建 CorsMiddleware（注入 HttpServiceConfiguration）
  ↓
配置已就绪，可以处理请求
```

### 2. 参数匹配时机

CORS 配置参数在**每次 HTTP 请求**时进行匹配和使用：

#### **请求处理流程**

1. **请求到达**：

   - HTTP 请求到达服务器
   - `HttpRequestHandler.handleRequest()` 被调用

2. **前置中间件执行**（`beforeRequest`）：

   - 调用 `executePreMiddleware()` 方法
   - 遍历所有中间件，按优先级顺序执行
   - `CorsMiddleware.beforeRequest()` 被调用：

     ```java
     // 此时读取配置（从内存中的 httpConfig 对象读取，不是从文件读取）
     if (!httpConfig.isCorsEnabled()) {
         return null;  // CORS 未启用，直接返回
     }

     // 处理预检请求（OPTIONS）
     if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
         return createPreflightResponse();  // 使用配置的 origins、methods、headers
     }
     ```

   - 配置参数被读取：
     - `httpConfig.isCorsEnabled()` - 检查是否启用 CORS
     - `getAllowedOrigins()` - 获取允许的源（从 `httpConfig.getCorsOrigins()` 读取）
     - `getAllowedMethods()` - 获取允许的方法（从 `httpConfig.getCorsMethods()` 读取）
     - `getAllowedHeaders()` - 获取允许的请求头（从 `httpConfig.getCorsHeaders()` 读取）

3. **路由处理**：

   - 查找匹配的路由
   - 执行路由处理器
   - 生成响应

4. **后置中间件执行**（`afterRequest`）：

   - 调用 `executePostMiddleware()` 方法
   - `CorsMiddleware.afterRequest()` 被调用：

     ```java
     // 再次读取配置（确保使用最新配置）
     if (!httpConfig.isCorsEnabled()) {
         return null;
     }

     // 添加 CORS 响应头
     return addCorsHeaders(response);  // 使用配置的 origins、methods、headers
     ```

   - 配置参数被读取并用于添加响应头：
     - `Access-Control-Allow-Origin: <cors-origins>`
     - `Access-Control-Allow-Methods: <cors-methods>`
     - `Access-Control-Allow-Headers: <cors-headers>`

**时间线**：

```
HTTP 请求到达
  ↓
HttpRequestHandler.handleRequest()
  ↓
executePreMiddleware()
  ↓
CorsMiddleware.beforeRequest()
  ├─ 读取 httpConfig.isCorsEnabled()
  ├─ 读取 httpConfig.getCorsOrigins()
  ├─ 读取 httpConfig.getCorsMethods()
  └─ 读取 httpConfig.getCorsHeaders()
  ↓
路由处理
  ↓
executePostMiddleware()
  ↓
CorsMiddleware.afterRequest()
  ├─ 读取 httpConfig.isCorsEnabled()
  ├─ 读取 httpConfig.getCorsOrigins()
  ├─ 读取 httpConfig.getCorsMethods()
  └─ 读取 httpConfig.getCorsHeaders()
  ↓
添加 CORS 响应头
  ↓
返回响应
```

### 3. 重要说明

#### **配置是启动时读取的**

- ✅ **配置在应用启动时一次性读取**，不会在每次请求时读取文件
- ✅ **配置值缓存在内存中**（`HttpServiceConfiguration` 对象）
- ⚠️ **修改配置文件后需要重启应用**才能生效
- ⚠️ **运行时修改配置不会立即生效**

#### **配置匹配是请求时进行的**

- ✅ **每次请求都会读取配置值**（从内存中的对象读取，不是从文件）
- ✅ **配置值用于决定是否添加 CORS 响应头**
- ✅ **配置值用于设置响应头的具体内容**

#### **配置优先级**

1. `application.yml` / `application.properties` 中的配置值
2. `application-{profile}.yml` 中的配置值（覆盖通用配置）
3. 类中定义的默认值（如果配置文件中没有对应值）

---

## 🔄 中间件加载机制

### 自动加载

框架会在 HTTP 扩展启动时自动从 IoC 容器中加载中间件：

1. **CORS 中间件**：

   - 优先从 IoC 容器获取 `CorsMiddleware` Bean
   - 如果不存在，使用 `HttpServiceConfiguration` 创建默认实例

2. **抽象中间件**（AuthMiddleware, LoggingMiddleware, RateLimitMiddleware）：
   - 从 IoC 容器中查找所有实现了这些抽象类的 Bean
   - 如果找到多个实现，使用第一个（按 Bean 名称排序）
   - 如果未找到，则不注册该中间件

### 注册顺序

中间件按优先级排序执行（数值越小优先级越高）：

1. `CorsMiddleware` - 优先级 10
2. `LoggingMiddleware` - 优先级 20
3. `AuthMiddleware` - 优先级 30
4. `RateLimitMiddleware` - 优先级 40

---

## 📝 完整示例

### 1. 创建自定义认证中间件

```java
package com.example.middleware;

import com.dtc.core.network.http.middleware.AuthMiddleware;
import com.dtc.framework.beans.annotation.Component;
import jakarta.inject.Inject;

@Component
public class JwtAuthMiddleware extends AuthMiddleware {

    @Inject
    private JwtTokenService jwtTokenService;

    @Inject
    private UserRepository userRepository;

    @Override
    protected boolean isValidToken(String token) {
        try {
            return jwtTokenService.validateToken(token);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    protected boolean isAdminToken(String token) {
        try {
            String userId = jwtTokenService.extractUserId(token);
            User user = userRepository.findById(userId);
            return user != null && user.isAdmin();
        } catch (Exception e) {
            return false;
        }
    }
}
```

### 2. 配置文件 (application.yml)

```yaml
dtc:
  services:
    http:
      port: 8080
      host: 0.0.0.0
      enabled: true

      # CORS 配置
      cors-enabled: true
      cors-origins: "https://myapp.com,https://api.myapp.com"
      cors-methods: "GET, POST, PUT, DELETE, OPTIONS"
      cors-headers: "Content-Type, Authorization, X-Requested-With"

      # 速率限制配置（用于默认实现，自定义实现会忽略）
      rate-limit-enabled: true
      rate-limit-max-requests: 100
      rate-limit-window-ms: 60000
```

### 3. 启动日志

启动时会看到类似以下日志：

```
INFO  - Initializing HTTP middleware...
INFO  - Loaded CORS middleware from IoC container
INFO  - Loaded custom LoggingMiddleware implementation: com.example.middleware.CustomLoggingMiddleware
INFO  - Loaded custom AuthMiddleware implementation: com.example.middleware.JwtAuthMiddleware
INFO  - Loaded custom RateLimitMiddleware implementation: com.example.middleware.CustomRateLimitMiddleware
INFO  - HTTP middleware initialized successfully (total: 4)
```

---

## ⚠️ 注意事项

1. **抽象类必须实现**：

   - `AuthMiddleware` 必须实现 `isValidToken()` 和 `isAdminToken()` 方法
   - `LoggingMiddleware` 和 `RateLimitMiddleware` 可以只重写需要的方法

2. **Bean 注册**：

   - 自定义中间件必须使用 `@Component` 或 `@Singleton` 注解注册为 Bean
   - 确保中间件类在 `@ComponentScan` 配置的包路径下

3. **多个实现**：

   - 如果同一个抽象类有多个实现，框架会使用第一个（按 Bean 名称排序）
   - 建议每个抽象类只提供一个实现

4. **优先级**：

   - 可以通过重写 `getPriority()` 方法调整中间件执行顺序
   - 数值越小优先级越高

5. **CORS 配置**：
   - CORS 中间件是单例，通过依赖注入获取配置
   - 修改配置后需要重启服务才能生效

---

## 🔍 调试

### 查看已加载的中间件

启动日志会显示所有已加载的中间件：

```
INFO  - HTTP middleware initialized successfully (total: 4)
```

### 检查中间件是否生效

1. **认证中间件**：发送不带 `Authorization` 头的请求，应该返回 401
2. **日志中间件**：查看日志输出，应该看到请求和响应记录
3. **速率限制中间件**：快速发送多个请求，应该在第 N+1 个请求时返回 429
4. **CORS 中间件**：发送跨域请求，响应头应该包含 `Access-Control-Allow-Origin`

---

**文档版本**：1.0.0  
**最后更新**：2024 年 12 月
