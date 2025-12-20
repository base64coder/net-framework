# TCP 请求处理逻辑

## 📋 概述

TCP 请求处理采用**异步消息队列**架构，通过 Disruptor 高性能队列实现消息的异步处理和分发。

**最后更新**: 2025.12.17

**最新更新**：

- ✅ 支持统一实体类（RequestEntity/ResponseEntity）
- ✅ 支持统一异常处理（GlobalExceptionHandler）
- ✅ 支持统一响应包装（ResponseWrapperAdvice）

## 完整处理流程

### 1. 连接建立阶段

```
客户端连接
  ↓
TcpExtension.onConnect(ChannelHandlerContext ctx, String clientId)
  ↓
- 记录活跃连接
- 通过协议处理器处理连接
- 发送欢迎消息（可选）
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

#### 4.1 消息类型识别

```
TcpMessageHandler.handleMessage(NetworkMessageEvent event)
  ↓
判断消息类型：
  - ByteBuf → handleByteBufMessage()
  - byte[] → handleByteArrayMessage() → handleByteBufMessage()
```

#### 4.2 消息格式解析

TCP 消息采用**自定义二进制协议**：

```
消息格式：
┌─────────────────┬─────────────────┬─────────────────┐
│  消息头 (4字节)  │  消息类型 (1字节) │  消息体 (N字节)  │
│  (消息体长度)    │                 │                 │
└─────────────────┴─────────────────┴─────────────────┘

示例：
- 消息头：0x00000005 (表示消息体长度为5字节)
- 消息类型：0x02 (数据消息)
- 消息体：实际数据内容
```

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
可选：转换为 RequestEntity（通过 ProtocolExtensionRegistry）
  ↓
MessageHandlerRegistry.findHandler("TCP", dataString)
  ↓
如果找到注解驱动的处理器：
  ├─ @TcpHandler("command") 注解的方法
  ├─ 可能返回 ResponseEntity（统一实体类）
  ├─ 可能返回普通对象（自动包装为 ResponseEntity）
  ├─ 可能抛出异常（统一异常处理）
  └─ ResponseWrapperAdvice 拦截并包装返回值（如果通过 AOP）
  ↓
handler.invoke(ctx, dataString)  // 调用用户定义的处理器
  ↓
如果返回 ResponseEntity：
  ├─ 转换为 ByteBuf（JSON 序列化）
  └─ 发送响应
```

**注解驱动示例：**

```java
@TcpHandler("hello")
public void handleHello(ChannelHandlerContext ctx, String message) {
    // 处理 "hello" 命令
    sendResponse(ctx, "Hello from server!");
}
```

#### 5.2 默认处理

```
如果未找到注解驱动的处理器：
  ↓
使用默认 Echo 处理器
  ↓
构造响应消息：
  - 消息头：响应数据长度
  - 消息类型：0x02 (数据响应)
  - 消息体："Echo: " + 原始数据
  ↓
ctx.writeAndFlush(response)
```

**关键代码位置：**

- `core/src/main/java/com/dtc/core/messaging/handler/TcpMessageHandler.java:187-231`

### 6. 其他消息类型处理

#### 6.1 心跳消息 (0x01)

```
handleHeartbeatMessage()
  ↓
构造心跳响应：
  - 消息头：1 (消息体长度)
  - 消息类型：0x01 (心跳响应)
  ↓
ctx.writeAndFlush(response)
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
  └─ sendErrorResponse(ctx, "Internal server error")
```

#### 7.2 错误响应格式

```
错误响应消息：
  - 消息头：错误消息长度
  - 消息类型：0x04 (错误消息)
  - 消息体："ERROR: " + 错误信息
```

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

### 4. TcpMessageHandler

- **位置**: `core/src/main/java/com/dtc/core/messaging/handler/TcpMessageHandler.java`
- **职责**: TCP 消息的具体处理逻辑
- **特点**:
  - 支持多种消息类型（心跳、数据、控制、错误）
  - 支持注解驱动的处理器
  - 提供默认 Echo 处理

### 5. MessageHandlerRegistry

- **位置**: `core/src/main/java/com/dtc/core/messaging/MessageHandlerRegistry.java`
- **职责**: 注册和管理注解驱动的消息处理器
- **特点**: 支持 `@TcpHandler` 注解的方法注册和查找

## 消息协议格式

### 请求消息格式

```
┌──────────────┬──────────────┬──────────────┐
│  Header (4B)  │  Type (1B)   │  Body (N B)  │
│  Body Length  │  Message Type│  Data        │
└──────────────┴──────────────┴──────────────┘
```

### 响应消息格式

```
┌──────────────┬──────────────┬──────────────┐
│  Header (4B)  │  Type (1B)   │  Body (N B)  │
│  Body Length  │  Response    │  Response    │
│               │  Type        │  Data        │
└──────────────┴──────────────┴──────────────┘
```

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

## 🆕 最新更新（2025.12.17）

### 统一实体类支持

- ✅ **RequestEntity** - 协议无关的通用请求实体，支持 TCP 协议扩展
- ✅ **ResponseEntity** - 协议无关的通用响应实体，支持业务字段
- ✅ **协议扩展机制** - ProtocolExtensionRegistry 支持双向转换

### 统一异常处理

- ✅ **GlobalExceptionHandler** - 协议无关的统一异常处理器
- ✅ **统一返回 ResponseEntity** - 所有异常都转换为 ResponseEntity 格式
- ✅ **国际化支持** - I18nMessageHandler 处理异常消息的国际化

### 统一响应包装

- ✅ **ResponseWrapperAdvice** - 自动包装返回值为 ResponseEntity
- ✅ **协议无关** - 支持所有协议，包括 TCP
- ✅ **国际化处理** - 自动处理响应消息的国际化

## 总结

TCP 请求处理采用**异步消息队列架构**，通过 Disruptor 实现高性能异步处理。处理流程包括：

1. **连接建立** → TcpExtension 处理连接事件
2. **消息接收** → 发布到 Disruptor 队列
3. **队列分发** → NetworkMessageConsumer 根据协议类型分发
4. **消息处理** → TcpMessageHandler 解析消息并处理
5. **统一异常处理** → GlobalExceptionHandler 统一处理异常（如果发生）
6. **统一响应包装** → ResponseWrapperAdvice 自动包装为 ResponseEntity
7. **响应发送** → 构造响应消息并发送回客户端

支持**注解驱动**和**默认处理**两种方式，提供了灵活的消息处理机制。同时支持统一实体类、统一异常处理和统一响应包装，确保与其他协议的一致性。
