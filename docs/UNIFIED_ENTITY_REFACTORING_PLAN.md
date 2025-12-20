# 统一 RequestEntity 和 ResponseEntity 重构方案

## 📋 目标

1. 创建通用的 `RequestEntity<T>` 和 `ResponseEntity<T>`，支持所有 6 种协议扩展
2. 协议特定功能通过扩展机制实现
3. 统一异常处理：所有异常都抛出 `ApiException`（其他异常可扩展）
4. 统一响应包装：所有协议在 Advice 中统一包装为 `ApiResponse` 格式
5. 废弃 `HttpRequestEx` 和 `HttpResponseEx`（逐步迁移）

## 🎯 设计原则

1. **协议无关**：核心实体类不依赖特定协议
2. **可扩展**：协议特定功能通过扩展接口实现
3. **类型安全**：使用泛型确保类型安全
4. **向后兼容**：逐步迁移，不破坏现有代码

## 🏗️ 架构设计

### 1. 核心实体类

#### RequestEntity<T>

```java
package com.dtc.core.network;

/**
 * 通用请求实体类
 * 协议无关，支持所有协议扩展
 *
 * @param <T> 请求体类型
 */
public class RequestEntity<T> implements Serializable {
    // 协议类型（HTTP, TCP, UDP, WebSocket, MQTT, Custom）
    private final String protocol;

    // 请求路径/路由
    private final String path;

    // 请求头
    private final Map<String, String> headers;

    // 请求体（泛型，未序列化）
    private final T body;

    // 内容类型
    private final String contentType;

    // 客户端ID
    private final String clientId;

    // 时间戳
    private final long timestamp;

    // 协议特定属性（扩展点）
    private final Map<String, Object> protocolAttributes;

    // 协议扩展接口
    private final ProtocolRequestExtension extension;
}
```

#### ResponseEntity<T>

```java
package com.dtc.core.network;

/**
 * 通用响应实体类
 * 协议无关，支持所有协议扩展
 *
 * @param <T> 响应体类型
 */
public class ResponseEntity<T> implements Serializable {
    // 协议类型
    private final String protocol;

    // 状态码
    private final int statusCode;

    // 状态消息
    private final String statusMessage;

    // 响应头
    private final Map<String, String> headers;

    // 响应体（泛型，未序列化）
    private final T body;

    // 内容类型
    private final String contentType;

    // 时间戳
    private final long timestamp;

    // 协议特定属性（扩展点）
    private final Map<String, Object> protocolAttributes;

    // 协议扩展接口
    private final ProtocolResponseExtension extension;
}
```

### 2. 协议扩展接口

#### ProtocolRequestExtension

```java
package com.dtc.core.network;

/**
 * 协议请求扩展接口
 * 不同协议可以实现此接口添加特定功能
 */
public interface ProtocolRequestExtension {
    /**
     * 获取协议名称
     */
    String getProtocol();

    /**
     * 从协议特定请求创建 RequestEntity
     */
    <T> RequestEntity<T> fromProtocolRequest(Object protocolRequest);

    /**
     * 将 RequestEntity 转换为协议特定请求
     */
    Object toProtocolRequest(RequestEntity<?> requestEntity);

    /**
     * 获取协议特定属性
     */
    Map<String, Object> getProtocolAttributes(RequestEntity<?> request);
}
```

#### ProtocolResponseExtension

```java
package com.dtc.core.network;

/**
 * 协议响应扩展接口
 * 不同协议可以实现此接口添加特定功能
 */
public interface ProtocolResponseExtension {
    /**
     * 获取协议名称
     */
    String getProtocol();

    /**
     * 从协议特定响应创建 ResponseEntity
     */
    <T> ResponseEntity<T> fromProtocolResponse(Object protocolResponse);

    /**
     * 将 ResponseEntity 转换为协议特定响应
     */
    Object toProtocolResponse(ResponseEntity<?> responseEntity);

    /**
     * 获取协议特定属性
     */
    Map<String, Object> getProtocolAttributes(ResponseEntity<?> response);
}
```

### 3. 协议特定扩展实现

#### HttpRequestExtension

```java
package com.dtc.core.network.http;

public class HttpRequestExtension implements ProtocolRequestExtension {
    @Override
    public String getProtocol() {
        return "HTTP";
    }

    @Override
    public <T> RequestEntity<T> fromProtocolRequest(Object protocolRequest) {
        if (protocolRequest instanceof HttpRequestEx) {
            HttpRequestEx httpRequest = (HttpRequestEx) protocolRequest;
            return new RequestEntity.Builder<T>()
                .protocol("HTTP")
                .path(httpRequest.getPath())
                .headers(httpRequest.getHeaders())
                .body((T) httpRequest.getBody())
                .contentType(httpRequest.getContentType())
                .clientId(httpRequest.getClientId())
                .timestamp(httpRequest.getTimestamp())
                .protocolAttribute("method", httpRequest.getMethod())
                .protocolAttribute("uri", httpRequest.getUri())
                .protocolAttribute("version", httpRequest.getVersion())
                .build();
        }
        throw new IllegalArgumentException("Unsupported protocol request type");
    }

    @Override
    public Object toProtocolRequest(RequestEntity<?> requestEntity) {
        return new HttpRequestEx.Builder()
            .method((String) requestEntity.getProtocolAttribute("method"))
            .path(requestEntity.getPath())
            .uri((String) requestEntity.getProtocolAttribute("uri"))
            .version((HttpVersion) requestEntity.getProtocolAttribute("version"))
            .headers(requestEntity.getHeaders())
            .body(requestEntity.getBodyAsString())
            .contentType(requestEntity.getContentType())
            .clientId(requestEntity.getClientId())
            .timestamp(requestEntity.getTimestamp())
            .build();
    }
}
```

#### TcpRequestExtension / UdpRequestExtension 等

类似实现，处理各自协议的特定属性。

### 4. 统一异常处理

#### 全局异常处理器（协议无关）

```java
package com.dtc.core.network.exception;

/**
 * 全局异常处理器（协议无关）
 * 所有协议统一使用此处理器
 */
@ControllerAdvice
@Singleton
public class GlobalExceptionHandler {

    private final ApiResponseConverter apiResponseConverter;
    private final I18nMessageHandler i18nHandler;

    /**
     * 处理 ApiException（所有协议通用）
     */
    @ExceptionHandler(ApiException.class)
    public <T> ResponseEntity<ApiResponse<T>> handleApiException(
            ApiException ex,
            RequestEntity<?> request) {

        // 处理国际化
        Locale locale = parseLocale(request);
        ApiResponse<T> apiResponse = i18nHandler.processException(ex, locale);

        // 包装为 ResponseEntity
        return ResponseEntity.status(ex.getHttpStatus())
            .body(apiResponse)
            .contentType("application/json")
            .build();
    }

    /**
     * 处理所有其他异常
     */
    @ExceptionHandler(Exception.class)
    public <T> ResponseEntity<ApiResponse<T>> handleGeneric(
            Exception ex,
            RequestEntity<?> request) {

        // 转换为 ApiException
        ApiException apiException = new ApiException(
            BusinessCode.INTERNAL_ERROR,
            ex
        );

        return handleApiException(apiException, request);
    }
}
```

### 5. 统一响应包装 Advice

#### ResponseWrapperAdvice

```java
package com.dtc.core.network.advice;

/**
 * 响应包装 Advice
 * 所有协议在返回前统一包装为 ApiResponse 格式
 */
@Aspect
@Singleton
public class ResponseWrapperAdvice {

    private final ApiResponseConverter apiResponseConverter;
    private final I18nMessageHandler i18nHandler;

    /**
     * 拦截所有处理器方法的返回值
     */
    @Around("@annotation(com.dtc.annotations.web.MessageHandler) || " +
           "@annotation(com.dtc.annotations.web.RestController)")
    public Object wrapResponse(ProceedingJoinPoint joinPoint) throws Throwable {
        // 执行原方法
        Object result = joinPoint.proceed();

        // 如果已经是 ApiResponse，直接返回
        if (result instanceof ApiResponse) {
            return result;
        }

        // 如果已经是 ResponseEntity<ApiResponse>，直接返回
        if (result instanceof ResponseEntity) {
            ResponseEntity<?> responseEntity = (ResponseEntity<?>) result;
            if (responseEntity.getBody() instanceof ApiResponse) {
                return result;
            }
        }

        // 包装为 ApiResponse
        ApiResponse<Object> apiResponse = ApiResponse.ok(result);

        // 获取请求（从参数中提取）
        RequestEntity<?> request = extractRequest(joinPoint.getArgs());

        // 处理国际化
        if (request != null) {
            Locale locale = parseLocale(request);
            apiResponse = i18nHandler.processResponse(apiResponse, locale);
        }

        // 包装为 ResponseEntity
        return ResponseEntity.ok(apiResponse)
            .contentType("application/json")
            .build();
    }
}
```

## 📊 使用示例

### HTTP 控制器

```java
@RestController
@RequestMapping("/api/users")
public class UserController {

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUser(
            @PathVariable Long id,
            RequestEntity<?> request) {

        User user = userService.findById(id);
        if (user == null) {
            throw new ApiException(BusinessCode.NOT_FOUND, id);
        }

        // 直接返回 ResponseEntity，Advice 会自动包装为 ApiResponse
        return ResponseEntity.ok(new UserResponse(...));
    }
}
```

### TCP 处理器

```java
@MessageHandler(protocol = "TCP")
public class MyTcpHandler {

    @TcpHandler("ping")
    public ResponseEntity<String> handlePing(
            ChannelHandlerContext ctx,
            RequestEntity<String> request) {

        // 直接返回 ResponseEntity，Advice 会自动包装为 ApiResponse
        return ResponseEntity.ok("pong");
    }
}
```

### UDP 处理器

```java
@MessageHandler(protocol = "UDP")
public class MyUdpHandler {

    @UdpHandler("hello")
    public ResponseEntity<String> handleHello(
            ChannelHandlerContext ctx,
            InetSocketAddress sender,
            RequestEntity<String> request) {

        // 直接返回 ResponseEntity，Advice 会自动包装为 ApiResponse
        return ResponseEntity.ok("Hello from UDP Server!");
    }
}
```

## 🔄 迁移计划

### 阶段一：创建核心类（保持兼容）

1. ✅ 创建 `RequestEntity<T>` 和 `ResponseEntity<T>`
2. ✅ 创建协议扩展接口
3. ✅ 实现 HTTP 扩展（HttpRequestExtension, HttpResponseExtension）
4. ✅ 保持 `HttpRequestEx` 和 `HttpResponseEx` 可用（标记为 @Deprecated）

### 阶段二：统一异常处理

1. ✅ 扩展 `GlobalExceptionHandler` 支持 `RequestEntity`
2. ✅ 所有异常统一转换为 `ApiException`
3. ✅ 统一返回 `ResponseEntity<ApiResponse<T>>`

### 阶段三：统一响应包装

1. ✅ 实现 `ResponseWrapperAdvice`
2. ✅ 所有协议返回值自动包装为 `ApiResponse`
3. ✅ 支持国际化处理

### 阶段四：实现其他协议扩展

1. ✅ TCP 扩展（TcpRequestExtension, TcpResponseExtension）
2. ✅ UDP 扩展（UdpRequestExtension, UdpResponseExtension）
3. ✅ WebSocket 扩展
4. ✅ MQTT 扩展
5. ✅ Custom 扩展

### 阶段五：迁移框架代码

1. 逐步迁移框架内部代码使用 `RequestEntity`/`ResponseEntity`
2. 更新所有处理器接口
3. 更新文档和示例

### 阶段六：废弃旧类（可选）

1. 标记 `HttpRequestEx` 和 `HttpResponseEx` 为 `@Deprecated`
2. 提供迁移指南
3. 在下一个主版本中移除

## ✅ 优势

1. **统一 API**：所有协议使用相同的实体类
2. **类型安全**：泛型确保类型安全
3. **可扩展**：协议特定功能通过扩展接口实现
4. **统一异常处理**：所有协议统一使用 `ApiException`
5. **统一响应格式**：所有协议统一返回 `ApiResponse`
6. **向后兼容**：逐步迁移，不破坏现有代码

## ⚠️ 注意事项

1. **性能考虑**：协议转换可能有性能开销，需要优化
2. **序列化**：需要处理不同协议的序列化方式
3. **向后兼容**：保持旧 API 可用，逐步迁移
4. **测试覆盖**：确保所有协议扩展都经过充分测试

---

_最后更新: 2025.12.17_
