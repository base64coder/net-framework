# ApiResponse 合并到 ResponseEntity 方案

## 问题分析

当前设计存在以下问题：

1. **嵌套结构**：`ResponseEntity<ApiResponse<T>>` 导致结构复杂
2. **状态码不一致**：`ApiResponse.code`（业务状态码）和 `ResponseEntity.statusCode`（协议状态码）可能不一致
3. **字段冗余**：`ApiResponse.msg` 和 `ResponseEntity.statusMessage` 功能重复

## 合并方案

### 方案概述

将 `ApiResponse` 的所有字段合并到 `ResponseEntity` 中，统一状态码管理。

### 合并后的 ResponseEntity 结构

```java
public class ResponseEntity<T> implements Serializable {
    // ========== 协议相关字段 ==========
    /** 协议状态码（HTTP状态码、TCP错误码等） */
    private final int statusCode;

    /** 协议状态消息 */
    @NotNull
    private final String statusMessage;

    /** 响应头 */
    @NotNull
    private final Map<String, String> headers;

    /** 内容类型 */
    @Nullable
    private final String contentType;

    /** 协议类型 */
    @NotNull
    private final String protocol;

    /** 协议特定属性 */
    @NotNull
    private final Map<String, Object> protocolAttributes;

    // ========== 业务响应字段（原 ApiResponse 字段）==========
    /** 业务状态码（200=成功，400=客户端错误，500=服务器错误） */
    private final int businessCode;

    /** 业务消息（支持国际化） */
    @NotNull
    private final String message;

    /** 业务数据 */
    @Nullable
    private final T data;

    /** 错误详情列表 */
    @Nullable
    private final List<ErrorDetail> errors;

    // ========== 其他字段 ==========
    /** 时间戳 */
    private final long timestamp;

    // ========== 内部类 ==========
    public static class ErrorDetail implements Serializable {
        private String code;
        private String message;
        @Nullable
        private List<String> params;
        // ... getters/setters
    }
}
```

### 状态码管理策略

#### 策略 1：业务状态码优先（推荐）

- `businessCode` 作为主要状态码（业务逻辑）
- `statusCode` 作为协议状态码（HTTP 状态码等）
- 默认情况下，`statusCode = businessCode`，但可以独立设置

```java
// 示例
ResponseEntity<User> response = ResponseEntity.ok(user);
// businessCode = 200, statusCode = 200

ResponseEntity<User> response = ResponseEntity.builder()
    .businessCode(400)  // 业务错误码
    .statusCode(500)    // HTTP状态码（服务器内部错误）
    .message("Invalid request")
    .build();
```

#### 策略 2：统一状态码

- 只保留一个状态码字段
- 业务状态码和协议状态码使用同一个值

```java
// 示例
ResponseEntity<User> response = ResponseEntity.ok(user);
// statusCode = 200（既是业务状态码，也是HTTP状态码）
```

**推荐策略 1**，因为：

- 业务状态码和协议状态码的语义不同
- 某些场景下需要区分（例如，业务错误码 400，但 HTTP 状态码 500）

### 字段映射

| 原 ApiResponse 字段 | 合并后的 ResponseEntity 字段 | 说明                   |
| ------------------- | ---------------------------- | ---------------------- |
| `code`              | `businessCode`               | 业务状态码             |
| `msg`               | `message`                    | 业务消息（支持国际化） |
| `data`              | `data`                       | 业务数据（泛型）       |
| `errors`            | `errors`                     | 错误详情列表           |

### 向后兼容性

#### 方案 A：保留 ApiResponse 作为别名（推荐）

```java
/**
 * ApiResponse 已合并到 ResponseEntity
 * 此类保留用于向后兼容，实际是 ResponseEntity 的别名
 *
 * @deprecated 使用 ResponseEntity 替代
 */
@Deprecated
public class ApiResponse<T> {
    // 委托到 ResponseEntity
    private final ResponseEntity<T> entity;

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(ResponseEntity.ok(data));
    }

    // ... 其他方法委托到 ResponseEntity
}
```

#### 方案 B：完全移除 ApiResponse

- 需要修改所有使用 `ApiResponse` 的代码
- 迁移成本较高

**推荐方案 A**，保持向后兼容。

## 实现步骤

### 步骤 1：扩展 ResponseEntity

1. 添加业务响应字段到 `ResponseEntity`
2. 更新 Builder 支持业务字段
3. 添加便捷工厂方法（兼容 `ApiResponse` 的 API）

### 步骤 2：更新 UnifiedExceptionHandler

```java
// 旧代码
public <T> ResponseEntity<ApiResponse<T>> handleApiException(...) {
    ApiResponse<T> apiResponse = ...;
    return new ResponseEntity.Builder<ApiResponse<T>>()
        .statusCode(ex.getHttpStatus())
        .body(apiResponse)
        .build();
}

// 新代码
public <T> ResponseEntity<T> handleApiException(...) {
    return new ResponseEntity.Builder<T>()
        .statusCode(ex.getHttpStatus())
        .businessCode(ex.getBusinessCode().getCode())
        .message(ex.getBusinessCode().getMessageKey())
        .data(null)
        .build();
}
```

### 步骤 3：更新 ResponseWrapperAdvice

```java
// 旧代码
if (result instanceof ApiResponse) {
    return result;
}

// 新代码
if (result instanceof ResponseEntity) {
    return result;
}

// 如果返回值是普通对象，包装为 ResponseEntity
ResponseEntity<Object> response = ResponseEntity.ok(result);
```

### 步骤 4：更新协议扩展

```java
// HttpResponseExtension.toProtocolResponse()
public Object toProtocolResponse(@NotNull ResponseEntity<?> responseEntity) {
    HttpResponseEx.Builder builder = new HttpResponseEx.Builder()
        .statusCode(responseEntity.getStatusCode())  // 使用协议状态码
        .body(serializeToJson(responseEntity))       // 序列化业务响应字段
        .build();
    return builder.build();
}

// 序列化方法
private String serializeToJson(ResponseEntity<?> entity) {
    // 序列化为：{businessCode, message, data, errors}
    Map<String, Object> json = new HashMap<>();
    json.put("code", entity.getBusinessCode());
    json.put("msg", entity.getMessage());
    json.put("data", entity.getData());
    if (entity.getErrors() != null) {
        json.put("errors", entity.getErrors());
    }
    return objectMapper.writeValueAsString(json);
}
```

### 步骤 5：创建 ApiResponse 兼容层

```java
@Deprecated
public class ApiResponse<T> {
    private final ResponseEntity<T> entity;

    public ApiResponse(ResponseEntity<T> entity) {
        this.entity = entity;
    }

    public int getCode() {
        return entity.getBusinessCode();
    }

    public String getMsg() {
        return entity.getMessage();
    }

    public T getData() {
        return entity.getData();
    }

    public List<ErrorDetail> getErrors() {
        return entity.getErrors();
    }

    // 静态工厂方法
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(ResponseEntity.ok(data));
    }

    // ... 其他方法
}
```

## JSON 序列化格式

### 当前格式（ApiResponse）

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {...},
  "errors": [...]
}
```

### 合并后的格式

**选项 1：保持原格式（推荐）**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {...},
  "errors": [...]
}
```

- 客户端无需修改
- 向后兼容

**选项 2：扩展格式**

```json
{
  "statusCode": 200,
  "statusMessage": "OK",
  "code": 200,
  "msg": "操作成功",
  "data": {...},
  "errors": [...],
  "headers": {...}
}
```

- 包含更多信息
- 但可能对客户端不友好

**推荐选项 1**，通过自定义序列化器控制输出字段。

## 优势

1. **消除嵌套**：不再需要 `ResponseEntity<ApiResponse<T>>`
2. **统一状态码管理**：明确业务状态码和协议状态码的职责
3. **简化代码**：减少一层包装，代码更简洁
4. **向后兼容**：通过兼容层保持 API 兼容

## 风险

1. **迁移成本**：需要更新所有使用 `ApiResponse` 的代码
2. **序列化兼容性**：需要确保 JSON 格式不变
3. **测试工作量**：需要全面测试所有协议

## 迁移计划

### 阶段 1：扩展 ResponseEntity（不破坏兼容性）

1. 在 `ResponseEntity` 中添加业务字段
2. 保持 `ApiResponse` 不变
3. 添加转换方法

### 阶段 2：逐步迁移

1. 新代码使用 `ResponseEntity`
2. 旧代码继续使用 `ApiResponse`
3. 提供迁移工具

### 阶段 3：完全迁移

1. 所有代码迁移到 `ResponseEntity`
2. `ApiResponse` 标记为 `@Deprecated`
3. 保留兼容层

### 阶段 4：清理（可选）

1. 移除 `ApiResponse` 类
2. 清理兼容代码

## 总结

合并 `ApiResponse` 到 `ResponseEntity` 是一个合理的重构方案，可以：

- 消除嵌套结构
- 统一状态码管理
- 简化代码

但需要注意：

- 保持向后兼容性
- 明确状态码职责
- 逐步迁移

建议采用**策略 1（业务状态码优先）**和**方案 A（保留 ApiResponse 作为别名）**，确保平滑迁移。
