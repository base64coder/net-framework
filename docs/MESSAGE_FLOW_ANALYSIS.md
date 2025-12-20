# 消息流程分析

## 📋 消息分发流程

### 1. 消息接收阶段

**UDP协议：**
```
UdpExtension.onMessage()
  ↓
创建 NetworkMessageEvent
  ↓
NetworkMessageQueue.publish(event)  // 发布到Disruptor队列
```

**TCP协议：**
```
TcpExtension.onMessage()
  ↓
创建 NetworkMessageEvent
  ↓
NetworkMessageQueue.publish(event)  // 发布到Disruptor队列
```

### 2. Disruptor队列处理

```
NetworkMessageQueue (Disruptor)
  ↓
NetworkMessageConsumer.consume(NetworkMessageEvent)
  ↓
根据 protocolType 分发到对应的处理器
  - "udp" → UdpMessageHandler.handleMessage(event)
  - "tcp" → TcpMessageHandler.handleMessage(event)
  - "websocket" → WebSocketMessageHandler.handleMessage(event)
  - "mqtt" → MqttMessageHandler.handleMessage(event)
```

### 3. 协议处理器处理

**UDP处理器：**
```
core/src/main/java/com/dtc/core/messaging/handler/UdpMessageHandler.handleMessage(NetworkMessageEvent)
  ↓
handleDatagramPacket(ctx, packet)
  ↓
尝试使用注解驱动的处理器：
  - MessageHandlerRegistry.findHandler("UDP", messageContent)
  - 如果找到，调用 handler.invoke(ctx, sender, data, binaryData)
  ↓
如果没有找到，使用默认处理逻辑
```

**TCP处理器：**
```
core/src/main/java/com/dtc/core/messaging/handler/TcpMessageHandler.handleMessage(NetworkMessageEvent)
  ↓
handleByteBufMessage(ctx, message)
  ↓
handleDataMessage(ctx, messageBody)
  ↓
尝试使用注解驱动的处理器：
  - MessageHandlerRegistry.findHandler("TCP", dataString)
  - 如果找到，调用 handler.invoke(ctx, dataString)
  ↓
如果没有找到，使用默认处理逻辑
```

## ✅ 确认结果

### 消息确实通过Disruptor分发

1. **UdpExtension** 和 **TcpExtension** 都通过 `NetworkMessageQueue.publish()` 将消息发布到Disruptor队列 ✅
2. **NetworkMessageConsumer** 作为Disruptor消费者，从队列中取出消息 ✅
3. 根据 `protocolType` 分发到对应的协议处理器 ✅

### 注解驱动的处理器已集成

1. **MessageHandlerRegistry** 在启动时自动扫描并注册所有 `@MessageHandler` 注解的类 ✅
2. **UdpMessageHandler** 和 **TcpMessageHandler** 现在都支持注解驱动的处理器 ✅
3. 如果找到匹配的注解处理器，优先使用；否则使用默认处理逻辑 ✅

## 🔄 完整消息流程

```
客户端发送消息
  ↓
Netty Channel接收
  ↓
Extension.onMessage() (UdpExtension/TcpExtension)
  ↓
创建 NetworkMessageEvent
  ↓
NetworkMessageQueue.publish() → Disruptor队列
  ↓
NetworkMessageConsumer.consume() → 从队列取出
  ↓
根据协议类型分发
  ↓
协议处理器 (UdpMessageHandler/TcpMessageHandler)
  ↓
尝试使用注解驱动的处理器
  ↓
如果找到：调用用户定义的 @UdpHandler/@TcpHandler 方法
如果未找到：使用默认处理逻辑
  ↓
发送响应给客户端
```

## 📝 注意事项

1. **两个UdpMessageHandler类：**
   - `core/src/main/java/com/dtc/core/udp/UdpMessageHandler` - 直接处理UDP消息（已废弃，不再使用）
   - `core/src/main/java/com/dtc/core/messaging/handler/UdpMessageHandler` - 从Disruptor队列接收消息（当前使用）

2. **注解驱动的处理器优先级：**
   - 注解驱动的处理器优先于默认处理逻辑
   - 如果找到匹配的处理器，直接调用，不再执行默认逻辑

3. **消息处理位置：**
   - 消息处理发生在Disruptor消费者线程中
   - 这是异步处理，不会阻塞Netty的IO线程

