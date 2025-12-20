# HTTP 处理流程更新说明

## 📋 概述

本文档说明 HTTP 请求处理流程的更新，包括统一实体类（RequestEntity/ResponseEntity）、统一异常处理和统一响应包装的实现。

**最后更新**: 2025.12.17

---

## 更新内容

根据要求，HTTP 请求处理流程已调整为与 TCP 请求处理保持一致，并实现了统一实体类、统一异常处理和统一响应包装：

### ✅ 已完成的调整

1. **修复 protocolType 匹配问题**

   - 将 `HttpExtension.createNetworkMessageEvent()` 中的 `protocolType` 从 `"http"`（小写）改为 `"HTTP"`（大写）
   - 确保与 `NetworkMessageConsumer` 注册的协议类型匹配

2. **保持消息不转换**

   - `HttpExtension.onMessage()` 直接将 `FullHttpRequest` 发布到 Disruptor 队列
   - 不在入口处进行转换和适配

3. **统一处理流程**
   - HTTP 请求处理流程与 TCP 请求处理流程保持一致
   - 都通过 Disruptor 队列进行异步处理

## 当前处理流程

### 1. 消息接收（HttpExtension）

```java
HttpExtension.onMessage(ChannelHandlerContext ctx, Object message)
  ↓
检查消息类型：FullHttpRequest
  ↓
创建 NetworkMessageEvent
  - protocolType: "HTTP" (大写)
  - message: FullHttpRequest (原始对象，不转换)
  ↓
NetworkMessageQueue.publish(event)  // 发布到 Disruptor 队列
```

### 2. 队列分发（NetworkMessageConsumer）

```java
NetworkMessageConsumer.consume(NetworkMessageEvent event)
  ↓
根据 protocolType="HTTP" 查找处理器
  ↓
找到 HttpMessageHandler.handleMessage()
  ↓
调用处理器处理消息
```

### 3. 消息处理（HttpMessageHandler）

```java
HttpMessageHandler.handleMessage(NetworkMessageEvent event)
  ↓
从 event 获取 FullHttpRequest
  ↓
转换为 HttpRequestEx (在这里进行转换)
  ↓
可选：转换为 RequestEntity（通过 ProtocolExtensionRegistry）
  ↓
调用 HttpRequestHandler.handleRequest(HttpRequestEx)
  ├─ Filter 链执行
  ├─ 中间件执行
  ├─ 路由查找（注解驱动）
  ├─ 拦截器 preHandle
  ├─ 控制器方法执行（可能返回 ResponseEntity）
  ├─ ResponseWrapperAdvice 包装（自动包装为 ResponseEntity）
  ├─ 统一异常处理（GlobalExceptionHandler，如果发生异常）
  └─ 拦截器 postHandle
  ↓
返回 HttpResponseEx 或 ResponseEntity
  ↓
转换为 FullHttpResponse（通过 ApiResponseConverter 或 HttpResponseExtension）
  ↓
ctx.writeAndFlush(response)
```

## 关键修改点

### 1. HttpExtension.createNetworkMessageEvent()

**修改前：**

```java
.protocolType("http")  // 小写，无法匹配
```

**修改后：**

```java
.protocolType("HTTP")  // 大写，与注册的协议类型匹配
.message(nettyRequest)  // 直接传递 FullHttpRequest，不进行转换
```

### 2. 处理流程对比

| 阶段             | 修改前        | 修改后                     |
| ---------------- | ------------- | -------------------------- |
| **入口处理**     | 可能进行转换  | 不转换，直接发布           |
| **protocolType** | "http" (小写) | "HTTP" (大写)              |
| **消息对象**     | 可能已转换    | FullHttpRequest (原始对象) |
| **转换时机**     | 入口处        | HttpMessageHandler 中      |

## 与 TCP 处理流程的一致性

### TCP 处理流程

```
TcpExtension.onMessage()
  → 创建 NetworkMessageEvent (protocolType="TCP", message=ByteBuf)
  → 发布到 Disruptor 队列
  → NetworkMessageConsumer 分发到 TcpMessageHandler
  → TcpMessageHandler 处理 ByteBuf
```

### HTTP 处理流程（更新后）

```
HttpExtension.onMessage()
  → 创建 NetworkMessageEvent (protocolType="HTTP", message=FullHttpRequest)
  → 发布到 Disruptor 队列
  → NetworkMessageConsumer 分发到 HttpMessageHandler
  → HttpMessageHandler 处理 FullHttpRequest
```

**一致性：**

- ✅ 都在 Extension 中创建 NetworkMessageEvent
- ✅ 都直接传递原始消息对象（不转换）
- ✅ 都发布到 Disruptor 队列
- ✅ 都通过 NetworkMessageConsumer 分发
- ✅ 都在 Handler 中进行具体处理

## 优势

1. **统一架构**：所有协议都采用相同的异步消息队列架构
2. **延迟转换**：在 Handler 中进行转换，而不是在入口处
3. **协议匹配**：protocolType 大小写匹配，确保正确分发
4. **灵活性**：支持在 Handler 中根据需要进行不同的转换逻辑

## 验证

### 协议类型匹配验证

```java
// HttpExtension 设置
.protocolType("HTTP")  // ✅ 大写

// NetworkMessageConsumer 注册
protocolHandlers.put("HTTP", httpMessageHandler::handleMessage);  // ✅ 大写
protocolHandlers.put("HTTPS", httpMessageHandler::handleMessage);  // ✅ 大写

// 匹配成功 ✅
```

### 消息对象验证

```java
// HttpExtension 发布
.message(nettyRequest)  // FullHttpRequest 原始对象

// HttpMessageHandler 接收
Object message = event.getMessage();
if (message instanceof FullHttpRequest) {  // ✅ 类型匹配
    FullHttpRequest nettyRequest = (FullHttpRequest) message;
    // 在这里进行转换
}
```

## 🆕 最新更新（2025.12.17）

### 统一实体类支持

- ✅ **RequestEntity** - 协议无关的通用请求实体，支持所有协议扩展
- ✅ **ResponseEntity** - 协议无关的通用响应实体，支持业务字段（businessCode、message、errors）
- ✅ **协议扩展机制** - ProtocolExtensionRegistry 支持双向转换（协议特定 ↔ RequestEntity/ResponseEntity）
- ✅ **HTTP 协议扩展** - HttpRequestExtension 和 HttpResponseExtension 已实现

### 统一异常处理

- ✅ **GlobalExceptionHandler** - 协议无关的统一异常处理器
- ✅ **支持 RequestEntity 参数** - 异常处理方法可以接收 RequestEntity 参数
- ✅ **统一返回 ResponseEntity** - 所有异常都转换为 ResponseEntity<ApiResponse<T>> 格式
- ✅ **国际化支持** - I18nMessageHandler 处理异常消息的国际化

### 统一响应包装

- ✅ **ResponseWrapperAdvice** - 自动包装返回值为 ResponseEntity
- ✅ **协议无关** - 支持所有协议，不限于 HTTP
- ✅ **国际化处理** - 自动处理响应消息的国际化

## 总结

HTTP 请求处理流程已成功调整为：

1. **入口不转换**：`HttpExtension.onMessage()` 直接将 `FullHttpRequest` 发布到队列
2. **协议类型匹配**：`protocolType` 设置为 `"HTTP"`（大写），与注册的协议类型匹配
3. **统一处理流程**：与 TCP 等其他协议保持一致的处理流程
4. **延迟转换**：在 `HttpMessageHandler` 中进行 `FullHttpRequest` → `HttpRequestEx` 的转换
5. **统一实体类**：支持 RequestEntity 和 ResponseEntity，协议无关
6. **统一异常处理**：GlobalExceptionHandler 统一处理所有异常，返回 ResponseEntity
7. **统一响应包装**：ResponseWrapperAdvice 自动包装为 ResponseEntity

这样的设计确保了：

- **一致性**：所有协议都采用相同的异步消息队列架构
- **灵活性**：可以在 Handler 中根据需要进行不同的处理逻辑
- **可维护性**：统一的处理流程便于维护和扩展
- **协议无关**：统一实体类支持所有协议，便于扩展
- **统一异常处理**：所有协议使用相同的异常处理逻辑
- **统一响应格式**：所有协议返回统一的响应格式
