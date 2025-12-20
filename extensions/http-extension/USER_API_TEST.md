# User API 测试指南

## 📋 概述

本文档说明如何测试 User API，验证请求流程是否经过 Disruptor 处理器，并最终到达 HttpMessageHandler 完成处理。

## 🗄️ 数据库准备

### 1. 创建 users 表

在使用 User API 之前，需要先创建数据库表。根据你使用的数据库类型，执行相应的 SQL：

#### H2 数据库（内存数据库）

```sql
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL
);
```

#### MySQL 数据库

```sql
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL
);
```

#### PostgreSQL 数据库

```sql
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL
);
```

### 2. 插入测试数据（可选）

```sql
INSERT INTO users (name, email) VALUES
    ('John Doe', 'john@example.com'),
    ('Jane Smith', 'jane@example.com');
```

## 🚀 启动服务器

```bash
# 编译项目
mvn clean install

# 运行主类
java -cp target/classes com.dtc.core.NetworkService
```

## 📝 API 测试

### 1. 获取用户列表

```bash
curl http://localhost:8080/api/users
```

**预期响应**:

```json
{
  "users": [
    {
      "id": 1,
      "name": "John Doe",
      "email": "john@example.com"
    }
  ],
  "total": 1
}
```

### 2. 获取单个用户

```bash
curl http://localhost:8080/api/users/1
```

**预期响应**:

```json
{
  "id": 1,
  "name": "John Doe",
  "email": "john@example.com"
}
```

### 3. 创建用户

```bash
curl -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{"name":"Alice Johnson","email":"alice@example.com"}'
```

**预期响应**:

```json
{
  "id": 2,
  "name": "Alice Johnson",
  "email": "alice@example.com"
}
```

### 4. 更新用户

```bash
curl -X PUT http://localhost:8080/api/users/1 \
  -H "Content-Type: application/json" \
  -d '{"name":"John Updated","email":"john.updated@example.com"}'
```

**预期响应**:

```json
{
  "id": 1,
  "name": "John Updated",
  "email": "john.updated@example.com"
}
```

### 5. 删除用户

```bash
curl -X DELETE http://localhost:8080/api/users/1
```

## 🔍 验证请求流程

### 1. 检查日志输出

启动服务器后，观察日志输出，应该能看到以下关键日志：

#### 控制器扫描日志

```
INFO  - Scanning for @RestController annotated controllers...
INFO  - ✅ Scanned and registered 1 controllers with 5 handler methods
INFO  - Controller scanning completed
```

#### HTTP 请求处理日志

```
INFO  - GET /api/users/1 - Getting user
DEBUG - Finding user by id: 1
```

#### Disruptor 处理日志（如果启用）

```
DEBUG - HTTP message published to Disruptor queue: <event-id>
DEBUG - Processing HTTP message: <event-id>
```

### 2. 请求流程验证点

1. **HTTP 请求接收**: 检查 Netty 是否接收到请求
2. **Disruptor 队列**: 检查消息是否发布到 Disruptor 队列
3. **消息处理器**: 检查 HttpMessageHandler 是否处理消息
4. **路由匹配**: 检查路由是否匹配到 UserController
5. **方法调用**: 检查控制器方法是否被调用
6. **响应返回**: 检查响应是否正确返回

### 3. 日志级别配置

为了看到详细的请求流程日志，确保日志级别设置为 DEBUG：

```properties
# logback.xml 或 log4j2.xml
<logger name="com.dtc.core.network.http" level="DEBUG"/>
<logger name="com.dtc.core.messaging" level="DEBUG"/>
<logger name="com.dtc.http" level="DEBUG"/>
```

## 🐛 故障排查

### 问题 1: 404 Not Found

**可能原因**:

- 控制器没有被扫描到
- 路由路径不匹配

**解决方案**:

- 检查启动日志，确认控制器是否被扫描
- 确认 `@RestController` 和 `@RequestMapping` 注解正确
- 确认控制器类在 `com` 包下

### 问题 2: 500 Internal Server Error

**可能原因**:

- 数据库连接失败
- 表不存在
- 依赖注入失败

**解决方案**:

- 检查数据库配置
- 确认 users 表已创建
- 检查启动日志中的错误信息

### 问题 3: 数据库操作失败

**可能原因**:

- 表结构不匹配
- 主键生成策略问题

**解决方案**:

- 确认表结构与实体类匹配
- 确认主键字段配置正确（`@Id(keyType = Id.KeyType.AUTO)`）

## 📊 性能监控

### 1. Disruptor 队列监控

观察 Disruptor 队列的深度和处理速度：

- 队列深度应该保持在较低水平
- 处理延迟应该很小

### 2. HTTP 请求处理时间

监控 HTTP 请求的处理时间：

- 从接收到响应的时间
- 各个处理阶段的耗时

## ✅ 验证清单

- [ ] 服务器成功启动
- [ ] 控制器被正确扫描和注册
- [ ] 数据库连接正常
- [ ] users 表已创建
- [ ] GET /api/users 返回用户列表
- [ ] GET /api/users/{id} 返回单个用户
- [ ] POST /api/users 成功创建用户
- [ ] PUT /api/users/{id} 成功更新用户
- [ ] DELETE /api/users/{id} 成功删除用户
- [ ] 日志显示请求经过 Disruptor 处理器
- [ ] 日志显示请求到达 HttpMessageHandler
- [ ] 响应正确返回 JSON 格式数据

---

_测试完成后，请检查日志确认请求流程是否按预期工作。_
