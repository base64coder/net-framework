# 消息处理器使用文档

## 📋 概述

框架支持通过注解驱动的方式定义消息处理逻辑，用户无需修改框架代码即可实现自定义的消息处理。

## 🎯 支持的协议

- **UDP** - 使用 `@UdpHandler`
- **TCP** - 使用 `@TcpHandler`
- **WebSocket** - 使用 `@WebSocketHandler`
- **MQTT** - 使用 `@MqttHandler`

## 📝 使用示例

### UDP 消息处理器

```java
@MessageHandler(protocol = "UDP")
@Singleton
public class MyUdpHandler {
    
    /**
     * 处理ping消息
     */
    @UdpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, 
                          InetSocketAddress sender, 
                          String data, 
                          byte[] binaryData) {
        // 发送pong响应
        UdpMessageHandler handler = new UdpMessageHandler();
        handler.sendResponse(ctx, sender, "pong");
    }
    
    /**
     * 处理所有以"cmd:"开头的消息
     */
    @UdpHandler("cmd:*")
    public void handleCommand(ChannelHandlerContext ctx, 
                             InetSocketAddress sender, 
                             String data, 
                             byte[] binaryData) {
        String command = data.substring(4); // 去掉"cmd:"前缀
        // 处理命令...
    }
    
    /**
     * 处理所有消息（默认处理器）
     */
    @UdpHandler
    public void handleDefault(ChannelHandlerContext ctx, 
                             InetSocketAddress sender, 
                             String data, 
                             byte[] binaryData) {
        // 默认处理逻辑
    }
}
```

### TCP 消息处理器

```java
@MessageHandler(protocol = "TCP")
@Singleton
public class MyTcpHandler {
    
    @TcpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, String data) {
        TcpMessageHandler handler = new TcpMessageHandler();
        handler.sendResponse(ctx, "pong");
    }
    
    @TcpHandler("^login:.*")
    public void handleLogin(ChannelHandlerContext ctx, String data) {
        // 使用正则匹配处理登录消息
        String username = data.substring(6);
        // 处理登录逻辑...
    }
}
```

### WebSocket 消息处理器

```java
@MessageHandler(protocol = "WebSocket")
@Singleton
public class MyWebSocketHandler {
    
    @WebSocketHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, String message) {
        WebSocketMessageHandler handler = new WebSocketMessageHandler();
        handler.sendTextMessage(ctx, "pong");
    }
    
    @WebSocketHandler("chat:*")
    public void handleChat(ChannelHandlerContext ctx, String message) {
        // 处理聊天消息
    }
}
```

### MQTT 消息处理器

```java
@MessageHandler(protocol = "MQTT")
@Singleton
public class MyMqttHandler {
    
    /**
     * 处理PUBLISH消息，主题为sensor/+
     */
    @MqttHandler(messageType = "PUBLISH", topic = "sensor/+")
    public void handleSensorData(ChannelHandlerContext ctx, Object message) {
        // 处理传感器数据
    }
    
    /**
     * 处理所有CONNECT消息
     */
    @MqttHandler(messageType = "CONNECT")
    public void handleConnect(ChannelHandlerContext ctx, Object message) {
        // 处理连接
    }
}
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

### UDP 处理器方法参数
- `ChannelHandlerContext ctx` - Netty上下文
- `InetSocketAddress sender` - 发送者地址
- `String data` - 消息内容（字符串）
- `byte[] binaryData` - 消息内容（字节数组）

### TCP 处理器方法参数
- `ChannelHandlerContext ctx` - Netty上下文
- `String data` - 消息内容

### WebSocket 处理器方法参数
- `ChannelHandlerContext ctx` - Netty上下文
- `String message` - 消息内容

### MQTT 处理器方法参数
- `ChannelHandlerContext ctx` - Netty上下文
- `Object message` - MQTT消息对象

## 🚀 集成步骤

1. **创建消息处理器类**
   ```java
   @MessageHandler(protocol = "UDP")
   @Singleton
   public class MyHandler { ... }
   ```

2. **定义处理方法**
   ```java
   @UdpHandler("ping")
   public void handlePing(...) { ... }
   ```

3. **框架自动扫描和注册**
   - 框架会在启动时自动扫描 `@MessageHandler` 注解的类
   - 自动注册所有处理方法
   - 按优先级排序

## ✨ 特性

- ✅ 注解驱动，无需修改框架代码
- ✅ 支持多种路由匹配模式
- ✅ 支持优先级控制
- ✅ 自动扫描和注册
- ✅ 支持所有协议类型
- ✅ 类型安全的参数绑定

## 📚 注意事项

1. 处理器类必须使用 `@Singleton` 注解
2. 处理器类必须使用 `@MessageHandler` 注解
3. 处理方法必须使用对应的协议注解（`@UdpHandler`, `@TcpHandler` 等）
4. 方法参数必须匹配协议要求
5. 如果多个处理器匹配同一条消息，只执行优先级最高的

