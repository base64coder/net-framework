# 多协议请求处理逻辑与统一设计分析

## 📋 概述

本文档详细分析 6 种协议扩展（HTTP、MQTT、TCP、UDP、WebSocket、Custom）从请求到返回的完整处理流程，以及统一异常处理和统一返回设计的必要性与逻辑性。

所有协议均采用**异步消息队列**架构，通过 Disruptor 高性能队列实现消息的异步处理和分发，确保系统的高性能和可扩展性。

**最后更新**: 2025.12.17

**最新更新**：

- ✅ 统一实体类（RequestEntity/ResponseEntity）已实现
- ✅ 统一异常处理（GlobalExceptionHandler）已实现
- ✅ 统一响应包装（ResponseWrapperAdvice）已实现
- ✅ 协议扩展机制（ProtocolExtensionRegistry）已实现

## 完整处理流程

### 1. 连接建立阶段

```
客户端连接
  ↓
HttpExtension.onConnect(ChannelHandlerContext ctx, String clientId)
  ↓
- 记录连接信息
- HTTP 连接处理逻辑
```

**关键代码位置：**

- `extensions/http-extension/src/main/java/com/dtc/http/HttpExtension.java:174`

### 2. 消息接收阶段

```
Netty Channel 接收到 HTTP 消息
  ↓
HttpExtension.onMessage(ChannelHandlerContext ctx, Object message)
  ↓
检查消息类型：FullHttpRequest
  ↓
创建 NetworkMessageEvent
  - eventId: 唯一事件ID
  - protocolType: "HTTP" (大写，与注册的协议类型匹配)
  - message: FullHttpRequest (Netty 原始请求对象，不进行转换)
  - channelContext: ChannelHandlerContext
  - timestamp: 当前时间戳
  ↓
NetworkMessageQueue.publish(event)  // 发布到 Disruptor 队列
```

**关键代码位置：**

- `extensions/http-extension/src/main/java/com/dtc/http/HttpExtension.java:186-215`
- `extensions/http-extension/src/main/java/com/dtc/http/HttpExtension.java:479-502`

### 3. Disruptor 队列处理

```
NetworkMessageQueue (Disruptor RingBuffer)
  ↓
NetworkMessageConsumer.consume(NetworkMessageEvent event)
  ↓
根据 protocolType 分发到对应的处理器
  - "HTTP" →  HttpMessageHandler.handleMessage(event)
  - "HTTPS" → HttpMessageHandler.handleMessage(event)
```

**关键代码位置：**

- `core/src/main/java/com/dtc/core/messaging/NetworkMessageConsumer.java:97-107`
- `core/src/main/java/com/dtc/core/messaging/NetworkMessageConsumer.java:135-147`

### 4. HTTP 消息处理阶段

#### 4.1 消息类型识别

```
HttpMessageHandler.handleMessage(NetworkMessageEvent event)
  ↓
从 event 中获取 message 对象
  ↓
检查消息类型：
  - FullHttpRequest → 继续处理
  - 其他类型 → 记录警告并跳过
```

#### 4.2 转换为 HttpRequestEx

```
HttpMessageHandler.handleMessage()
  ↓
convertToHttpRequestEx(FullHttpRequest nettyRequest)
  ↓
解析 Netty FullHttpRequest：
  - 提取 HTTP 方法 (GET, POST, etc.)
  - 提取 URI 和路径
  - 提取 HTTP 头部
  - 提取查询参数
  - 提取请求体
  - 提取内容类型
  ↓
构建 HttpRequestEx 对象
```

**关键代码位置：**

- `core/src/main/java/com/dtc/core/messaging/handler/HttpMessageHandler.java:38-77`
- `core/src/main/java/com/dtc/core/messaging/handler/HttpMessageHandler.java:82-134`

#### 4.3 请求处理

```
HttpRequestHandler.handleRequest(HttpRequestEx request)
  ↓
执行 Filter 链
  ↓
执行中间件
  ↓
查找路由（注解驱动或路由管理器）
  ↓
执行拦截器 preHandle
  ↓
执行路由处理器
  ├─ 可能返回 ResponseEntity（统一实体类）
  ├─ 可能返回普通对象（自动包装为 ResponseEntity）
  ├─ 可能抛出异常（统一异常处理）
  └─ ResponseWrapperAdvice 拦截并包装返回值
  ↓
执行拦截器 postHandle
  ↓
执行后置中间件
  ↓
返回 HttpResponseEx 或 ResponseEntity
  ↓
如果返回 ResponseEntity：
  ├─ ApiResponseConverter 转换为 HttpResponseEx
  └─ 或 HttpResponseExtension 转换为 HttpResponseEx
```

**关键代码位置：**

- `core/src/main/java/com/dtc/core/network/http/HttpRequestHandler.java:62-116`

#### 4.4 响应转换和发送

```
HttpMessageHandler.handleMessage()
  ↓
convertToNettyResponse(HttpResponseEx response)
  ↓
将 HttpResponseEx 转换为 Netty FullHttpResponse：
  - 设置状态码
  - 设置响应头部
  - 设置响应体
  ↓
ctx.writeAndFlush(nettyResponse)
```

**关键代码位置：**

- `core/src/main/java/com/dtc/core/messaging/handler/HttpMessageHandler.java:169-218`

### 5. 错误处理

#### 5.1 处理异常

```
如果处理过程中发生异常：
  ↓
handleError(NetworkMessageEvent event, Exception error)
  ↓
记录错误日志
  ↓
如果连接仍然活跃：
  └─ 发送 HTTP 错误响应
```

#### 5.2 队列发布失败

```
如果 Disruptor 队列发布失败：
  ↓
HttpExtension.onMessage()
  ↓
sendErrorResponse(ctx, "Service temporarily unavailable")
  ↓
直接发送错误响应到客户端
```

## 消息处理流程图

```
┌─────────────────────────────────────────────────────────────┐
│               HTTP 客户端连接                                  │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         HttpExtension.onConnect()                            │
│         - 记录连接信息                                         │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         客户端发送 HTTP 请求                                   │
│         (Netty FullHttpRequest)                              │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         HttpExtension.onMessage()                             │
│         - 创建 NetworkMessageEvent                            │
│         - protocolType: "HTTP"                                │
│         - message: FullHttpRequest (原始对象，不转换)          │
│         - 发布到 Disruptor 队列                               │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         NetworkMessageQueue (Disruptor)                       │
│         - 高性能异步队列                                     │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         NetworkMessageConsumer.consume()                     │
│         - 根据 protocolType="HTTP" 分发                       │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         HttpMessageHandler.handleMessage()                    │
│         - 从 event 获取 FullHttpRequest                       │
│         - 转换为 HttpRequestEx                               │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         HttpRequestHandler.handleRequest()                    │
│         - Filter 链执行                                       │
│         - 中间件执行                                         │
│         - 路由查找                                           │
│         - 拦截器执行                                         │
│         - 返回 HttpResponseEx                                │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         HttpMessageHandler                                    │
│         - 将 HttpResponseEx 转换为 FullHttpResponse         │
│         - ctx.writeAndFlush(response)                       │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         响应发送到客户端                                       │
└─────────────────────────────────────────────────────────────┘
```

## 关键组件说明

### 1. HttpExtension

- **位置**: `extensions/http-extension/src/main/java/com/dtc/http/HttpExtension.java`
- **职责**: HTTP 扩展入口，处理连接、消息接收、断开连接等事件
- **特点**:
  - 将 `FullHttpRequest` 直接发布到 Disruptor 队列（不进行转换）
  - 设置 `protocolType` 为 `"HTTP"`（大写，与注册的协议类型匹配）

### 2. NetworkMessageQueue

- **位置**: `core/src/main/java/com/dtc/core/messaging/NetworkMessageQueue.java`
- **职责**: Disruptor 队列管理，提供高性能异步消息队列
- **特点**: 支持背压处理、超时机制、拒绝策略

### 3. NetworkMessageConsumer

- **位置**: `core/src/main/java/com/dtc/core/messaging/NetworkMessageConsumer.java`
- **职责**: Disruptor 消费者，从队列中取出消息并分发到对应的协议处理器
- **特点**:
  - 支持重试机制、死信队列、统计信息收集
  - 注册了 `"HTTP"` 和 `"HTTPS"` 协议处理器

### 4. HttpMessageHandler

- **位置**: `core/src/main/java/com/dtc/core/messaging/handler/HttpMessageHandler.java`
- **职责**: HTTP 消息的具体处理逻辑
- **特点**:
  - 接收 `NetworkMessageEvent`，从中获取 `FullHttpRequest`
  - 将 `FullHttpRequest` 转换为 `HttpRequestEx`
  - 调用 `HttpRequestHandler` 处理请求
  - 将 `HttpResponseEx` 转换为 `FullHttpResponse` 并发送

### 5. HttpRequestHandler

- **位置**: `core/src/main/java/com/dtc/core/network/http/HttpRequestHandler.java`
- **职责**: HTTP 请求的核心处理逻辑
- **特点**:
  - 执行 Filter 链
  - 执行中间件
  - 路由查找（支持注解驱动和路由管理器）
  - 执行拦截器
  - 返回 `HttpResponseEx`

## 六种协议处理流程对比分析

### 统一处理架构

所有 6 种协议（HTTP、MQTT、TCP、UDP、WebSocket、Custom）均采用相同的异步消息队列架构：

```
协议扩展层 (Extension Layer)
  ↓
消息接收 → 创建 NetworkMessageEvent → 发布到 Disruptor 队列
  ↓
NetworkMessageConsumer 分发
  ↓
协议处理器层 (Handler Layer)
  ↓
业务处理 → 响应转换 → 发送响应
```

### 各协议处理流程详细对比

| 阶段             | HTTP/HTTPS                            | MQTT                            | TCP                             | UDP                             | WebSocket                        | Custom                          |
| ---------------- | ------------------------------------- | ------------------------------- | ------------------------------- | ------------------------------- | -------------------------------- | ------------------------------- |
| **扩展入口**     | `HttpExtension.onMessage()`           | `MqttExtension.onMessage()`     | `TcpExtension.onMessage()`      | `UdpExtension.onMessage()`      | `WebSocketExtension.onMessage()` | `CustomExtension.onMessage()`   |
| **消息类型**     | `FullHttpRequest`                     | `ByteBuf` / MQTT 消息对象       | `ByteBuf` / `byte[]`            | `DatagramPacket`                | `WebSocketFrame`                 | 自定义类型                      |
| **协议类型标识** | `"HTTP"` / `"HTTPS"`                  | `"MQTT"`                        | `"TCP"`                         | `"UDP"`                         | `"WebSocket"` / `"WS"` / `"WSS"` | `"Custom"`                      |
| **队列发布**     | `NetworkMessageQueue.publish()`       | `NetworkMessageQueue.publish()` | `NetworkMessageQueue.publish()` | `NetworkMessageQueue.publish()` | `NetworkMessageQueue.publish()`  | `NetworkMessageQueue.publish()` |
| **消息处理器**   | `HttpMessageHandler`                  | `MqttMessageHandler`            | `TcpMessageHandler`             | `UdpMessageHandler`             | `WebSocketMessageHandler`        | `CustomMessageHandler`          |
| **消息转换**     | `FullHttpRequest` → `HttpRequestEx`   | `ByteBuf` → MQTT 消息解析       | `ByteBuf` → 自定义协议解析      | `DatagramPacket` → 消息内容提取 | `WebSocketFrame` → 文本/二进制   | 自定义转换逻辑                  |
| **业务处理**     | Filter 链 → 中间件 → 路由 → 拦截器    | MQTT 消息路由 → 订阅管理        | 消息类型分发（心跳/数据/控制）  | 注解驱动处理器查找              | 文本/二进制消息处理              | 自定义业务逻辑                  |
| **响应类型**     | `HttpResponseEx` → `FullHttpResponse` | MQTT 确认消息（PUBACK 等）      | `ByteBuf` 响应                  | `DatagramPacket` 响应           | `WebSocketFrame` 响应            | 自定义响应格式                  |
| **连接特性**     | 无状态（请求-响应）                   | 有状态（连接保持）              | 有状态（长连接）                | 无状态（数据报）                | 有状态（WebSocket 连接）         | 可配置                          |

### 协议特定处理逻辑

#### 1. HTTP/HTTPS 协议

**特点**：

- 无状态协议，每个请求独立处理
- 支持完整的 HTTP 语义（方法、路径、头部、查询参数、请求体）
- 丰富的中间件和拦截器支持

**处理流程**：

```
FullHttpRequest
  ↓
转换为 HttpRequestEx
  ↓
HttpRequestHandler.handleRequest()
  ├─ Filter 链执行
  ├─ 中间件执行
  ├─ 路由查找（注解驱动）
  ├─ 拦截器 preHandle
  ├─ 控制器方法执行
  ├─ 拦截器 postHandle
  └─ 返回 HttpResponseEx
  ↓
转换为 FullHttpResponse
  ↓
发送到客户端
```

#### 2. MQTT 协议

**特点**：

- 发布-订阅模式
- 支持 QoS 级别（0, 1, 2）
- 连接状态管理（CONNECT, DISCONNECT）
- 主题订阅管理

**处理流程**：

```
ByteBuf / MQTT消息对象
  ↓
MqttMessageHandler.handleMessage()
  ↓
解析MQTT消息类型
  ├─ CONNECT → 连接处理
  ├─ PUBLISH → 消息发布和路由
  ├─ SUBSCRIBE → 订阅处理
  ├─ UNSUBSCRIBE → 取消订阅
  ├─ PINGREQ → 心跳响应
  └─ DISCONNECT → 断开连接
  ↓
根据QoS返回确认消息
  ├─ QoS 0 → 无确认
  ├─ QoS 1 → PUBACK
  └─ QoS 2 → PUBREC → PUBREL → PUBCOMP
```

#### 3. TCP 协议

**特点**：

- 面向连接的可靠传输
- 自定义二进制协议格式
- 支持心跳、数据、控制等多种消息类型

**处理流程**：

```
ByteBuf / byte[]
  ↓
TcpMessageHandler.handleMessage()
  ↓
解析消息格式（长度头 + 消息类型 + 消息体）
  ↓
根据消息类型分发
  ├─ 0x01 心跳消息 → 心跳响应
  ├─ 0x02 数据消息 → 业务处理
  ├─ 0x03 控制消息 → 控制逻辑
  └─ 0x04 错误消息 → 错误处理
  ↓
查找注解驱动的处理器（@TcpHandler）
  ↓
构造响应 ByteBuf
  ↓
发送到客户端
```

#### 4. UDP 协议

**特点**：

- 无连接的数据报协议
- 低延迟，适合实时通信
- 需要记录发送方地址

**处理流程**：

```
DatagramPacket
  ↓
UdpMessageHandler.handleMessage()
  ↓
提取发送方地址和消息内容
  ↓
查找注解驱动的处理器（@UdpHandler）
  ↓
处理业务逻辑
  ↓
构造 DatagramPacket 响应
  ↓
发送到发送方地址
```

#### 5. WebSocket 协议

**特点**：

- 全双工通信
- 支持文本和二进制消息
- 连接状态管理

**处理流程**：

```
WebSocketFrame
  ↓
WebSocketMessageHandler.handleMessage()
  ↓
根据帧类型处理
  ├─ TextWebSocketFrame → 文本消息处理
  ├─ BinaryWebSocketFrame → 二进制消息处理
  ├─ CloseWebSocketFrame → 关闭连接
  ├─ PingWebSocketFrame → Pong响应
  └─ PongWebSocketFrame → 心跳确认
  ↓
查找注解驱动的处理器（@WebSocketHandler）
  ↓
构造 WebSocketFrame 响应
  ↓
发送到客户端
```

#### 6. Custom 协议

**特点**：

- 完全自定义的协议实现
- 灵活的消息格式和处理逻辑
- 可配置的连接特性

**处理流程**：

```
自定义消息类型
  ↓
CustomMessageHandler.handleMessage()
  ↓
自定义转换和处理逻辑
  ↓
业务处理
  ↓
自定义响应格式
  ↓
发送到客户端
```

### 关键差异总结

1. **消息类型**：

   - HTTP: `FullHttpRequest`（Netty 对象）
   - MQTT: `ByteBuf` 或 MQTT 消息对象
   - TCP: `ByteBuf` 或 `byte[]`
   - UDP: `DatagramPacket`
   - WebSocket: `WebSocketFrame`
   - Custom: 自定义类型

2. **连接特性**：

   - HTTP: 无状态
   - MQTT/TCP/WebSocket: 有状态（长连接）
   - UDP: 无状态（数据报）
   - Custom: 可配置

3. **处理复杂度**：

   - HTTP: 最复杂（Filter、中间件、路由、拦截器）
   - MQTT: 中等（消息路由、订阅管理）
   - TCP/UDP/WebSocket: 简单（消息分发）
   - Custom: 完全自定义

4. **响应机制**：
   - HTTP: 请求-响应模式
   - MQTT: 发布-订阅 + 确认消息
   - TCP: 请求-响应模式
   - UDP: 请求-响应模式（无连接）
   - WebSocket: 双向通信
   - Custom: 可配置

## 协议类型匹配

### HttpExtension 设置

```java
.protocolType("HTTP")  // 大写，与注册的协议类型匹配
```

### NetworkMessageConsumer 注册

```java
protocolHandlers.put("HTTP", httpMessageHandler::handleMessage);
protocolHandlers.put("HTTPS", httpMessageHandler::handleMessage);
```

**注意**: 协议类型必须匹配（大小写敏感），否则无法分发到正确的处理器。

## 性能特点

1. **异步处理**: 使用 Disruptor 队列实现异步消息处理，提高吞吐量
2. **背压处理**: 队列满时支持多种拒绝策略，防止系统过载
3. **重试机制**: 处理失败时自动重试，提高可靠性
4. **统一架构**: 与 TCP、UDP、WebSocket 等协议处理保持一致

## 扩展点

1. **自定义 Filter**: 可以通过 `FilterRegistry` 注册自定义 Filter
2. **自定义中间件**: 可以通过 `HttpMiddlewareManager` 注册自定义中间件
3. **路由扩展**: 支持注解驱动（`@RestController`）和编程式路由注册
4. **拦截器扩展**: 可以通过 `InterceptorRegistry` 注册自定义拦截器

## 统一异常处理设计

### 设计目标

所有协议统一使用 `UnifiedExceptionHandler` 进行异常处理，确保：

1. **协议无关**：异常处理逻辑不依赖特定协议
2. **统一格式**：所有异常都转换为 `ApiException` 并返回 `ResponseEntity<ApiResponse<T>>`
3. **国际化支持**：异常消息支持多语言
4. **可扩展性**：支持自定义异常类型和处理逻辑

### 统一异常处理流程

```
业务处理过程中发生异常
  ↓
捕获异常（在 HttpRequestHandler 或控制器方法中）
  ↓
GlobalExceptionHandler 处理（协议无关）
  ├─ 如果是 ApiException → 直接处理
  └─ 如果是其他异常 → 转换为 ApiException
  ↓
根据 RequestEntity 解析 Locale（国际化）
  ↓
I18nMessageHandler 处理国际化消息
  ↓
构建 ResponseEntity<T>
  ├─ statusCode: 从 ApiException 获取 HTTP 状态码
  ├─ businessCode: 业务错误码
  ├─ message: 错误消息（已国际化）
  ├─ errors: 错误详情列表
  ├─ contentType: "application/json"
  └─ protocol: 从 RequestEntity 获取协议类型
  ↓
协议扩展层转换为协议特定响应格式
  ├─ HTTP → FullHttpResponse（通过 ApiResponseConverter 或 HttpResponseExtension）
  ├─ TCP → ByteBuf（JSON 序列化）
  ├─ UDP → DatagramPacket（JSON 序列化）
  └─ WebSocket → WebSocketFrame（JSON 序列化）
```

### 统一异常处理的必要性

#### 1. **代码复用性**

**问题**：如果不统一异常处理，每个协议都需要实现自己的异常处理逻辑：

- HTTP 需要处理 HTTP 异常响应
- TCP 需要处理 TCP 错误消息
- UDP 需要处理 UDP 错误数据报
- MQTT 需要处理 MQTT 错误消息
- WebSocket 需要处理 WebSocket 错误帧

**解决方案**：统一异常处理器将异常转换为协议无关的 `ResponseEntity<ApiResponse<T>>`，然后由协议扩展层转换为协议特定格式。

**收益**：

- 减少代码重复（从 6 份异常处理代码减少到 1 份）
- 降低维护成本（只需维护一个异常处理逻辑）
- 提高代码质量（统一的异常处理逻辑更容易测试和优化）

#### 2. **一致性保证**

**问题**：不同协议的异常处理可能导致：

- 错误码不一致
- 错误消息格式不统一
- 国际化处理不一致

**解决方案**：统一使用 `ApiException` 和 `ApiResponse`，确保：

- 所有协议使用相同的错误码体系（`BusinessCode`）
- 所有协议使用相同的响应格式（`ApiResponse`）
- 所有协议使用相同的国际化机制（`I18nMessageHandler`）

**收益**：

- 客户端可以统一处理所有协议的异常
- 错误码和消息格式保持一致
- 国际化支持统一

#### 3. **可维护性**

**问题**：分散的异常处理逻辑导致：

- 修改异常处理逻辑需要修改多个地方
- 新增异常类型需要在多个协议中实现
- 异常处理逻辑的测试成本高

**解决方案**：集中式异常处理，所有异常处理逻辑在一个地方。

**收益**：

- 修改异常处理逻辑只需修改一个地方
- 新增异常类型只需在统一处理器中添加
- 异常处理逻辑的测试更简单

#### 4. **可扩展性**

**问题**：分散的异常处理逻辑难以扩展：

- 添加新的异常处理逻辑需要在多个协议中实现
- 添加新的异常类型需要在多个协议中支持

**解决方案**：统一异常处理器支持：

- 自定义异常类型（通过 `ApiException` 扩展）
- 自定义异常处理逻辑（通过 `UnifiedExceptionHandler` 扩展）
- 协议特定的异常转换（通过 `ProtocolResponseExtension` 实现）

**收益**：

- 易于添加新的异常类型和处理逻辑
- 支持协议特定的异常处理需求
- 保持扩展的灵活性

### 统一异常处理的逻辑性

#### 1. **异常处理层次**

```
业务层异常
  ↓
统一异常处理器（UnifiedExceptionHandler）
  ├─ 异常类型识别
  ├─ 异常转换（转换为 ApiException）
  ├─ 国际化处理
  └─ 响应构建
  ↓
协议扩展层（ProtocolResponseExtension）
  ├─ 将 ResponseEntity 转换为协议特定格式
  └─ 发送响应
```

#### 2. **异常处理策略**

- **业务异常**：转换为 `ApiException`，返回业务错误码和消息
- **系统异常**：转换为 `ApiException`，返回系统错误码和消息
- **未知异常**：转换为 `ApiException`，返回通用错误码和消息

#### 3. **国际化处理**

- 从 `RequestEntity` 中解析 `Accept-Language` 头部
- 使用 `I18nMessageHandler` 处理异常消息的国际化
- 支持多语言错误消息

## 统一返回设计

### 设计目标

所有协议统一使用 `ApiResponse<T>` 和 `ResponseEntity<T>` 进行响应包装，确保：

1. **协议无关**：响应格式不依赖特定协议
2. **统一格式**：所有响应都使用 `ApiResponse` 格式
3. **类型安全**：使用泛型确保类型安全
4. **可扩展性**：支持协议特定的响应属性

### 统一返回格式

**ResponseEntity 结构**：

```java
ResponseEntity<T> {
    int statusCode;              // HTTP 状态码（200, 404, 500 等）
    String statusMessage;        // HTTP 状态消息（"OK", "Not Found" 等）
    int businessCode;            // 业务状态码（200=成功，其他=业务错误）
    String message;              // 提示信息（支持国际化）
    T body;                      // 业务数据对象
    List<ErrorDetail> errors;    // 错误详情列表（可选）
    String contentType;          // 内容类型（"application/json"）
    String protocol;              // 协议类型（"HTTP", "TCP", "UDP" 等）
    Map<String, Object> protocolAttributes;  // 协议特定属性
}
```

**序列化后的 JSON 格式**（通过 ApiResponseConverter）：

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {...},
  "errors": [...]
}
```

**字段说明**：

- `code`: 业务状态码（200=成功，4xx=客户端错误，5xx=服务器错误，505=部分成功）
- `msg`: 提示信息（支持国际化）
- `data`: 数据对象
- `errors`: 错误详情列表（可选，用于批量操作或验证错误）

### 统一返回处理流程

```
业务处理返回结果
  ↓
ResponseWrapperAdvice 拦截（所有协议，通过 AOP）
  ├─ 如果返回类型是 ResponseEntity → 处理国际化后返回
  └─ 如果返回类型是其他类型 → 包装为 ResponseEntity
  ↓
处理国际化（I18nMessageHandler）
  ├─ 从 RequestEntity 解析 Locale
  └─ 处理响应消息的国际化
  ↓
构建 ResponseEntity<T>
  ├─ statusCode: 200（成功）或从异常获取
  ├─ businessCode: 业务状态码（成功时为 200）
  ├─ message: 提示消息（已国际化）
  ├─ body: 业务数据
  ├─ errors: 错误详情（可选）
  ├─ contentType: "application/json"
  └─ protocol: 从 RequestEntity 获取协议类型
  ↓
协议扩展层转换为协议特定响应格式
  ├─ HTTP → FullHttpResponse（通过 ApiResponseConverter 或 HttpResponseExtension）
  ├─ TCP → ByteBuf（JSON 序列化）
  ├─ UDP → DatagramPacket（JSON 序列化）
  └─ WebSocket → WebSocketFrame（JSON 序列化）
```

### 统一返回设计的必要性

#### 1. **客户端统一处理**

**问题**：不同协议的响应格式不一致，客户端需要：

- 为每个协议实现不同的响应解析逻辑
- 处理不同协议的响应格式差异
- 维护多套响应处理代码

**解决方案**：统一使用 `ApiResponse` 格式，所有协议返回相同的响应结构。

**收益**：

- 客户端可以统一处理所有协议的响应
- 减少客户端代码重复
- 提高客户端开发效率

#### 2. **响应格式一致性**

**问题**：不同协议的响应格式可能导致：

- 成功/失败判断逻辑不一致
- 错误信息格式不统一
- 数据格式不统一

**解决方案**：统一使用 `ApiResponse`，确保：

- 所有协议使用相同的成功/失败判断逻辑（`code` 字段）
- 所有协议使用相同的错误信息格式（`msg` 和 `errors` 字段）
- 所有协议使用相同的数据格式（`data` 字段）

**收益**：

- 客户端可以统一判断请求成功/失败
- 错误信息格式一致，便于处理
- 数据格式统一，便于解析

#### 3. **国际化支持**

**问题**：不同协议的响应消息国际化处理不一致。

**解决方案**：统一使用 `I18nMessageHandler` 处理响应消息的国际化。

**收益**：

- 所有协议支持统一的国际化机制
- 响应消息可以根据客户端语言自动切换
- 国际化处理逻辑集中，易于维护

#### 4. **类型安全**

**问题**：不同协议的响应类型不一致，容易导致类型错误。

**解决方案**：使用泛型 `ApiResponse<T>` 和 `ResponseEntity<T>`，确保类型安全。

**收益**：

- 编译时类型检查，减少运行时错误
- IDE 支持更好，开发体验更佳
- 代码可读性更高

### 统一返回设计的逻辑性

#### 1. **响应包装层次**

```
业务层返回结果
  ↓
ResponseWrapperAdvice（HTTP协议）
  ├─ 自动包装为 ApiResponse
  └─ 支持国际化处理
  ↓
协议扩展层（ProtocolResponseExtension）
  ├─ 将 ResponseEntity 转换为协议特定格式
  └─ 序列化处理（JSON/二进制等）
  ↓
网络层发送响应
```

#### 2. **响应类型转换**

- **HTTP 协议**：`ResponseEntity<ApiResponse<T>>` → `FullHttpResponse`
- **TCP 协议**：`ResponseEntity<ApiResponse<T>>` → `ByteBuf`（JSON 序列化）
- **UDP 协议**：`ResponseEntity<ApiResponse<T>>` → `DatagramPacket`（JSON 序列化）
- **WebSocket 协议**：`ResponseEntity<ApiResponse<T>>` → `WebSocketFrame`（JSON 序列化）
- **MQTT 协议**：`ResponseEntity<ApiResponse<T>>` → MQTT 消息（JSON 序列化）

#### 3. **协议特定属性**

通过 `ResponseEntity` 的 `protocolAttributes` 字段支持协议特定的响应属性：

- HTTP: `statusCode`, `statusMessage`, `headers`
- TCP: `channelId`, `messageType`
- UDP: `senderAddress`
- WebSocket: `frameType`
- MQTT: `qos`, `topic`

## 总结

### 统一架构的优势

1. **代码复用性**：

   - 所有协议共享相同的异常处理和响应包装逻辑
   - 减少代码重复，降低维护成本

2. **一致性保证**：

   - 所有协议使用相同的异常格式和响应格式
   - 客户端可以统一处理所有协议

3. **可维护性**：

   - 异常处理和响应包装逻辑集中，易于维护
   - 修改逻辑只需修改一个地方

4. **可扩展性**：

   - 支持协议特定的扩展需求
   - 易于添加新的协议支持

5. **类型安全**：
   - 使用泛型确保类型安全
   - 编译时类型检查，减少运行时错误

### 处理流程总结

所有 6 种协议的处理流程保持一致：

1. **消息接收** → 协议扩展层接收消息，创建 `NetworkMessageEvent`
2. **队列发布** → 发布到 Disruptor 队列进行异步处理
3. **队列分发** → `NetworkMessageConsumer` 根据协议类型分发到对应的处理器
4. **消息处理** → 协议处理器处理消息，转换为协议特定请求对象
5. **可选转换** → 转换为 `RequestEntity`（统一实体类，通过 ProtocolExtensionRegistry）
6. **业务处理** → 执行业务逻辑，可能返回 `ResponseEntity` 或普通对象
7. **响应包装** → `ResponseWrapperAdvice` 自动包装返回值为 `ResponseEntity`
8. **异常处理** → `GlobalExceptionHandler` 统一处理异常，返回 `ResponseEntity<T>`
9. **国际化处理** → `I18nMessageHandler` 处理响应消息的国际化
10. **响应转换** → 协议扩展层将 `ResponseEntity` 转换为协议特定格式
11. **响应发送** → 发送响应到客户端

这种设计确保了：

- **统一性**: 所有协议都通过 Disruptor 队列进行异步处理
- **一致性**: 所有协议使用相同的异常处理和响应格式
- **协议无关**: 统一实体类（RequestEntity/ResponseEntity）支持所有协议
- **灵活性**: 支持协议特定的扩展需求
- **可维护性**: 异常处理和响应包装逻辑集中，易于维护
- **可扩展性**: 易于添加新的协议支持
- **国际化**: 统一支持多语言消息

## 统一架构流程图

### 完整处理流程（包含异常处理和响应包装）

```
┌─────────────────────────────────────────────────────────────────┐
│                    客户端请求（6种协议）                           │
│  HTTP / MQTT / TCP / UDP / WebSocket / Custom                   │
└──────────────────────┬──────────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────────┐
│              协议扩展层 (Extension Layer)                        │
│  HttpExtension / MqttExtension / TcpExtension / ...            │
│  - onMessage() 接收消息                                          │
│  - 创建 NetworkMessageEvent                                      │
│  - protocolType: "HTTP" / "MQTT" / "TCP" / ...                   │
│  - message: 原始消息对象（不转换）                                │
└──────────────────────┬──────────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────────┐
│              NetworkMessageQueue (Disruptor)                     │
│  - 高性能异步队列                                                │
│  - 支持背压处理                                                  │
│  - 支持超时机制                                                  │
└──────────────────────┬──────────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────────┐
│         NetworkMessageConsumer (队列消费者)                      │
│  - 根据 protocolType 分发                                        │
│  - 支持重试机制                                                  │
│  - 支持死信队列                                                  │
└──────────────────────┬──────────────────────────────────────────┘
                       │
        ┌──────────────┼──────────────┐
        │              │              │
        ▼              ▼              ▼
┌──────────────┐ ┌──────────────┐ ┌──────────────┐
│HttpMessage   │ │MqttMessage   │ │TcpMessage    │
│Handler       │ │Handler       │ │Handler       │
└──────┬───────┘ └──────┬───────┘ └──────┬───────┘
       │                │                │
       │ 转换为协议特定请求对象            │
       │ 可选：转换为 RequestEntity        │
       └────────────────┼────────────────┘
                        │
                        ▼
┌─────────────────────────────────────────────────────────────────┐
│              业务处理层 (Business Layer)                         │
│  - 控制器方法执行（@RestController, @MessageHandler）            │
│  - 可能返回 ResponseEntity（统一实体类）                          │
│  - 可能返回普通对象（自动包装为 ResponseEntity）                  │
│  - 可能抛出异常（统一异常处理）                                  │
└──────────────────────┬──────────────────────────────────────────┘
                       │
        ┌──────────────┴──────────────┐
        │                             │
        ▼                             ▼
┌──────────────┐            ┌──────────────────────┐
│  正常返回    │            │   异常发生            │
│  业务结果    │            │                      │
└──────┬───────┘            └──────┬───────────────┘
       │                          │
       │                          ▼
       │            ┌──────────────────────────────────┐
       │            │  GlobalExceptionHandler           │
       │            │  (协议无关的统一异常处理器)        │
       │            │  - 捕获异常                       │
       │            │  - 转换为 ApiException           │
       │            │  - 国际化处理（I18nMessageHandler）│
       │            │  - 构建 ResponseEntity<T>        │
       │            └──────┬───────────────────────────┘
       │                   │
       │                   ▼
       │     ┌─────────────────────────────┐
       │     │ ResponseEntity<T>            │
       │     │ - statusCode, businessCode   │
       │     │ - message, body, errors      │
       │     │ - protocol, contentType      │
       │     └──────┬──────────────────────┘
       │            │
       └────────────┼────────────┐
                    │            │
                    ▼            ▼
┌─────────────────────────────────────────────────────────────────┐
│          ResponseWrapperAdvice (所有协议，通过 AOP)              │
│  - 如果返回 ResponseEntity → 处理国际化后返回                    │
│  - 如果返回普通对象 → 包装为 ResponseEntity                      │
│  - 国际化处理（I18nMessageHandler）                             │
└──────────────────────┬──────────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────────┐
│     协议扩展层 (ProtocolResponseExtension)                        │
│  - 将 ResponseEntity 转换为协议特定格式                         │
│  - HTTP → FullHttpResponse (通过 ApiResponseConverter)          │
│  - TCP → ByteBuf (JSON 序列化)                                   │
│  - UDP → DatagramPacket (JSON 序列化)                            │
│  - WebSocket → WebSocketFrame (JSON 序列化)                      │
│  - MQTT → MQTT消息 (JSON 序列化)                                 │
└──────────────────────┬──────────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────────┐
│                    响应发送到客户端                              │
└─────────────────────────────────────────────────────────────────┘
```

### 统一异常处理流程

```
业务处理过程中发生异常
  ↓
┌─────────────────────────────────────────────────────────────────┐
│              GlobalExceptionHandler                             │
│  (协议无关的统一异常处理器)                                       │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │ 1. 异常类型识别                                            │  │
│  │    - ApiException → 直接处理                               │  │
│  │    - 其他异常 → 转换为 ApiException                        │  │
│  └──────────────────────────────────────────────────────────┘  │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │ 2. 国际化处理                                             │  │
│  │    - 从 RequestEntity 解析 Locale（Accept-Language）      │  │
│  │    - I18nMessageHandler 处理消息国际化                     │  │
│  └──────────────────────────────────────────────────────────┘  │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │ 3. 构建 ResponseEntity<T>                                │  │
│  │    - statusCode: 从 ApiException 获取 HTTP 状态码         │  │
│  │    - businessCode: 业务错误码                             │  │
│  │    - message: 错误消息（已国际化）                        │  │
│  │    - errors: 错误详情列表                                 │  │
│  │    - contentType: "application/json"                       │  │
│  │    - protocol: 从 RequestEntity 获取协议类型               │  │
│  └──────────────────────────────────────────────────────────┘  │
└──────────────────────┬──────────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────────┐
│     协议扩展层转换为协议特定格式                                   │
│  - HTTP → FullHttpResponse (通过 ApiResponseConverter)         │
│  - TCP → ByteBuf (JSON 序列化的错误响应)                        │
│  - UDP → DatagramPacket (JSON 序列化的错误响应)                  │
│  - WebSocket → WebSocketFrame (JSON 序列化的错误响应)           │
│  - MQTT → MQTT错误消息 (JSON 序列化)                             │
└──────────────────────┬──────────────────────────────────────────┘
                       │
                       ▼
                发送错误响应到客户端
```

### 统一返回包装流程

```
业务处理返回结果
  ↓
┌─────────────────────────────────────────────────────────────────┐
│          ResponseWrapperAdvice (所有协议，通过 AOP)             │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │ 1. 检查返回类型                                            │  │
│  │    - 如果是 ResponseEntity → 处理国际化后返回              │  │
│  │    - 如果是其他类型 → 包装为 ResponseEntity                │  │
│  └──────────────────────────────────────────────────────────┘  │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │ 2. 国际化处理                                             │  │
│  │    - 从 RequestEntity 解析 Locale（Accept-Language）      │  │
│  │    - I18nMessageHandler 处理消息国际化                     │  │
│  └──────────────────────────────────────────────────────────┘  │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │ 3. 构建 ResponseEntity<T>                                 │  │
│  │    - statusCode: 200 (成功)                               │  │
│  │    - businessCode: 200 (业务成功码)                        │  │
│  │    - message: 提示消息（已国际化）                         │  │
│  │    - body: 业务数据对象                                    │  │
│  │    - contentType: "application/json"                       │  │
│  │    - protocol: 从 RequestEntity 获取协议类型               │  │
│  └──────────────────────────────────────────────────────────┘  │
└──────────────────────┬──────────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────────┐
│     协议扩展层转换为协议特定格式                                   │
│  - HTTP → FullHttpResponse (通过 ApiResponseConverter)         │
│  - TCP → ByteBuf (JSON 序列化的 ResponseEntity)                 │
│  - UDP → DatagramPacket (JSON 序列化的 ResponseEntity)           │
│  - WebSocket → WebSocketFrame (JSON 序列化的 ResponseEntity)     │
│  - MQTT → MQTT消息 (JSON 序列化的 ResponseEntity)                │
└──────────────────────┬──────────────────────────────────────────┘
                       │
                       ▼
                发送成功响应到客户端
```

## 关键设计决策

### 1. 为什么使用 Disruptor 队列？

- **高性能**：Disruptor 是高性能的并发框架，适合高吞吐量场景
- **低延迟**：无锁设计，减少线程切换开销
- **背压处理**：支持队列满时的拒绝策略，防止系统过载
- **统一架构**：所有协议使用相同的队列机制，便于管理和监控

### 2. 为什么统一异常处理？

- **代码复用**：避免每个协议重复实现异常处理逻辑
- **一致性**：确保所有协议的异常格式和处理方式一致
- **可维护性**：集中管理异常处理逻辑，易于维护和扩展
- **国际化**：统一支持多语言异常消息

### 3. 为什么统一返回格式？

- **客户端统一处理**：客户端可以统一处理所有协议的响应
- **格式一致性**：所有协议使用相同的响应格式
- **类型安全**：使用泛型确保类型安全
- **国际化支持**：统一支持多语言响应消息

### 4. 为什么使用协议扩展机制？

- **灵活性**：支持协议特定的扩展需求
- **可扩展性**：易于添加新的协议支持
- **解耦**：协议特定逻辑与核心逻辑分离
- **可测试性**：协议扩展可以独立测试

### 5. 为什么使用统一实体类（RequestEntity/ResponseEntity）？

- **协议无关**：所有协议使用相同的实体类，便于统一处理
- **类型安全**：使用泛型确保类型安全
- **可扩展性**：通过 `protocolAttributes` 支持协议特定属性
- **双向转换**：支持协议特定请求 ↔ RequestEntity 双向转换

### 6. 为什么使用统一异常处理（GlobalExceptionHandler）？

- **代码复用**：避免每个协议重复实现异常处理逻辑
- **一致性**：确保所有协议的异常格式和处理方式一致
- **可维护性**：集中管理异常处理逻辑，易于维护和扩展
- **国际化**：统一支持多语言异常消息

### 7. 为什么使用统一响应包装（ResponseWrapperAdvice）？

- **自动化**：自动包装返回值为 ResponseEntity，无需手动处理
- **协议无关**：支持所有协议，不限于 HTTP
- **国际化**：自动处理响应消息的国际化
- **一致性**：确保所有协议返回统一的响应格式
