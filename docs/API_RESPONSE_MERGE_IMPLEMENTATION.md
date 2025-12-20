# ApiResponse 合并到 ResponseEntity 实现总结

## 已完成的工作

### 1. 扩展 ResponseEntity

已成功将 `ApiResponse` 的业务响应字段合并到 `ResponseEntity` 中：

**新增字段**：

- `businessCode` (int): 业务状态码（200=成功，400=客户端错误，500=服务器错误）
- `message` (String): 业务消息（支持国际化）
- `errors` (List<ErrorDetail>): 错误详情列表

**新增内部类**：

- `ErrorDetail`: 错误详情类（从 `ApiResponse.ErrorDetail` 迁移）

**新增方法**：

- `getBusinessCode()`: 获取业务状态码
- `getMessage()`: 获取业务消息
- `getErrors()`: 获取错误详情列表
- `isBusinessSuccess()`: 判断业务响应是否为成功状态
- `isPartialSuccess()`: 判断业务响应是否为部分成功状态
- `isBusinessError()`: 判断业务响应是否为错误状态
- `addError()`: 添加错误详情（支持链式调用）

### 2. 更新 Builder

**新增 Builder 方法**：

- `businessCode(int)`: 设置业务状态码
- `message(String)`: 设置业务消息
- `errors(List<ErrorDetail>)`: 设置错误详情列表
- `addError(String, String)`: 添加错误详情
- `addError(String, String, List<String>)`: 添加错误详情（带参数）

**新增构造函数**：

- `Builder(ResponseEntity<T>)`: 从现有 ResponseEntity 创建 Builder（用于修改）

### 3. 更新 UnifiedExceptionHandler

**变更**：

- 返回类型从 `ResponseEntity<ApiResponse<T>>` 改为 `ResponseEntity<T>`
- 直接构建 `ResponseEntity`，不再嵌套 `ApiResponse`
- 业务状态码和协议状态码可以独立设置

**示例**：

```java
// 旧代码
ResponseEntity<ApiResponse<T>> response = ...;

// 新代码
ResponseEntity<T> response = new ResponseEntity.Builder<T>()
    .statusCode(500)              // HTTP状态码
    .businessCode(400)             // 业务状态码
    .message("Invalid request")   // 业务消息
    .build();
```

### 4. 更新静态工厂方法

`ResponseEntity.ok()` 等方法现在自动设置业务状态码和消息：

- `businessCode = BusinessCode.SUCCESS.getCode()` (200)
- `message = BusinessCode.SUCCESS.getMessageKey()` ("BUSINESS_SUCCESS")

## 状态码管理策略

采用**业务状态码优先**策略：

1. **默认行为**：

   - 如果未设置 `businessCode`，默认使用 `statusCode`
   - 如果未设置 `message`，默认使用 `statusMessage`

2. **独立设置**：

   - `statusCode`: 协议状态码（HTTP 状态码等）
   - `businessCode`: 业务状态码（业务逻辑状态）

3. **使用场景**：

   ```java
   // 场景1：业务错误，但HTTP状态码是500（服务器内部错误）
   ResponseEntity<User> response = ResponseEntity.builder()
       .statusCode(500)              // HTTP状态码
       .businessCode(400)             // 业务错误码（客户端错误）
       .message("Invalid request")
       .build();

   // 场景2：正常情况，两者一致
   ResponseEntity<User> response = ResponseEntity.ok(user);
   // statusCode = 200, businessCode = 200
   ```

## JSON 序列化格式

合并后的 JSON 格式保持不变（向后兼容）：

```json
{
  "code": 200,           // businessCode
  "msg": "操作成功",      // message
  "data": {...},         // body
  "errors": [...]        // errors
}
```

**注意**：`statusCode`、`statusMessage`、`headers` 等协议字段不会序列化到 JSON 响应体中，它们用于协议扩展转换。

## 向后兼容性

### 当前状态

1. **ApiResponse 类仍然存在**：保持向后兼容
2. **可以逐步迁移**：新代码使用 `ResponseEntity`，旧代码继续使用 `ApiResponse`
3. **转换方法**：可以添加 `ApiResponse` 到 `ResponseEntity` 的转换方法

### 下一步工作

1. **创建 ApiResponse 兼容层**（可选）：

   ```java
   @Deprecated
   public class ApiResponse<T> {
       private final ResponseEntity<T> entity;

       // 委托方法
       public int getCode() {
           return entity.getBusinessCode();
       }
       // ...
   }
   ```

2. **更新所有使用 ApiResponse 的代码**：

   - `ResponseWrapperAdvice`
   - `WebControllerScanner`
   - `ApiResponseConverter`
   - 其他使用 `ApiResponse` 的地方

3. **更新协议扩展**：
   - `HttpResponseExtension.toProtocolResponse()` 需要序列化业务响应字段

## 优势

1. ✅ **消除嵌套结构**：不再需要 `ResponseEntity<ApiResponse<T>>`
2. ✅ **统一状态码管理**：明确业务状态码和协议状态码的职责
3. ✅ **简化代码**：减少一层包装，代码更简洁
4. ✅ **向后兼容**：`ApiResponse` 仍然可用，可以逐步迁移

## 注意事项

1. **状态码语义**：

   - `statusCode`: 协议状态码（HTTP 状态码、TCP 错误码等）
   - `businessCode`: 业务状态码（业务逻辑状态）

2. **序列化**：

   - JSON 响应体只包含业务响应字段（code, msg, data, errors）
   - 协议字段（statusCode, headers 等）用于协议扩展转换

3. **迁移**：
   - 新代码直接使用 `ResponseEntity<T>`
   - 旧代码可以继续使用 `ApiResponse<T>`，逐步迁移

## 总结

已成功将 `ApiResponse` 的业务响应字段合并到 `ResponseEntity` 中，实现了：

- 消除嵌套结构
- 统一状态码管理
- 保持向后兼容

下一步需要：

1. 更新所有使用 `ApiResponse` 的代码
2. 更新协议扩展的序列化逻辑
3. 创建 `ApiResponse` 兼容层（可选）
