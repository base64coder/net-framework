# 注解驱动的消息处理机制

## 📋 概述

框架支持通过注解驱动的方式定义消息处理逻辑，用户无需修改框架代码即可实现自定义的消息处理。这类似于Spring的`@MessageMapping`机制。

## 🎯 设计目标

- **解耦**：用户业务逻辑与框架代码分离
- **灵活**：支持多种路由匹配模式
- **易用**：通过注解即可定义处理逻辑
- **统一**：所有协议使用相同的注解模式

## 📝 注解说明

### @MessageHandler
标识一个类为消息处理器，用于处理各种协议的消息。

```java
@MessageHandler(protocol = "UDP")
@Singleton
public class MyUdpHandler { ... }
```

### @UdpHandler
标识一个方法用于处理UDP消息。

```java
@UdpHandler("ping")
public void handlePing(ChannelHandlerContext ctx, 
                      InetSocketAddress sender, 
                      String data, 
                      byte[] binaryData) { ... }
```

### @TcpHandler
标识一个方法用于处理TCP消息。

```java
@TcpHandler("ping")
public void handlePing(ChannelHandlerContext ctx, String data) { ... }
```

### @WebSocketHandler
标识一个方法用于处理WebSocket消息。

```java
@WebSocketHandler("ping")
public void handlePing(ChannelHandlerContext ctx, String message) { ... }
```

### @MqttHandler
标识一个方法用于处理MQTT消息。

```java
@MqttHandler(messageType = "PUBLISH", topic = "sensor/+")
public void handleSensorData(ChannelHandlerContext ctx, Object message) { ... }
```

## 🔧 路由匹配规则

### 1. 精确匹配
```java
@UdpHandler("ping")  // 只匹配 "ping"
```

### 2. 前缀匹配
```java
@UdpHandler("cmd:*")  // 匹配所有以 "cmd:" 开头的消息
```

### 3. 正则匹配
```java
@UdpHandler("^ping.*")  // 使用正则表达式匹配
```

### 4. 默认处理器
```java
@UdpHandler  // 匹配所有消息（当没有其他处理器匹配时）
```

## ⚙️ 优先级

可以通过 `priority` 参数设置处理器优先级，数值越小优先级越高：

```java
@UdpHandler(value = "ping", priority = 1)  // 高优先级
public void handlePing1(...) { }

@UdpHandler(value = "ping", priority = 2)  // 低优先级
public void handlePing2(...) { }
```

## 📦 方法参数

### UDP 处理器
- `ChannelHandlerContext ctx` - Netty上下文
- `InetSocketAddress sender` - 发送者地址
- `String data` - 消息内容（字符串）
- `byte[] binaryData` - 消息内容（字节数组）

### TCP 处理器
- `ChannelHandlerContext ctx` - Netty上下文
- `String data` - 消息内容

### WebSocket 处理器
- `ChannelHandlerContext ctx` - Netty上下文
- `String message` - 消息内容

### MQTT 处理器
- `ChannelHandlerContext ctx` - Netty上下文
- `Object message` - MQTT消息对象

## 🚀 使用示例

### UDP 消息处理器示例

```java
@MessageHandler(protocol = "UDP")
@Singleton
public class MyUdpHandler {
    
    private final UdpMessageHandler udpMessageHandler;
    
    @Inject
    public MyUdpHandler(UdpMessageHandler udpMessageHandler) {
        this.udpMessageHandler = udpMessageHandler;
    }
    
    @UdpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, 
                          InetSocketAddress sender, 
                          String data, 
                          byte[] binaryData) {
        udpMessageHandler.sendResponse(ctx, sender, "pong");
    }
    
    @UdpHandler("cmd:*")
    public void handleCommand(ChannelHandlerContext ctx, 
                              InetSocketAddress sender, 
                              String data, 
                              byte[] binaryData) {
        String command = data.substring(4);
        // 处理命令...
    }
}
```

### TCP 消息处理器示例

```java
@MessageHandler(protocol = "TCP")
@Singleton
public class MyTcpHandler {
    
    private final TcpMessageHandler tcpMessageHandler;
    
    @Inject
    public MyTcpHandler(TcpMessageHandler tcpMessageHandler) {
        this.tcpMessageHandler = tcpMessageHandler;
    }
    
    @TcpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, String data) {
        tcpMessageHandler.sendResponse(ctx, "pong");
    }
    
    @TcpHandler("^login:.*")
    public void handleLogin(ChannelHandlerContext ctx, String data) {
        String username = data.substring(6);
        // 处理登录...
    }
}
```

## 🔄 工作流程

1. **启动时扫描**：`MessageHandlerInitializer` 在启动时扫描所有 `@MessageHandler` 注解的类
2. **注册处理器**：`MessageHandlerRegistry` 注册所有处理方法
3. **消息到达**：协议消息处理器（如 `UdpMessageHandler`）接收到消息
4. **查找处理器**：根据消息内容查找匹配的处理器方法
5. **执行处理**：调用用户定义的处理器方法

## ✨ 特性

- ✅ 注解驱动，无需修改框架代码
- ✅ 支持多种路由匹配模式
- ✅ 支持优先级控制
- ✅ 自动扫描和注册
- ✅ 支持所有协议类型（UDP、TCP、WebSocket、MQTT）
- ✅ 类型安全的参数绑定

## 📚 注意事项

1. 处理器类必须使用 `@Singleton` 注解
2. 处理器类必须使用 `@MessageHandler` 注解
3. 处理方法必须使用对应的协议注解
4. 方法参数必须匹配协议要求
5. 如果多个处理器匹配同一条消息，只执行优先级最高的

## 🔧 配置

可以通过系统属性配置扫描包：

```properties
message.handler.scan.package=com.yourpackage
```

默认扫描 `com` 包。

