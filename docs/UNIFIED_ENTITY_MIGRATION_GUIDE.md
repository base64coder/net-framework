# 统一 RequestEntity 和 ResponseEntity 迁移指南

## 📋 概述

框架已实现通用的 `RequestEntity<T>` 和 `ResponseEntity<T>`，支持所有 6 种协议扩展。所有协议统一使用相同的实体类，通过协议扩展接口实现协议特定功能。

## ✅ 已完成的核心功能

### 1. 核心实体类

- ✅ `RequestEntity<T>` - 通用请求实体类
- ✅ `ResponseEntity<T>` - 通用响应实体类（已扩展支持协议）
- ✅ `ProtocolRequestExtension` - 协议请求扩展接口
- ✅ `ProtocolResponseExtension` - 协议响应扩展接口
- ✅ `ProtocolExtensionRegistry` - 协议扩展注册表
- ✅ `ProtocolExtensionInitializer` - 协议扩展初始化器

### 2. HTTP 协议扩展

- ✅ `HttpRequestExtension` - HTTP 请求扩展实现
- ✅ `HttpResponseExtension` - HTTP 响应扩展实现
- ✅ 支持 `HttpRequestEx` ↔ `RequestEntity` 双向转换
- ✅ 支持 `HttpResponseEx` ↔ `ResponseEntity` 双向转换

### 3. 统一异常处理

- ✅ `UnifiedExceptionHandler` - 统一异常处理器（协议无关）
- ✅ 支持 `RequestEntity` 参数
- ✅ 统一返回 `ResponseEntity<ApiResponse<T>>`
- ✅ 支持国际化处理

### 4. 统一响应包装

- ✅ `ResponseWrapperAdvice` - 响应包装 Advice
- ✅ `WebControllerScanner` 已更新支持统一响应包装
- ✅ 所有返回值自动包装为 `ApiResponse` 格式
- ✅ 支持国际化处理

### 5. 废弃旧类

- ✅ `HttpRequestEx` 标记为 `@Deprecated`
- ✅ `HttpResponseEx` 标记为 `@Deprecated`

## 🔄 迁移步骤

### 阶段一：HTTP 控制器迁移

#### 旧代码

```java
@RestController
@RequestMapping("/api/users")
public class UserController {

    @GetMapping("/{id}")
    public UserResponse getUser(@PathVariable Long id, HttpRequestEx request) {
        User user = userService.findById(id);
        if (user == null) {
            throw new NotFoundException("User not found: " + id);
        }
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }
}
```

#### 新代码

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

        // 直接返回 ResponseEntity，框架会自动包装为 ApiResponse
        return ResponseEntity.ok(new UserResponse(user.getId(), user.getName(), user.getEmail()));
    }
}
```

### 阶段二：TCP/UDP 处理器迁移

#### 旧代码

```java
@MessageHandler(protocol = "TCP")
public class MyTcpHandler {

    @TcpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, String data) {
        tcpMessageHelper.sendResponse(ctx, "pong");
    }
}
```

#### 新代码

```java
@MessageHandler(protocol = "TCP")
public class MyTcpHandler {

    @TcpHandler("ping")
    public ResponseEntity<String> handlePing(
            ChannelHandlerContext ctx,
            RequestEntity<String> request) {

        // 直接返回 ResponseEntity，框架会自动包装为 ApiResponse
        return ResponseEntity.ok("pong");
    }
}
```

### 阶段三：异常处理迁移

#### 旧代码

```java
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public HttpResponseEx handleIllegalArgument(IllegalArgumentException ex, HttpRequestEx request) {
        return new HttpResponseEx.Builder()
            .statusCode(400)
            .body("{\"error\":\"" + ex.getMessage() + "\"}")
            .contentType("application/json")
            .build();
    }
}
```

#### 新代码

```java
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<?>> handleApiException(
            ApiException ex,
            RequestEntity<?> request) {

        // 使用 UnifiedExceptionHandler 处理
        UnifiedExceptionHandler unifiedHandler = ...; // 注入
        return unifiedHandler.handleApiException(ex, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<?>> handleGeneric(
            Exception ex,
            RequestEntity<?> request) {

        // 转换为 ApiException
        ApiException apiException = new ApiException(BusinessCode.INTERNAL_ERROR, ex);
        return handleApiException(apiException, request);
    }
}
```

## 📊 协议扩展实现示例

### HTTP 扩展（已完成）

```java
// HttpRequestExtension.java
public class HttpRequestExtension implements ProtocolRequestExtension {
    @Override
    public <T> RequestEntity<T> fromProtocolRequest(Object protocolRequest) {
        HttpRequestEx httpRequest = (HttpRequestEx) protocolRequest;
        return new RequestEntity.Builder<T>()
            .protocol("HTTP")
            .path(httpRequest.getPath())
            .headers(httpRequest.getHeaders())
            .body((T) httpRequest.getBody())
            .protocolAttribute("method", httpRequest.getMethod())
            .build();
    }
}
```

### TCP 扩展（待实现）

```java
// TcpRequestExtension.java
public class TcpRequestExtension implements ProtocolRequestExtension {
    @Override
    public String getProtocol() {
        return "TCP";
    }

    @Override
    public <T> RequestEntity<T> fromProtocolRequest(Object protocolRequest) {
        // 从 TCP 消息创建 RequestEntity
        String message = (String) protocolRequest;
        return new RequestEntity.Builder<T>()
            .protocol("TCP")
            .path("") // TCP 没有路径概念
            .body((T) message)
            .protocolAttribute("channelId", extractChannelId(protocolRequest))
            .build();
    }
}
```

## 🎯 使用建议

### 1. 控制器返回值

- ✅ **推荐**: 返回 `ResponseEntity<T>` 或 `ApiResponse<T>`
- ❌ **不推荐**: 直接返回实体类或 `HttpResponseEx`

### 2. 异常处理

- ✅ **推荐**: 抛出 `ApiException`
- ❌ **不推荐**: 抛出 `RuntimeException` 或自定义异常类

### 3. 请求参数

- ✅ **推荐**: 使用 `RequestEntity<?>` 作为参数
- ❌ **不推荐**: 直接使用 `HttpRequestEx`（已废弃）

## ⚠️ 注意事项

1. **向后兼容**: `HttpRequestEx` 和 `HttpResponseEx` 仍然可用，但已标记为 `@Deprecated`
2. **协议转换**: 使用 `ProtocolExtensionRegistry` 进行协议转换
3. **响应包装**: 所有返回值会自动包装为 `ApiResponse` 格式
4. **国际化**: 自动处理国际化，根据 `Accept-Language` 头

## 📚 相关文档

- [统一实体重构方案](UNIFIED_ENTITY_REFACTORING_PLAN.md)
- [统一返回类和异常类使用指南](UNIFIED_RESPONSE_AND_EXCEPTION_GUIDE.md)
- [ResponseEntity 使用指南](RESPONSE_ENTITY_GUIDE.md)

---

_最后更新: 2025.12.17_
