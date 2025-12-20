# 统一返回类和异常类使用指南

## 📋 概述

框架提供了统一的 API 响应格式和异常处理机制，参考 Spring 的 `ResponseEntity` 和 `GreResponse`/`GreException` 设计，支持国际化。

## 🎯 核心组件

### 1. ApiResponse - 统一返回类

统一所有 API 的响应格式：

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {...},
  "errors": [...]
}
```

**字段说明**：

- `code`: 状态码（200=成功，4xx=客户端错误，5xx=服务器错误，505=部分成功）
- `msg`: 提示信息（支持国际化）
- `data`: 数据对象
- `errors`: 错误详情列表（可选，用于批量操作或验证错误）

### 2. ApiException - 统一异常类

业务异常类，支持国际化消息和错误详情。

### 3. BusinessCode - 业务错误码枚举

定义所有业务错误码，每个错误码包含：

- `code`: HTTP 状态码
- `messageKey`: 消息键（用于国际化）
- `defaultMessage`: 默认消息

### 4. I18nMessageHandler - 国际化消息处理器

处理 `ApiResponse` 和 `ApiException` 的国际化消息。

## 📝 使用示例

### 控制器中使用 ApiResponse

```java
@RestController
@RequestMapping("/api/users")
@Singleton
public class UserController {

    private final UserService userService;

    @Inject
    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * GET /api/users/{id}
     * 根据ID获取用户
     */
    @GetMapping("/{id}")
    public ApiResponse<UserResponse> getUser(@PathVariable Long id) {
        User user = userService.findById(id);
        if (user == null) {
            throw new ApiException(BusinessCode.NOT_FOUND, id);
        }
        UserResponse userResponse = new UserResponse(user.getId(), user.getName(), user.getEmail());
        return ApiResponse.ok(userResponse);
    }

    /**
     * GET /api/users?page=0&size=10
     * 分页获取用户列表
     */
    @GetMapping
    public ApiResponse<UserListResponse> getUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        List<User> users = userService.findAll(page, size);
        UserListResponse listResponse = new UserListResponse(...);
        return ApiResponse.ok(listResponse);
    }

    /**
     * POST /api/users
     * 创建新用户
     */
    @PostMapping
    public ApiResponse<UserResponse> createUser(@Valid @RequestBody UserRequest request) {
        User user = userService.create(request.getName(), request.getEmail());
        UserResponse userResponse = new UserResponse(user.getId(), user.getName(), user.getEmail());
        return ApiResponse.ok("USER_CREATED", userResponse);
    }

    /**
     * DELETE /api/users/{id}
     * 删除用户
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteUser(@PathVariable Long id) {
        boolean deleted = userService.delete(id);
        if (!deleted) {
            throw new ApiException(BusinessCode.NOT_FOUND, id);
        }
        return ApiResponse.ok("USER_DELETED");
    }
}
```

### 抛出 ApiException

```java
// 基本用法
throw new ApiException(BusinessCode.NOT_FOUND);

// 带国际化参数
throw new ApiException(BusinessCode.NOT_FOUND, userId);

// 带原始异常
throw new ApiException(BusinessCode.INTERNAL_ERROR, cause);

// 带自定义 HTTP 状态码
throw new ApiException(BusinessCode.DATABASE_ERROR, 502);

// 添加多个错误详情（用于批量操作）
ApiException ex = new ApiException(BusinessCode.VALIDATION_ERROR);
ex.addError("FIELD_REQUIRED", "name");
ex.addError("FIELD_INVALID", "email");
throw ex;
```

### ApiResponse 工厂方法

```java
// 成功响应（无数据）
ApiResponse.ok()

// 成功响应（带数据）
ApiResponse.ok(data)

// 成功响应（带消息键）
ApiResponse.ok("USER_CREATED")

// 成功响应（带消息键和数据）
ApiResponse.ok("USER_CREATED", data)

// 失败响应
ApiResponse.fail("ERROR_MESSAGE_KEY")

// 基于 BusinessCode
ApiResponse.of(BusinessCode.SUCCESS, data)

// 部分成功（用于批量操作）
ApiResponse.partialSuccess(data)
```

## 🌍 国际化支持

### 1. 资源文件

在 `core/src/main/resources/` 目录下创建：

- `messages.properties` - 默认消息（英文）
- `messages_zh_CN.properties` - 中文消息
- `messages_en_US.properties` - 英文消息

**示例**：

```properties
# messages.properties
BUSINESS_SUCCESS=Operation successful
NOT_FOUND=Resource not found
USER_NOT_FOUND=User not found: {0}

# messages_zh_CN.properties
BUSINESS_SUCCESS=操作成功
NOT_FOUND=资源未找到
USER_NOT_FOUND=用户未找到: {0}
```

### 2. 使用国际化消息

```java
// 在控制器中使用消息键
return ApiResponse.ok("USER_CREATED", userResponse);

// 在异常中使用消息键和参数
throw new ApiException(BusinessCode.NOT_FOUND, userId);
// 消息键 "NOT_FOUND" 会被替换为 "资源未找到: {userId}"
```

### 3. 语言环境解析

框架会自动从请求头 `Accept-Language` 中解析语言环境：

```bash
# 中文
curl -H "Accept-Language: zh-CN" http://localhost:8080/api/users/1

# 英文
curl -H "Accept-Language: en-US" http://localhost:8080/api/users/1
```

## 🔧 配置

### IoC 容器配置

国际化支持已通过 `WebModule` 自动配置：

```java
// WebModule 会自动注册：
// - MessageSource (ResourceBundleMessageSource)
// - I18nMessageHandler
// - ApiResponseConverter
```

### 异常处理器配置

`GlobalExceptionHandler` 会自动处理：

- `ApiException` - 统一业务异常
- `ConstraintViolationException` - 参数验证异常
- `IllegalArgumentException` - 非法参数异常
- `NotFoundException` - 资源未找到异常（已废弃，使用 ApiException）
- `Exception` - 所有其他异常

## 📊 响应格式示例

### 成功响应

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "id": 1,
    "name": "John",
    "email": "john@example.com"
  }
}
```

### 错误响应

```json
{
  "code": 404,
  "msg": "资源未找到: 123",
  "data": null
}
```

### 验证错误响应

```json
{
  "code": 400,
  "msg": "参数验证失败",
  "data": null,
  "errors": [
    {
      "code": "VALIDATION_ERROR",
      "message": "name 不能为空",
      "params": ["name"]
    },
    {
      "code": "VALIDATION_ERROR",
      "message": "email 格式不正确",
      "params": ["email"]
    }
  ]
}
```

## 🎨 最佳实践

### 1. 控制器返回值

- ✅ **推荐**: 返回 `ApiResponse<T>`
- ❌ **不推荐**: 直接返回实体类或 `UserResponse`

```java
// ✅ 推荐
@GetMapping("/{id}")
public ApiResponse<UserResponse> getUser(@PathVariable Long id) {
    ...
    return ApiResponse.ok(userResponse);
}

// ❌ 不推荐
@GetMapping("/{id}")
public UserResponse getUser(@PathVariable Long id) {
    ...
    return userResponse;
}
```

### 2. 异常处理

- ✅ **推荐**: 使用 `ApiException` 和 `BusinessCode`
- ❌ **不推荐**: 使用 `RuntimeException` 或自定义异常类

```java
// ✅ 推荐
if (user == null) {
    throw new ApiException(BusinessCode.NOT_FOUND, id);
}

// ❌ 不推荐
if (user == null) {
    throw new RuntimeException("User not found: " + id);
}
```

### 3. 消息键命名

- ✅ **推荐**: 使用大写字母和下划线，如 `USER_NOT_FOUND`
- ❌ **不推荐**: 使用小写或驼峰命名

### 4. 国际化消息参数

- ✅ **推荐**: 使用占位符 `{0}`, `{1}` 等
- ✅ **推荐**: 在异常中传递参数对象

```java
// ✅ 推荐
throw new ApiException(BusinessCode.USER_NOT_FOUND, userId);

// 资源文件: USER_NOT_FOUND=User not found: {0}
```

## 🔍 错误码参考

### 成功

- `SUCCESS` (200) - 操作成功

### 客户端错误 (4xx)

- `INVALID_PARAMETER` (400) - 无效参数
- `VALIDATION_ERROR` (400) - 参数验证失败
- `UNAUTHORIZED` (401) - 未授权
- `FORBIDDEN` (403) - 禁止访问
- `NOT_FOUND` (404) - 资源未找到
- `METHOD_NOT_ALLOWED` (405) - 方法不允许
- `CONFLICT` (409) - 资源冲突
- `INVALID_STATE` (422) - 无效状态

### 服务器错误 (5xx)

- `INTERNAL_ERROR` (500) - 内部服务器错误
- `SERVICE_UNAVAILABLE` (503) - 服务不可用
- `DATABASE_ERROR` (500) - 数据库操作失败

### 部分成功

- `PARTIAL_SUCCESS` (505) - 部分成功（用于批量操作）

## 📚 相关文档

- [Spring ResponseEntity 参考](docs/reference/spring-framework/spring-web/src/main/java/org/springframework/http/ResponseEntity.java)
- [国际化支持](net-framework/net-context/src/main/java/com/dtc/framework/context/MessageSource.java)

---

_最后更新: 2025.12.17_
