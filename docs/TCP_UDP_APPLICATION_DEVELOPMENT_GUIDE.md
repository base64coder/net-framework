# 使用 Network Service Template 开发 TCP/UDP 应用指南

## 📋 目录

1. [快速开始](#快速开始)
2. [UDP 应用开发](#udp-应用开发)
3. [TCP 应用开发](#tcp-应用开发)
4. [消息处理机制](#消息处理机制)
5. [路由匹配规则](#路由匹配规则)
6. [消息发送](#消息发送)
7. [完整示例](#完整示例)
8. [常见问题](#常见问题)

---

## 🚀 快速开始

### 1. 环境要求

- **JDK**: 17+ (推荐 21)
- **Maven**: 3.8+
- **网络服务模板**: 已构建并安装

### 2. 创建消息处理器

框架使用注解驱动的方式处理 TCP/UDP 消息，类似于 Spring 的 `@MessageMapping`。

---

## 📡 UDP 应用开发

### 1. 创建 UDP 消息处理器

```java
package com.yourcompany.handler;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.UdpHandler;
import com.dtc.core.network.udp.UdpMessageHelper;
import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.net.InetSocketAddress;

/**
 * UDP 消息处理器
 */
@MessageHandler(protocol = "UDP")
@Singleton
public class MyUdpHandler {

    private static final Logger log = LoggerFactory.getLogger(MyUdpHandler.class);

    private final UdpMessageHelper udpMessageHelper;

    @Inject
    public MyUdpHandler(UdpMessageHelper udpMessageHelper) {
        this.udpMessageHelper = udpMessageHelper;
    }

    /**
     * 处理 ping 消息
     * 匹配精确消息 "ping"
     */
    @UdpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx,
                          InetSocketAddress sender,
                          String data,
                          byte[] binaryData) {
        log.info("Received ping from {}, responding with pong", sender);
        udpMessageHelper.sendResponse(ctx, sender, "pong");
    }

    /**
     * 处理 hello 消息
     */
    @UdpHandler("hello")
    public void handleHello(ChannelHandlerContext ctx,
                            InetSocketAddress sender,
                            String data,
                            byte[] binaryData) {
        log.info("Received hello from {}", sender);
        udpMessageHelper.sendResponse(ctx, sender, "Hello from UDP Server!");
    }

    /**
     * 处理命令消息（前缀匹配）
     * 匹配所有以 "cmd:" 开头的消息
     */
    @UdpHandler("cmd:*")
    public void handleCommand(ChannelHandlerContext ctx,
                              InetSocketAddress sender,
                              String data,
                              byte[] binaryData) {
        String command = data.substring(4); // 去掉 "cmd:" 前缀
        log.info("Received command from {}: {}", sender, command);

        // 处理命令逻辑
        String response = "Command executed: " + command;
        udpMessageHelper.sendResponse(ctx, sender, response);
    }

    /**
     * 默认处理器（匹配所有消息）
     * 当没有其他处理器匹配时使用
     */
    @UdpHandler
    public void handleDefault(ChannelHandlerContext ctx,
                             InetSocketAddress sender,
                             String data,
                             byte[] binaryData) {
        log.debug("Received default message from {}: {}", sender, data);
        udpMessageHelper.sendResponse(ctx, sender, "Echo: " + data);
    }
}
```

### 2. UDP 处理器方法签名

UDP 处理器方法必须包含以下参数（按顺序）：

```java
@UdpHandler("route")
public void handleMessage(
    ChannelHandlerContext ctx,      // Netty 上下文
    InetSocketAddress sender,       // 发送者地址
    String data,                    // 消息内容（字符串）
    byte[] binaryData               // 消息内容（字节数组）
) {
    // 处理逻辑
}
```

### 3. UDP 消息发送

使用 `UdpMessageHelper` 发送消息：

```java
@Inject
private UdpMessageHelper udpMessageHelper;

// 发送文本响应
udpMessageHelper.sendResponse(ctx, sender, "Hello World");

// 发送二进制数据
byte[] data = {0x01, 0x02, 0x03};
udpMessageHelper.sendBinaryData(ctx, sender, data);

// 广播消息
udpMessageHelper.broadcastMessage(ctx, broadcastAddress, "Broadcast message");
```

---

## 🔌 TCP 应用开发

### 1. 创建 TCP 消息处理器

```java
package com.yourcompany.handler;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.TcpHandler;
import com.dtc.core.network.tcp.TcpMessageHelper;
import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * TCP 消息处理器
 */
@MessageHandler(protocol = "TCP")
@Singleton
public class MyTcpHandler {

    private static final Logger log = LoggerFactory.getLogger(MyTcpHandler.class);

    private final TcpMessageHelper tcpMessageHelper;

    @Inject
    public MyTcpHandler(TcpMessageHelper tcpMessageHelper) {
        this.tcpMessageHelper = tcpMessageHelper;
    }

    /**
     * 处理 ping 消息
     * 匹配精确消息 "ping"
     */
    @TcpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, String data) {
        log.info("Received ping, responding with pong");
        tcpMessageHelper.sendResponse(ctx, "pong");
    }

    /**
     * 处理 hello 消息
     */
    @TcpHandler("hello")
    public void handleHello(ChannelHandlerContext ctx, String data) {
        log.info("Received hello");
        tcpMessageHelper.sendResponse(ctx, "Hello from TCP Server!");
    }

    /**
     * 处理登录消息（正则匹配）
     * 匹配所有以 "login:" 开头的消息
     */
    @TcpHandler("^login:.*")
    public void handleLogin(ChannelHandlerContext ctx, String data) {
        String username = data.substring(6); // 去掉 "login:" 前缀
        log.info("User {} is logging in", username);
        tcpMessageHelper.sendResponse(ctx, "Login successful: " + username);
    }

    /**
     * 默认处理器（匹配所有消息）
     */
    @TcpHandler
    public void handleDefault(ChannelHandlerContext ctx, String data) {
        log.debug("Received default message: {}", data);
        tcpMessageHelper.sendResponse(ctx, "Echo: " + data);
    }
}
```

### 2. TCP 处理器方法签名

TCP 处理器方法必须包含以下参数（按顺序）：

```java
@TcpHandler("route")
public void handleMessage(
    ChannelHandlerContext ctx,      // Netty 上下文
    String data                     // 消息内容
) {
    // 处理逻辑
}
```

### 3. TCP 消息发送

使用 `TcpMessageHelper` 发送消息：

```java
@Inject
private TcpMessageHelper tcpMessageHelper;

// 发送文本响应
tcpMessageHelper.sendResponse(ctx, "Hello World");

// 发送二进制数据
byte[] data = {0x01, 0x02, 0x03};
tcpMessageHelper.sendBinaryData(ctx, data);
```

---

## 🔄 消息处理机制

### 1. 工作流程

1. **消息到达**: 客户端发送 TCP/UDP 消息到服务器
2. **协议处理**: 框架的协议处理器接收消息
3. **消息解析**: 将消息解析为字符串或字节数组
4. **路由匹配**: 根据消息内容查找匹配的处理器方法
5. **执行处理**: 调用用户定义的处理器方法
6. **发送响应**: 通过 MessageHelper 发送响应（可选）

### 2. 自动扫描和注册

框架会在启动时自动扫描所有 `@MessageHandler` 注解的类，并注册处理方法：

- 扫描包：默认扫描 `com` 包及其子包
- 自动注册：所有带 `@UdpHandler` 或 `@TcpHandler` 的方法都会被注册
- 优先级排序：按 `priority` 参数排序

### 3. 依赖注入

处理器类支持依赖注入：

```java
@MessageHandler(protocol = "UDP")
@Singleton
public class MyHandler {

    @Inject
    private UdpMessageHelper messageHelper;

    @Inject
    private UserService userService;

    @Inject
    public MyHandler(UdpMessageHelper messageHelper, UserService userService) {
        this.messageHelper = messageHelper;
        this.userService = userService;
    }
}
```

---

## 🎯 路由匹配规则

### 1. 精确匹配

匹配完全相同的消息：

```java
@UdpHandler("ping")  // 只匹配 "ping"
@TcpHandler("hello")  // 只匹配 "hello"
```

### 2. 前缀匹配

匹配以指定前缀开头的消息：

```java
@UdpHandler("cmd:*")      // 匹配 "cmd:get", "cmd:set", "cmd:delete" 等
@TcpHandler("user:*")      // 匹配 "user:login", "user:logout" 等
```

### 3. 正则匹配

使用正则表达式匹配消息：

```java
@UdpHandler("^ping.*")           // 匹配所有以 "ping" 开头的消息
@TcpHandler("^login:.*")         // 匹配所有以 "login:" 开头的消息
@TcpHandler("^[0-9]+$")         // 匹配纯数字消息
```

### 4. 默认处理器

匹配所有消息（当没有其他处理器匹配时）：

```java
@UdpHandler  // 匹配所有 UDP 消息
@TcpHandler  // 匹配所有 TCP 消息
```

### 5. 优先级

可以通过 `priority` 参数设置处理器优先级，数值越小优先级越高：

```java
@UdpHandler(value = "ping", priority = 1)  // 高优先级
public void handlePing1(...) { }

@UdpHandler(value = "ping", priority = 2)  // 低优先级
public void handlePing2(...) { }
```

**注意**: 如果多个处理器匹配同一条消息，只执行优先级最高的处理器。

---

## 📤 消息发送

### UDP 消息发送

```java
@Inject
private UdpMessageHelper udpMessageHelper;

// 发送文本响应
public void sendTextResponse(ChannelHandlerContext ctx,
                            InetSocketAddress recipient,
                            String message) {
    udpMessageHelper.sendResponse(ctx, recipient, message);
}

// 发送二进制数据
public void sendBinaryResponse(ChannelHandlerContext ctx,
                               InetSocketAddress recipient,
                               byte[] data) {
    udpMessageHelper.sendBinaryData(ctx, recipient, data);
}

// 广播消息
public void broadcast(ChannelHandlerContext ctx,
                     InetSocketAddress broadcastAddress,
                     String message) {
    udpMessageHelper.broadcastMessage(ctx, broadcastAddress, message);
}
```

### TCP 消息发送

```java
@Inject
private TcpMessageHelper tcpMessageHelper;

// 发送文本响应
public void sendTextResponse(ChannelHandlerContext ctx, String message) {
    tcpMessageHelper.sendResponse(ctx, message);
}

// 发送二进制数据
public void sendBinaryResponse(ChannelHandlerContext ctx, byte[] data) {
    tcpMessageHelper.sendBinaryData(ctx, data);
}
```

---

## 📝 完整示例

### UDP 游戏服务器示例

```java
package com.yourcompany.game.handler;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.UdpHandler;
import com.dtc.core.network.udp.UdpMessageHelper;
import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 游戏服务器 UDP 处理器
 */
@MessageHandler(protocol = "UDP")
@Singleton
public class GameServerHandler {

    private static final Logger log = LoggerFactory.getLogger(GameServerHandler.class);

    private final UdpMessageHelper messageHelper;

    // 存储玩家位置信息
    private final Map<InetSocketAddress, PlayerPosition> players = new ConcurrentHashMap<>();

    @Inject
    public GameServerHandler(UdpMessageHelper messageHelper) {
        this.messageHelper = messageHelper;
    }

    /**
     * 处理玩家位置更新
     * 消息格式: "position:x,y"
     */
    @UdpHandler("position:*")
    public void handlePositionUpdate(ChannelHandlerContext ctx,
                                    InetSocketAddress sender,
                                    String data,
                                    byte[] binaryData) {
        try {
            // 解析位置信息
            String[] parts = data.substring(9).split(","); // 去掉 "position:" 前缀
            float x = Float.parseFloat(parts[0]);
            float y = Float.parseFloat(parts[1]);

            // 更新玩家位置
            players.put(sender, new PlayerPosition(x, y));

            log.debug("Player {} position updated: ({}, {})", sender, x, y);

            // 广播位置给其他玩家
            broadcastPosition(ctx, sender, x, y);

        } catch (Exception e) {
            log.error("Failed to handle position update", e);
            messageHelper.sendResponse(ctx, sender, "ERROR: Invalid position format");
        }
    }

    /**
     * 处理玩家加入
     */
    @UdpHandler("join")
    public void handleJoin(ChannelHandlerContext ctx,
                          InetSocketAddress sender,
                          String data,
                          byte[] binaryData) {
        log.info("Player {} joined the game", sender);
        players.put(sender, new PlayerPosition(0, 0));
        messageHelper.sendResponse(ctx, sender, "JOINED");
    }

    /**
     * 处理玩家离开
     */
    @UdpHandler("leave")
    public void handleLeave(ChannelHandlerContext ctx,
                           InetSocketAddress sender,
                           String data,
                           byte[] binaryData) {
        log.info("Player {} left the game", sender);
        players.remove(sender);
        messageHelper.sendResponse(ctx, sender, "LEFT");
    }

    /**
     * 广播玩家位置
     */
    private void broadcastPosition(ChannelHandlerContext ctx,
                                   InetSocketAddress sender,
                                   float x, float y) {
        String message = String.format("player:%s:%f,%f", sender, x, y);
        for (InetSocketAddress player : players.keySet()) {
            if (!player.equals(sender)) {
                messageHelper.sendResponse(ctx, player, message);
            }
        }
    }

    /**
     * 玩家位置数据类
     */
    private static class PlayerPosition {
        float x, y;
        PlayerPosition(float x, float y) {
            this.x = x;
            this.y = y;
        }
    }
}
```

### TCP 聊天服务器示例

```java
package com.yourcompany.chat.handler;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.TcpHandler;
import com.dtc.core.network.tcp.TcpMessageHelper;
import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 聊天服务器 TCP 处理器
 */
@MessageHandler(protocol = "TCP")
@Singleton
public class ChatServerHandler {

    private static final Logger log = LoggerFactory.getLogger(ChatServerHandler.class);

    private final TcpMessageHelper messageHelper;

    // 存储用户连接
    private final Map<ChannelHandlerContext, String> users = new ConcurrentHashMap<>();

    @Inject
    public ChatServerHandler(TcpMessageHelper messageHelper) {
        this.messageHelper = messageHelper;
    }

    /**
     * 处理用户登录
     * 消息格式: "login:username"
     */
    @TcpHandler("^login:.*")
    public void handleLogin(ChannelHandlerContext ctx, String data) {
        String username = data.substring(6); // 去掉 "login:" 前缀
        users.put(ctx, username);
        log.info("User {} logged in", username);
        messageHelper.sendResponse(ctx, "LOGIN_SUCCESS:" + username);
    }

    /**
     * 处理消息发送
     * 消息格式: "msg:message content"
     */
    @TcpHandler("^msg:.*")
    public void handleMessage(ChannelHandlerContext ctx, String data) {
        String username = users.get(ctx);
        if (username == null) {
            messageHelper.sendResponse(ctx, "ERROR: Not logged in");
            return;
        }

        String message = data.substring(4); // 去掉 "msg:" 前缀
        log.info("User {} sent message: {}", username, message);

        // 广播消息给所有用户
        String broadcast = String.format("%s: %s", username, message);
        for (ChannelHandlerContext userCtx : users.keySet()) {
            if (!userCtx.equals(ctx)) {
                messageHelper.sendResponse(userCtx, broadcast);
            }
        }

        messageHelper.sendResponse(ctx, "MESSAGE_SENT");
    }

    /**
     * 处理用户退出
     */
    @TcpHandler("logout")
    public void handleLogout(ChannelHandlerContext ctx, String data) {
        String username = users.remove(ctx);
        if (username != null) {
            log.info("User {} logged out", username);
            messageHelper.sendResponse(ctx, "LOGOUT_SUCCESS");
        }
    }

    /**
     * 处理心跳
     */
    @TcpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, String data) {
        messageHelper.sendResponse(ctx, "pong");
    }
}
```

---

## ❓ 常见问题

### 1. 处理器没有被扫描到

**问题**: 消息处理器没有被注册，消息无法处理

**解决方案**:

- 确保处理器类在 `com` 包或其子包下
- 确保处理器类有 `@MessageHandler(protocol = "UDP")` 或 `@MessageHandler(protocol = "TCP")` 注解
- 确保处理器类有 `@Singleton` 注解
- 确保处理方法有 `@UdpHandler` 或 `@TcpHandler` 注解
- 检查启动日志，确认扫描过程

### 2. 路由匹配失败

**问题**: 消息没有匹配到任何处理器

**解决方案**:

- 检查路由模式是否正确（精确匹配、前缀匹配、正则匹配）
- 检查消息内容是否与路由模式匹配
- 确保有默认处理器（`@UdpHandler` 或 `@TcpHandler` 不带参数）
- 查看日志，确认消息内容

### 3. 消息发送失败

**问题**: 使用 MessageHelper 发送消息失败

**解决方案**:

- 确保 `ChannelHandlerContext` 有效（连接未关闭）
- 对于 UDP，确保 `InetSocketAddress` 正确
- 检查网络连接状态
- 查看错误日志

### 4. 方法参数不匹配

**问题**: 处理器方法参数不正确，导致调用失败

**解决方案**:

- **UDP 处理器**: 必须包含 `ChannelHandlerContext ctx, InetSocketAddress sender, String data, byte[] binaryData`
- **TCP 处理器**: 必须包含 `ChannelHandlerContext ctx, String data`
- 参数顺序必须正确
- 参数类型必须匹配

### 5. 优先级问题

**问题**: 多个处理器匹配同一条消息，但执行了错误的处理器

**解决方案**:

- 使用 `priority` 参数设置优先级，数值越小优先级越高
- 检查路由模式，确保精确匹配的优先级高于模糊匹配
- 查看日志，确认哪个处理器被调用

---

## 📚 更多资源

- [消息处理器使用文档](MESSAGE_HANDLER_USAGE.md)
- [注解驱动的消息处理机制](ANNOTATION_DRIVEN_MESSAGE_HANDLING.md)
- [Web 应用开发指南](WEB_APPLICATION_DEVELOPMENT_GUIDE.md)
- [项目 README](../README.md)

---

## 🎯 最佳实践

1. **路由设计**: 使用清晰的路由模式，避免过于宽泛的匹配
2. **错误处理**: 在处理器中添加异常处理，避免崩溃
3. **日志记录**: 记录关键操作和错误，便于调试
4. **性能优化**: 对于高频消息，考虑使用异步处理
5. **资源管理**: 及时清理不再使用的连接和资源
6. **消息格式**: 定义清晰的消息格式，便于解析和处理

---

## 🔧 高级用法

### 1. 自定义消息协议

可以定义自己的消息协议格式：

```java
@UdpHandler("game:*")
public void handleGameMessage(ChannelHandlerContext ctx,
                              InetSocketAddress sender,
                              String data,
                              byte[] binaryData) {
    // 解析自定义协议
    GameMessage message = GameMessage.parse(data);

    // 处理消息
    switch (message.getType()) {
        case MOVE:
            handleMove(ctx, sender, message);
            break;
        case ATTACK:
            handleAttack(ctx, sender, message);
            break;
        // ...
    }
}
```

### 2. 状态管理

在处理器中管理连接状态：

```java
@MessageHandler(protocol = "TCP")
@Singleton
public class StatefulHandler {

    private final Map<ChannelHandlerContext, Session> sessions = new ConcurrentHashMap<>();

    @TcpHandler("connect")
    public void handleConnect(ChannelHandlerContext ctx, String data) {
        Session session = new Session();
        sessions.put(ctx, session);
        // ...
    }

    @TcpHandler("disconnect")
    public void handleDisconnect(ChannelHandlerContext ctx, String data) {
        sessions.remove(ctx);
        // ...
    }
}
```

### 3. 异步处理

对于耗时操作，可以使用异步处理：

```java
@UdpHandler("heavy:*")
public void handleHeavyOperation(ChannelHandlerContext ctx,
                                InetSocketAddress sender,
                                String data,
                                byte[] binaryData) {
    // 异步处理
    CompletableFuture.supplyAsync(() -> {
        // 耗时操作
        return processHeavyOperation(data);
    }).thenAccept(result -> {
        messageHelper.sendResponse(ctx, sender, result);
    });
}
```

---

_祝你开发愉快！如有问题，请查看项目文档或提交 Issue。_
