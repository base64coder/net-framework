# ResponseEntity 使用指南

## 📋 概述

`ResponseEntity<T>` 是一个通用的响应实体类，参考 Spring 的 `ResponseEntity` 设计，但协议无关。它可以用于 HTTP、TCP、UDP 等多种协议，提供统一的响应构建和转换方式。

## 🎯 核心特性

1. **协议无关**：不绑定到特定协议，可用于 HTTP、TCP、UDP 等
2. **类型安全**：使用泛型 `ResponseEntity<T>` 确保类型安全
3. **灵活转换**：可以转换为不同协议的响应格式
4. **构建器模式**：提供流畅的构建器 API
5. **丰富的工厂方法**：提供常用的静态工厂方法

## 📝 使用示例

### HTTP 使用

```java
@RestController
@RequestMapping("/api/users")
@Singleton
public class UserController {

    /**
     * 使用 ResponseEntity 返回 HTTP 响应
     */
    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUser(@PathVariable Long id) {
        User user = userService.findById(id);
        if (user == null) {
            return ResponseEntity.notFound();
        }
        return ResponseEntity.ok(new UserResponse(user.getId(), user.getName(), user.getEmail()));
    }

    /**
     * 使用构建器模式
     */
    @PostMapping
    public ResponseEntity<UserResponse> createUser(@RequestBody UserRequest request) {
        User user = userService.create(request.getName(), request.getEmail());
        return ResponseEntity.created(new UserResponse(user.getId(), user.getName(), user.getEmail()))
            .header("Location", "/api/users/" + user.getId())
            .build();
    }

    /**
     * 自定义状态码和响应头
     */
    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> updateUser(@PathVariable Long id, @RequestBody UserRequest request) {
        User user = userService.update(id, request.getName(), request.getEmail());
        if (user == null) {
            return ResponseEntity.notFound();
        }
        return ResponseEntity.ok(new UserResponse(user.getId(), user.getName(), user.getEmail()))
            .header("X-Updated-At", String.valueOf(System.currentTimeMillis()))
            .build();
    }
}
```

### TCP/UDP 使用

```java
@MessageHandler(protocol = "TCP")
@Singleton
public class MyTcpHandler {

    private final TcpMessageHelper tcpMessageHelper;

    @Inject
    public MyTcpHandler(TcpMessageHelper tcpMessageHelper) {
        this.tcpMessageHelper = tcpMessageHelper;
    }

    /**
     * 处理 ping 消息，返回 pong
     */
    @TcpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, String data) {
        // 使用 ResponseEntity 构建响应
        ResponseEntity<String> response = ResponseEntity.ok("pong");

        // 转换为 TCP 消息字符串并发送
        String message = response.toMessageString();
        tcpMessageHelper.sendResponse(ctx, message);
    }

    /**
     * 处理错误情况
     */
    @TcpHandler("error")
    public void handleError(ChannelHandlerContext ctx, String data) {
        ResponseEntity<String> response = ResponseEntity.badRequest("Invalid request");
        String message = response.toMessageString();
        tcpMessageHelper.sendResponse(ctx, message);
    }
}
```

```java
@MessageHandler(protocol = "UDP")
@Singleton
public class MyUdpHandler {

    private final UdpMessageHelper udpMessageHelper;

    @Inject
    public MyUdpHandler(UdpMessageHelper udpMessageHelper) {
        this.udpMessageHelper = udpMessageHelper;
    }

    /**
     * 处理 UDP 消息
     */
    @UdpHandler("hello")
    public void handleHello(ChannelHandlerContext ctx, InetSocketAddress sender, String data) {
        // 使用 ResponseEntity 构建响应
        ResponseEntity<String> response = ResponseEntity.ok("Hello from UDP Server!");

        // 转换为消息字符串并发送
        String message = response.toMessageString();
        udpMessageHelper.sendResponse(ctx, sender, message);
    }

    /**
     * 发送二进制数据
     */
    @UdpHandler("binary")
    public void handleBinary(ChannelHandlerContext ctx, InetSocketAddress sender, String data) {
        ResponseEntity<byte[]> response = ResponseEntity.ok(new byte[]{0x01, 0x02, 0x03});
        byte[] message = response.toMessageBytes();
        udpMessageHelper.sendBinaryData(ctx, sender, message);
    }
}
```

## 🔧 工厂方法

### 成功响应

```java
// 无数据
ResponseEntity.ok()

// 带数据
ResponseEntity.ok(body)

// 带数据和内容类型
ResponseEntity.ok(body, "application/json")

// 带数据、响应头和内容类型
ResponseEntity.ok(body, headers, "application/json")
```

### 状态码响应

```java
// 已创建 (201)
ResponseEntity.created(body)

// 无内容 (204)
ResponseEntity.noContent()

// 自定义状态码
ResponseEntity.status(200)
ResponseEntity.status(200, body)
ResponseEntity.status(200, "OK", body)
```

### 错误响应

```java
// 400 Bad Request
ResponseEntity.badRequest()
ResponseEntity.badRequest(body)

// 401 Unauthorized
ResponseEntity.unauthorized()

// 403 Forbidden
ResponseEntity.forbidden()

// 404 Not Found
ResponseEntity.notFound()
ResponseEntity.notFound(body)

// 405 Method Not Allowed
ResponseEntity.methodNotAllowed()

// 409 Conflict
ResponseEntity.conflict()
ResponseEntity.conflict(body)

// 500 Internal Server Error
ResponseEntity.internalServerError()
ResponseEntity.internalServerError(body)

// 503 Service Unavailable
ResponseEntity.serviceUnavailable()
```

## 🏗️ 构建器模式

```java
// 使用构建器
ResponseEntity<String> response = ResponseEntity.status(200)
    .statusMessage("OK")
    .body("Hello World")
    .contentType("text/plain")
    .header("X-Custom-Header", "value")
    .build();

// 便捷方法
ResponseEntity<String> response = ResponseEntity.ok()
    .body("Hello World")
    .jsonContent()
    .header("X-Request-Id", "12345")
    .build();
```

### 构建器便捷方法

```java
// 状态码
builder.ok()                    // 200 OK
builder.created()               // 201 Created
builder.noContent()             // 204 No Content
builder.badRequest()            // 400 Bad Request
builder.unauthorized()          // 401 Unauthorized
builder.forbidden()             // 403 Forbidden
builder.notFound()              // 404 Not Found
builder.methodNotAllowed()      // 405 Method Not Allowed
builder.conflict()              // 409 Conflict
builder.internalServerError()   // 500 Internal Server Error
builder.serviceUnavailable()   // 503 Service Unavailable

// 内容类型
builder.jsonContent()           // application/json; charset=utf-8
builder.textContent()           // text/plain; charset=utf-8
builder.xmlContent()            // application/xml; charset=utf-8
```

## 🔄 协议转换

### 转换为 HTTP 响应

```java
ResponseEntity<String> response = ResponseEntity.ok("Hello World");
HttpResponseEx httpResponse = response.toHttpResponse();
```

### 转换为 TCP/UDP 消息

```java
ResponseEntity<String> response = ResponseEntity.ok("pong");

// 转换为字符串
String message = response.toMessageString();

// 转换为字节数组
byte[] bytes = response.toMessageBytes();
```

## 📊 响应体类型

### 字符串响应体

```java
ResponseEntity<String> response = ResponseEntity.ok("Hello World");
```

### 对象响应体（自动序列化为 JSON）

```java
UserResponse user = new UserResponse(1L, "John", "john@example.com");
ResponseEntity<UserResponse> response = ResponseEntity.ok(user);
// HTTP 响应时会自动序列化为 JSON
```

### 字节数组响应体

```java
byte[] data = {0x01, 0x02, 0x03};
ResponseEntity<byte[]> response = ResponseEntity.ok(data);
```

## 🎨 最佳实践

### 1. HTTP 控制器

- ✅ **推荐**: 使用 `ResponseEntity<T>` 或 `ApiResponse<T>`
- ✅ **推荐**: 使用工厂方法创建响应
- ❌ **不推荐**: 直接返回 `HttpResponseEx`（除非需要特殊控制）

```java
// ✅ 推荐
@GetMapping("/{id}")
public ResponseEntity<UserResponse> getUser(@PathVariable Long id) {
    return ResponseEntity.ok(userResponse);
}

// ✅ 也推荐（使用 ApiResponse）
@GetMapping("/{id}")
public ApiResponse<UserResponse> getUser(@PathVariable Long id) {
    return ApiResponse.ok(userResponse);
}
```

### 2. TCP/UDP 处理器

- ✅ **推荐**: 使用 `ResponseEntity<T>` 构建响应
- ✅ **推荐**: 使用 `toMessageString()` 或 `toMessageBytes()` 转换

```java
// ✅ 推荐
@TcpHandler("ping")
public void handlePing(ChannelHandlerContext ctx, String data) {
    ResponseEntity<String> response = ResponseEntity.ok("pong");
    tcpMessageHelper.sendResponse(ctx, response.toMessageString());
}
```

### 3. 错误处理

- ✅ **推荐**: 使用工厂方法创建错误响应
- ✅ **推荐**: 在响应体中包含错误信息

```java
// ✅ 推荐
if (user == null) {
    return ResponseEntity.notFound();
}

// ✅ 也推荐（带错误消息）
if (user == null) {
    return ResponseEntity.notFound("User not found: " + id);
}
```

## 🔍 与 ApiResponse 的区别

| 特性     | ResponseEntity    | ApiResponse                         |
| -------- | ----------------- | ----------------------------------- |
| 协议支持 | HTTP、TCP、UDP 等 | 主要用于 HTTP                       |
| 响应格式 | 协议相关          | 统一格式（code, msg, data, errors） |
| 国际化   | 不支持            | 支持                                |
| 错误详情 | 不支持            | 支持（errors 字段）                 |
| 使用场景 | 通用响应实体      | 统一 API 响应格式                   |

**选择建议**：

- 使用 `ResponseEntity`：需要协议无关的响应、TCP/UDP 消息响应
- 使用 `ApiResponse`：需要统一的 API 响应格式、国际化支持、错误详情

## 📚 相关文档

- [统一返回类和异常类使用指南](UNIFIED_RESPONSE_AND_EXCEPTION_GUIDE.md)
- [Spring ResponseEntity 参考](docs/reference/spring-framework/spring-web/src/main/java/org/springframework/http/ResponseEntity.java)

---

_最后更新: 2025.12.17_
