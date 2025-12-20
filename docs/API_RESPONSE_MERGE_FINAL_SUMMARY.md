# ApiResponse 合并到 ResponseEntity - 最终总结

## ✅ 完成状态

所有相关代码已成功更新，`ApiResponse` 的业务响应字段已合并到 `ResponseEntity` 中。

## 📋 已更新的文件清单

### 1. 核心实体类

- ✅ `core/src/main/java/com/dtc/core/network/ResponseEntity.java`
  - 添加业务响应字段：`businessCode`、`message`、`errors`
  - 添加 `ErrorDetail` 内部类
  - 更新 Builder 和工具方法

### 2. 异常处理

- ✅ `core/src/main/java/com/dtc/core/network/exception/UnifiedExceptionHandler.java`
  - 返回类型改为 `ResponseEntity<T>`
  - 直接构建 `ResponseEntity`，不再嵌套

### 3. 响应处理组件

- ✅ `core/src/main/java/com/dtc/core/network/advice/ResponseWrapperAdvice.java`

  - 更新为处理 `ResponseEntity`（已合并业务字段）
  - 支持向后兼容 `ApiResponse`

- ✅ `core/src/main/java/com/dtc/core/web/i18n/I18nMessageHandler.java`

  - 添加 `processResponseEntity()` 方法
  - 支持 `ResponseEntity` 的国际化处理

- ✅ `core/src/main/java/com/dtc/core/web/response/ApiResponseConverter.java`

  - 添加 `convert(ResponseEntity, Locale)` 方法
  - 序列化业务响应字段为 JSON

- ✅ `core/src/main/java/com/dtc/core/web/WebControllerScanner.java`
  - 更新 `handleReturnValue()` 处理新的 `ResponseEntity` 结构

### 4. 协议扩展

- ✅ `core/src/main/java/com/dtc/core/network/http/HttpResponseExtension.java`
  - 更新 `toProtocolResponse()` 序列化业务响应字段
  - 更新 `fromProtocolResponse()` 解析业务响应字段

## 🎯 关键设计决策

### 1. 状态码管理

**双状态码设计**：

- `statusCode`: 协议状态码（HTTP 状态码、TCP 错误码等）
- `businessCode`: 业务状态码（业务逻辑状态）

**默认行为**：

- 如果未设置 `businessCode`，默认使用 `statusCode`
- 如果未设置 `message`，默认使用 `statusMessage`

**使用场景**：

```java
// 正常情况：两者一致
ResponseEntity<User> response = ResponseEntity.ok(user);
// statusCode = 200, businessCode = 200

// 特殊情况：业务错误，但HTTP状态码是500
ResponseEntity<User> response = ResponseEntity.builder()
    .statusCode(500)              // HTTP状态码（服务器内部错误）
    .businessCode(400)             // 业务错误码（客户端错误）
    .message("Invalid request")
    .build();
```

### 2. JSON 序列化格式

**保持向后兼容**：

```json
{
  "code": 200,           // businessCode
  "msg": "操作成功",      // message
  "data": {...},         // body
  "errors": [...]        // errors
}
```

**注意**：

- 协议字段（`statusCode`、`statusMessage`、`headers`）不会序列化到 JSON 响应体
- 这些字段用于协议扩展转换（如 HTTP 响应头）

### 3. 向后兼容性

**完全兼容**：

1. `ApiResponse` 类仍然存在，可以继续使用
2. `I18nMessageHandler` 同时支持 `ApiResponse` 和 `ResponseEntity`
3. `ApiResponseConverter` 同时支持 `ApiResponse` 和 `ResponseEntity`
4. JSON 格式保持不变，客户端无需修改

## 📝 使用示例

### 新代码（推荐）

```java
@RestController
public class UserController {

    @GetMapping("/{id}")
    public ResponseEntity<User> getUser(@PathVariable Long id) {
        User user = userService.findById(id);
        if (user == null) {
            throw new ApiException(BusinessCode.NOT_FOUND, id);
        }
        return ResponseEntity.ok(user);
    }

    @PostMapping
    public ResponseEntity<User> createUser(@RequestBody UserRequest request) {
        User user = userService.create(request);
        return ResponseEntity.created(user);
    }
}
```

### 异常处理

```java
// UnifiedExceptionHandler 自动处理
try {
    // 业务逻辑
} catch (ApiException ex) {
    // 自动转换为 ResponseEntity<T>
    // businessCode = ex.getBusinessCode().getCode()
    // statusCode = ex.getHttpStatus()
}
```

### 国际化

```java
// 自动处理国际化
ResponseEntity<User> response = ResponseEntity.ok(user);
// message 字段会根据 Accept-Language 头自动国际化
```

## 🔄 迁移路径

### 阶段 1：新代码使用 ResponseEntity（当前）

- ✅ 新代码直接使用 `ResponseEntity<T>`
- ✅ 旧代码继续使用 `ApiResponse<T>`
- ✅ 两者可以共存

### 阶段 2：逐步迁移（可选）

- 将旧代码逐步迁移到 `ResponseEntity<T>`
- 提供迁移工具和文档

### 阶段 3：完全迁移（可选）

- 所有代码迁移到 `ResponseEntity<T>`
- `ApiResponse` 标记为 `@Deprecated`
- 保留兼容层

## ⚠️ 注意事项

1. **类型转换**：

   - `ApiResponse.ErrorDetail` 和 `ResponseEntity.ErrorDetail` 是不同的类
   - 需要显式转换（已在 `ResponseWrapperAdvice` 中处理）

2. **序列化**：

   - JSON 响应体只包含业务响应字段
   - 协议字段用于协议扩展转换

3. **国际化**：
   - `ResponseEntity` 的国际化通过 `I18nMessageHandler.processResponseEntity()` 处理
   - `ApiResponse` 的国际化通过 `I18nMessageHandler.processResponse()` 处理（向后兼容）

## 📊 优势总结

1. ✅ **消除嵌套结构**：不再需要 `ResponseEntity<ApiResponse<T>>`
2. ✅ **统一状态码管理**：明确业务状态码和协议状态码的职责
3. ✅ **简化代码**：减少一层包装，代码更简洁
4. ✅ **向后兼容**：`ApiResponse` 仍然可用，可以逐步迁移
5. ✅ **类型安全**：使用泛型确保类型安全

## 🎉 总结

已成功完成 `ApiResponse` 合并到 `ResponseEntity` 的所有工作：

- ✅ 核心实体类更新
- ✅ 异常处理更新
- ✅ 响应处理组件更新
- ✅ 协议扩展更新
- ✅ 国际化处理更新
- ✅ 向后兼容性保持

**系统现在可以正常工作**，新代码建议直接使用 `ResponseEntity<T>`，旧代码可以继续使用 `ApiResponse<T>` 并逐步迁移。
