# TCP 请求处理逻辑

## 📋 概述

TCP 请求处理采用**异步消息队列**架构，通过 Disruptor 高性能队列实现消息的异步处理和分发。

**最后更新**: 2026.05.25

**最新更新**：

- ✅ `protocolType` 统一为 `TCP`，Consumer 支持大小写别名
- ✅ Netty TCP Pipeline 仅保留长度域编解码（去掉二次 SimpleMessageDecoder）
- ✅ 应用层帧由 `TcpFraming` 统一组包/拆包
- ✅ `RequestEntity` / `ResponseEntity` / `ApiException` 在数据消息路径落地
- ✅ 错误响应为 JSON 信封（`NetworkMessageExceptionSupport` + i18n）

## 完整处理流程

### 1. 连接建立阶段

```
客户端连接
  ↓
TcpExtension.onConnect(ChannelHandlerContext ctx, String clientId)
  ↓
- 记录活跃连接
- 通过协议处理器处理连接
- 发送欢迎消息（`TcpMessageHelper.sendDataResponse`，类型 0x02）
```

**关键代码位置：**

- `extensions/tcp-extension/src/main/java/com/dtc/tcp/TcpExtension.java`

### 2. 消息接收阶段

```
Netty Channel 接收到 TCP 消息
  ↓
TcpExtension.onMessage(ChannelHandlerContext ctx, Object message)
  ↓
创建 NetworkMessageEvent
  - eventId: 唯一事件ID
  - protocolType: "TCP"
  - message: ByteBuf 或 byte[]
  - channelContext: ChannelHandlerContext
  - timestamp: 当前时间戳
  ↓
NetworkMessageQueue.publish(event)  // 发布到 Disruptor 队列
```

**关键代码位置：**

- `extensions/tcp-extension/src/main/java/com/dtc/tcp/TcpExtension.java:149`

### 3. Disruptor 队列处理

```
NetworkMessageQueue (Disruptor RingBuffer)
  ↓
NetworkMessageConsumer.consume(NetworkMessageEvent event)
  ↓
根据 protocolType 分发到对应的处理器
  - "TCP" → TcpMessageHandler.handleMessage(event)
```

**关键代码位置：**

- `core/src/main/java/com/dtc/core/messaging/NetworkMessageConsumer.java:97-107`
- `core/src/main/java/com/dtc/core/messaging/NetworkMessageConsumer.java:135-147`

### 4. TCP 消息处理阶段

#### 4.1 Netty Pipeline（长度域）

```
configureTcpPipeline()
  ├─ LengthFieldBasedFrameDecoder  // 剥离 4 字节长度前缀
  └─ LengthFieldPrepender          // 出站自动添加长度前缀
```

**注意**：TCP 不再挂载 `SimpleMessageDecoder`，避免与长度域重复拆包。

#### 4.2 消息格式解析

**线上完整帧**（客户端发送）：

```
┌──────────────┬──────────────────────────────┐
│ 长度 (4B)    │  应用载荷 = [类型 1B][数据 N B] │
│ = 类型+数据  │                              │
└──────────────┴──────────────────────────────┘
```

**到达 `TcpMessageHandler` 时**（长度已由 Netty 剥离）：

```
┌──────────────┬──────────────┐
│  类型 (1B)   │  数据 (N B)  │
└──────────────┴──────────────┘
```

示例（数据消息 "hello"）：

- 线上：`[00 00 00 06][02][hello]`（长度 6 = 1 字节类型 + 5 字节数据）
- Handler 收到：`[02][hello]`

**消息类型定义：**

- `0x01`: 心跳消息 (Heartbeat)
- `0x02`: 数据消息 (Data)
- `0x03`: 控制消息 (Control)
- `0x04`: 错误消息 (Error)

#### 4.3 消息类型处理

```
processTcpMessage(ChannelHandlerContext ctx, ByteBuf messageBody)
  ↓
读取消息类型 (第1字节)
  ↓
根据消息类型分发：
  ├─ 0x01 → handleHeartbeatMessage()      // 心跳处理
  ├─ 0x02 → handleDataMessage()           // 数据消息处理
  ├─ 0x03 → handleControlMessage()        // 控制消息处理
  ├─ 0x04 → handleErrorMessage()          // 错误消息处理
  └─ 其他  → handleUnknownMessage()       // 未知消息处理
```

**关键代码位置：**

- `core/src/main/java/com/dtc/core/messaging/handler/TcpMessageHandler.java:125-160`

### 5. 数据消息处理（重点）

#### 5.1 注解驱动处理

```
handleDataMessage(ChannelHandlerContext ctx, ByteBuf messageBody)
  ↓
读取数据内容 (UTF-8 字符串)
  ↓
构建 RequestEntity（NetworkMessageExceptionSupport.requestFromEvent + body）
  ↓
MessageHandlerRegistry.findHandler("TCP", dataString)
  ↓
handler.invoke(ctx, dataString)
  ↓
返回值处理（ResponseEnvelopeSupport.finalize）：
  ├─ ResponseEntity → JSON 信封 body
  ├─ String → 原样作为数据体
  ├─ 其他对象 → 包装为 ResponseEntity 后序列化
  └─ 异常 → NetworkMessageExceptionSupport → 0x04 JSON 错误帧
  ↓
TcpFraming.writeData(ctx, body)  // 出站由 LengthFieldPrepender 加长度前缀
```

**注解驱动示例：**

```java
@TcpHandler("hello")
public void handleHello(ChannelHandlerContext ctx, String message) {
    tcpMessageHelper.sendDataResponse(ctx, "Hello from server!");
}

@TcpHandler("api")
public ResponseEntity<String> handleApi(ChannelHandlerContext ctx, String message) {
    return ResponseEntity.ok("{\"ok\":true}");
}
```

#### 5.2 默认处理

未命中 `@TcpHandler` 时：`TcpFraming.writeData(ctx, "Echo: " + dataString)`。

**关键代码位置：**

- `core/src/main/java/com/dtc/core/messaging/handler/TcpMessageHandler.java`
- `core/src/main/java/com/dtc/core/network/tcp/TcpFraming.java`
- `core/src/main/java/com/dtc/core/network/tcp/TcpMessageHelper.java`

### 6. 其他消息类型处理

#### 6.1 心跳消息 (0x01)

```
handleHeartbeatMessage()
  ↓
TcpFraming.writeHeartbeatAck(ctx)  // 载荷 [0x01]，长度域由 Prepender 添加
```

#### 6.2 控制消息 (0x03)

```
handleControlMessage()
  ↓
处理控制逻辑（可通过路由管理器扩展）
  ↓
发送控制响应：0x03
```

#### 6.3 错误消息 (0x04)

```
handleErrorMessage()
  ↓
读取错误信息
  ↓
记录错误日志
  ↓
发送错误确认：0x04
```

### 7. 错误处理

#### 7.1 处理异常

```
如果处理过程中发生异常：
  ↓
handleError(NetworkMessageEvent event, Exception error)
  ↓
记录错误日志
  ↓
如果连接仍然活跃：
  └─ TcpFraming.writeError(ctx, JSON)  // GlobalExceptionHandler + i18n
```

#### 7.2 错误响应格式

```
线上帧：[4B 长度][0x04][JSON 信封 body]
JSON 示例：{"code":500,"msg":"...","data":null}
```

`TcpExtension` 在入队失败等场景亦通过 `TcpMessageHelper.sendErrorResponse` 发送相同格式。

### 8. 连接断开处理

```
客户端断开连接
  ↓
TcpExtension.onDisconnect(ChannelHandlerContext ctx, String clientId)
  ↓
- 移除活跃连接记录
- 通过协议处理器处理断开连接
```

## 消息处理流程图

```
┌─────────────────────────────────────────────────────────────┐
│               TCP 客户端连接                                  │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         TcpExtension.onConnect()                            │
│         - 记录连接                                           │
│         - 发送欢迎消息                                       │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         客户端发送 TCP 消息                                    │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         TcpExtension.onMessage()                             │
│         - 创建 NetworkMessageEvent                           │
│         - 发布到 Disruptor 队列                              │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         NetworkMessageQueue (Disruptor)                      │
│         - 高性能异步队列                                     │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         NetworkMessageConsumer.consume()                     │
│         - 根据 protocolType="TCP" 分发                       │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│         TcpMessageHandler.handleMessage()                    │
│         - 解析消息格式                                       │
│         - 识别消息类型                                       │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ├──────────┬──────────┬──────────┬──────────┐
                       ▼          ▼          ▼          ▼          ▼
            ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐
            │ 心跳消息  │ │ 数据消息  │ │ 控制消息  │ │ 错误消息  │ │ 未知消息  │
            │ 0x01     │ │ 0x02     │ │ 0x03     │ │ 0x04     │ │ 其他     │
            └──────────┘ └──────────┘ └──────────┘ └──────────┘ └──────────┘
                       │          │          │          │          │
                       │          ▼          │          │          │
                       │    ┌─────────────────┐         │          │
                       │    │ 查找注解处理器   │         │          │
                       │    │ @TcpHandler()   │         │          │
                       │    └─────────────────┘         │          │
                       │          │                      │          │
                       │          ├─ 找到 → 调用用户处理器│          │
                       │          └─ 未找到 → 默认 Echo  │          │
                       │                                  │          │
                       └──────────────────────────────────┴──────────┘
                                       │
                                       ▼
                          ┌──────────────────────────┐
                          │   构造响应消息            │
                          │   发送响应到客户端        │
                          └──────────────────────────┘
```

## 关键组件说明

### 1. TcpExtension

- **位置**: `extensions/tcp-extension/src/main/java/com/dtc/tcp/TcpExtension.java`
- **职责**: TCP 扩展入口，处理连接、消息接收、断开连接等事件
- **特点**: 将消息发布到 Disruptor 队列进行异步处理

### 2. NetworkMessageQueue

- **位置**: `core/src/main/java/com/dtc/core/messaging/NetworkMessageQueue.java`
- **职责**: Disruptor 队列管理，提供高性能异步消息队列
- **特点**: 支持背压处理、超时机制、拒绝策略

### 3. NetworkMessageConsumer

- **位置**: `core/src/main/java/com/dtc/core/messaging/NetworkMessageConsumer.java`
- **职责**: Disruptor 消费者，从队列中取出消息并分发到对应的协议处理器
- **特点**: 支持重试机制、死信队列、统计信息收集

### 4. TcpMessageHandler / TcpFraming / TcpMessageHelper

- **TcpMessageHandler**: Disruptor 消费侧业务分发、注解路由、统一响应/异常
- **TcpFraming**: 应用层 `[类型][数据]` 读写（与长度域编解码配合）
- **TcpMessageHelper**: 扩展与 `@TcpHandler` 内发送响应/错误的便捷 API

### 5. MessageHandlerRegistry

- **位置**: `core/src/main/java/com/dtc/core/messaging/MessageHandlerRegistry.java`
- **职责**: 注册和管理注解驱动的消息处理器
- **特点**: 支持 `@TcpHandler` 注解的方法注册和查找

## 消息协议格式

### 请求消息格式（线上）

```
┌──────────────┬──────────────┬──────────────┐
│  Length (4B) │  Type (1B)   │  Body (N B)  │
│  = 1 + N     │  Message Type│  UTF-8 等    │
└──────────────┴──────────────┴──────────────┘
```

### 响应消息格式（线上）

与请求相同；数据消息成功时 Type=0x02，错误时 Type=0x04 且 Body 为 JSON 信封。

### 消息类型定义

| 类型值 | 名称      | 说明                         |
| ------ | --------- | ---------------------------- |
| 0x01   | HEARTBEAT | 心跳消息，用于保持连接       |
| 0x02   | DATA      | 数据消息，包含实际业务数据   |
| 0x03   | CONTROL   | 控制消息，用于控制连接或服务 |
| 0x04   | ERROR     | 错误消息，用于错误通知       |
| 0xFF   | UNKNOWN   | 未知消息类型响应             |

## 使用示例

### 1. 注解驱动处理

```java
@RestController
public class TcpController {

    @TcpHandler("hello")
    public void handleHello(ChannelHandlerContext ctx, String message) {
        ByteBuf response = ctx.alloc().buffer();
        response.writeInt(13); // 消息体长度
        response.writeByte(0x02); // 数据响应类型
        response.writeBytes("Hello Response".getBytes());
        ctx.writeAndFlush(response);
    }

    @TcpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, String message) {
        // 发送心跳响应
        ByteBuf response = ctx.alloc().buffer(5);
        response.writeInt(1);
        response.writeByte(0x01); // 心跳响应
        ctx.writeAndFlush(response);
    }
}
```

### 2. 客户端消息格式示例

**心跳消息：**

```
[0x00, 0x00, 0x00, 0x01, 0x01]  // Header: 1, Type: 0x01
```

**数据消息：**

```
[0x00, 0x00, 0x00, 0x06, 0x02, 'h', 'e', 'l', 'l', 'o']
// Header: 6, Type: 0x02, Body: "hello"
```

## 性能特点

1. **异步处理**: 使用 Disruptor 队列实现异步消息处理，提高吞吐量
2. **背压处理**: 队列满时支持多种拒绝策略，防止系统过载
3. **重试机制**: 处理失败时自动重试，提高可靠性
4. **注解驱动**: 支持 `@TcpHandler` 注解，简化开发

## 扩展点

1. **自定义消息类型**: 可以在 `TcpMessageHandler` 中添加新的消息类型处理
2. **协议扩展**: 可以通过 `TcpProtocolHandler` 扩展协议处理逻辑
3. **连接管理**: 可以通过 `TcpConnectionManager` 扩展连接管理功能

## 🆕 最新更新（2026.05.25）

### 协议与 Pipeline

- TCP Pipeline **仅** `LengthFieldBasedFrameDecoder` + `LengthFieldPrepender`
- 应用层协议常量与工具：`TcpFraming`（`TYPE_DATA=0x02` 等）

### 统一实体与异常（TCP 数据消息已落地）

- **RequestEntity**：由 `NetworkMessageExceptionSupport.requestFromEvent` 构建
- **ResponseEntity / 普通对象**：经 `ResponseEnvelopeSupport.finalize` 序列化为 JSON 后作为 0x02 帧体
- **ApiException**：`handler.invoke` 或处理链异常 → `NetworkMessageExceptionSupport` → 0x04 JSON 错误帧

### 说明

- 响应包装与异常转换在 **`TcpMessageHandler`** 内通过 **`ResponseEnvelopeSupport`** / **`NetworkMessageExceptionSupport`** 显式完成，**无 Guice AOP 拦截**。
- **ProtocolExtensionRegistry** 双向转换仍为可选协议扩展点；TCP 当前以 `RequestEntity` 轻量构建为主。

## 总结

TCP 请求处理采用**异步消息队列架构**，通过 Disruptor 实现高性能异步处理。处理流程包括：

1. **连接建立** → TcpExtension 处理连接事件
2. **消息接收** → 发布到 Disruptor 队列
3. **队列分发** → NetworkMessageConsumer 根据协议类型分发
4. **消息处理** → TcpMessageHandler 解析消息并处理
5. **统一异常处理** → `NetworkMessageExceptionSupport` / `GlobalExceptionHandler`
6. **统一响应包装** → `ResponseEnvelopeSupport`（TCP 数据消息返回值）
7. **响应发送** → `TcpFraming` + `LengthFieldPrepender` 回写客户端

支持**注解驱动**和**默认 Echo** 两种方式，并与 HTTP 共用业务码、i18n 与 JSON 信封格式。
