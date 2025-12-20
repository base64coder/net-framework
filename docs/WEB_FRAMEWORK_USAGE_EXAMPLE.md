# 注解驱动的 Web 框架使用示例

## 📋 概述

基于 Spring Framework 的设计，我们实现了注解驱动的 Web 框架，让开发者可以像使用 Spring Boot 那样编写 REST API。

## 🚀 快速开始

### 1. 创建控制器

```java
package com.example.controller;

import com.dtc.web.annotations.*;
import com.dtc.core.http.HttpRequestEx;
import com.dtc.core.http.HttpResponseEx;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private static final Logger log = LoggerFactory.getLogger(UserController.class);

    @GetMapping("/{id}")
    public UserResponse getUser(@PathVariable Long id) {
        log.info("Getting user with id: {}", id);
        // 业务逻辑
        return new UserResponse(id, "John Doe", "john@example.com");
    }

    @PostMapping
    public UserResponse createUser(@RequestBody UserRequest request) {
        log.info("Creating user: {}", request);
        // 业务逻辑
        return new UserResponse(1L, request.getName(), request.getEmail());
    }

    @PutMapping("/{id}")
    public UserResponse updateUser(@PathVariable Long id, @RequestBody UserRequest request) {
        log.info("Updating user {}: {}", id, request);
        // 业务逻辑
        return new UserResponse(id, request.getName(), request.getEmail());
    }

    @DeleteMapping("/{id}")
    public HttpResponseEx deleteUser(@PathVariable Long id) {
        log.info("Deleting user with id: {}", id);
        // 业务逻辑
        return new HttpResponseEx.Builder()
            .statusCode(204)
            .noContent()
            .build();
    }

    @GetMapping
    public UserListResponse getUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        log.info("Getting users: page={}, size={}", page, size);
        // 业务逻辑
        return new UserListResponse(List.of(
            new UserResponse(1L, "User 1", "user1@example.com"),
            new UserResponse(2L, "User 2", "user2@example.com")
        ));
    }
}
```

### 2. 创建请求/响应模型

```java
package com.example.model;

public class UserRequest {
    private String name;
    private String email;

    // Getters and Setters
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}

public class UserResponse {
    private Long id;
    private String name;
    private String email;

    public UserResponse(Long id, String name, String email) {
        this.id = id;
        this.name = name;
        this.email = email;
    }

    // Getters
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
}

public class UserListResponse {
    private List<UserResponse> users;

    public UserListResponse(List<UserResponse> users) {
        this.users = users;
    }

    public List<UserResponse> getUsers() { return users; }
}
```

### 3. 启用控制器扫描

在 HTTP 扩展启动时，自动扫描并注册控制器：

```java
// 在 HttpExtension 的 extensionStart 方法中
@Inject
private WebControllerScanner controllerScanner;

@Override
public void extensionStart(ExtensionStartInput input, ExtensionStartOutput output) {
    // ... 其他初始化代码
    
    // 扫描并注册控制器
    controllerScanner.scanAndRegister("com.example.controller");
}
```

## 📝 支持的注解

### 控制器注解

- `@RestController` - 标识 REST 控制器
- `@RequestMapping` - 请求映射（类级别和方法级别）

### HTTP 方法注解

- `@GetMapping` - GET 请求映射
- `@PostMapping` - POST 请求映射
- `@PutMapping` - PUT 请求映射
- `@DeleteMapping` - DELETE 请求映射

### 参数注解

- `@PathVariable` - 路径变量（如 `/users/{id}`）
- `@RequestParam` - 查询参数（如 `?page=1&size=10`）
- `@RequestBody` - 请求体（JSON）

## 🔧 参数绑定示例

### 路径变量

```java
@GetMapping("/users/{id}")
public UserResponse getUser(@PathVariable Long id) {
    // id 从 URL 路径中提取，如 /users/123 -> id = 123
}
```

### 查询参数

```java
@GetMapping("/users")
public List<UserResponse> getUsers(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestParam(required = false) String name) {
    // page 和 size 从查询字符串中提取，如 /users?page=1&size=20
    // name 是可选的
}
```

### 请求体

```java
@PostMapping("/users")
public UserResponse createUser(@RequestBody UserRequest request) {
    // request 从请求体中解析 JSON 得到
}
```

### 组合使用

```java
@PutMapping("/users/{id}")
public UserResponse updateUser(
        @PathVariable Long id,
        @RequestBody UserRequest request,
        @RequestParam(required = false) String reason) {
    // 可以同时使用多个参数注解
}
```

## 🎯 返回值处理

### 自动 JSON 序列化

如果方法返回普通对象，框架会自动将其序列化为 JSON：

```java
@GetMapping("/users/{id}")
public UserResponse getUser(@PathVariable Long id) {
    return new UserResponse(id, "John", "john@example.com");
    // 自动转换为 JSON: {"id":1,"name":"John","email":"john@example.com"}
}
```

### 手动返回 HttpResponseEx

如果需要更精细的控制，可以直接返回 `HttpResponseEx`：

```java
@DeleteMapping("/users/{id}")
public HttpResponseEx deleteUser(@PathVariable Long id) {
    return new HttpResponseEx.Builder()
        .statusCode(204)
        .noContent()
        .build();
}
```

## 🔍 工作原理

1. **扫描阶段**：`WebControllerScanner` 扫描指定包下的所有 `@RestController` 类
2. **注册阶段**：解析方法上的映射注解，注册到 `HttpRouteManager`
3. **请求处理**：
   - 匹配路由
   - 解析方法参数（使用 `HandlerMethodArgumentResolver`）
   - 调用方法
   - 处理返回值（自动序列化为 JSON）

## 📊 与 Spring Boot 对比

| 功能 | Spring Boot | 本框架 | 状态 |
|------|------------|--------|------|
| `@RestController` | ✅ | ✅ | 已实现 |
| `@GetMapping` 等 | ✅ | ✅ | 已实现 |
| `@PathVariable` | ✅ | ✅ | 已实现 |
| `@RequestParam` | ✅ | ✅ | 已实现 |
| `@RequestBody` | ✅ | ✅ | 已实现 |
| 自动 JSON 序列化 | ✅ | ✅ | 已实现 |
| `@ControllerAdvice` | ✅ | ⏳ | 待实现 |
| `@ExceptionHandler` | ✅ | ⏳ | 待实现 |
| 参数验证 | ✅ | ⏳ | 待实现 |

## 🎉 优势

1. **声明式编程**：使用注解，代码更简洁
2. **自动参数绑定**：无需手动解析请求参数
3. **自动 JSON 序列化**：返回值自动转换为 JSON
4. **类型安全**：编译时检查，减少运行时错误
5. **易于测试**：控制器方法可以独立测试

## 📚 更多示例

查看 `extensions/http-extension` 中的示例代码，了解完整的使用方式。

