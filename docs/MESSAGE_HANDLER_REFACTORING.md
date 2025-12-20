# 消息处理器重构说明

## 📋 问题分析

发现存在重复的 `MessageHandler` 类：

### UDP协议
1. **`com.dtc.core.udp.UdpMessageHandler`** - 工具类，提供 `sendResponse()` 等方法
2. **`com.dtc.core.messaging.handler.UdpMessageHandler`** - Disruptor队列处理器，实际处理消息

### TCP协议
1. **`com.dtc.core.tcp.TcpMessageHandler`** - 工具类，提供 `sendResponse()` 等方法
2. **`com.dtc.core.messaging.handler.TcpMessageHandler`** - Disruptor队列处理器，实际处理消息

## 🔧 重构方案

### 1. 重命名工具类

将工具类重命名为 `*MessageHelper`，明确其职责：

- `UdpMessageHandler` → `UdpMessageHelper`
- `TcpMessageHandler` → `TcpMessageHelper`

### 2. 职责划分

**`*MessageHelper`（工具类）：**
- 提供消息发送的工具方法
- `sendResponse()` - 发送响应
- `sendBinaryData()` - 发送二进制数据
- `broadcastMessage()` - 广播消息

**`com.dtc.core.messaging.handler.*MessageHandler`（Disruptor处理器）：**
- 从Disruptor队列接收 `NetworkMessageEvent`
- 处理消息并调用注解驱动的处理器
- 如果未找到注解处理器，使用默认处理逻辑

## 📝 重构后的类结构

```
core/
├── udp/
│   ├── UdpMessageHelper.java      # UDP工具类（重命名）
│   ├── UdpServer.java
│   └── UdpProtocolHandler.java
├── tcp/
│   ├── TcpMessageHelper.java      # TCP工具类（重命名）
│   ├── TcpServer.java
│   └── TcpProtocolHandler.java
└── messaging/
    └── handler/
        ├── UdpMessageHandler.java  # Disruptor队列处理器
        └── TcpMessageHandler.java  # Disruptor队列处理器
```

## ✅ 重构完成

1. ✅ 创建 `UdpMessageHelper` 和 `TcpMessageHelper`
2. ✅ 更新 `ExtensionDependencyModule` 的绑定
3. ✅ 更新 `UdpExtension` 和 `TcpExtension` 的依赖注入
4. ✅ 更新示例处理器 `ExampleUdpHandler` 和 `ExampleTcpHandler`

## 🗑️ 待删除的旧类

以下类可以删除（已由新类替代）：
- `core/src/main/java/com/dtc/core/udp/UdpMessageHandler.java`
- `core/src/main/java/com/dtc/core/tcp/TcpMessageHandler.java`

## 📚 使用说明

### 在注解驱动的处理器中使用

```java
@MessageHandler(protocol = "UDP")
@Singleton
public class MyUdpHandler {
    
    private final UdpMessageHelper udpMessageHelper;
    
    @Inject
    public MyUdpHandler(UdpMessageHelper udpMessageHelper) {
        this.udpMessageHelper = udpMessageHelper;
    }
    
    @UdpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, 
                          InetSocketAddress sender, 
                          String data, 
                          byte[] binaryData) {
        udpMessageHelper.sendResponse(ctx, sender, "pong");
    }
}
```

### 在扩展中使用

```java
@Inject
public UdpExtension(@NotNull UdpMessageHelper messageHelper, ...) {
    this.messageHelper = messageHelper;
    // ...
}

private void sendErrorResponse(...) {
    messageHelper.sendResponse(ctx, recipient, "ERROR: " + errorMessage);
}
```

