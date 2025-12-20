# Guice 作用域注解问题解决方案

## 问题描述

在 Guice 依赖注入中遇到以下错误：

```
CustomCodecFactory is annotated with Singleton, but scope annotations are not supported for abstract types.
TcpProtocolHandler is annotated with Singleton, but scope annotations are not supported for abstract types.
```

## 问题根源

Guice 不支持在抽象类或接口上使用作用域注解（如 `@Singleton`）。作用域注解只能用于具体的实现类。

## 解决方案

### 1. 移除抽象类上的 @Singleton 注解

**修复前：**
```java
@Singleton
public abstract class CustomCodecFactory {
    // 抽象方法...
}

@Singleton
public abstract class TcpProtocolHandler {
    // 抽象方法...
}
```

**修复后：**
```java
public abstract class CustomCodecFactory {
    // 抽象方法...
}

public abstract class TcpProtocolHandler {
    // 抽象方法...
}
```

### 2. 在 Guice 模块中正确配置绑定

在 `ExtensionDependencyModule` 中配置抽象类到具体实现的绑定：

```java
@Override
protected void configure() {
    // 绑定抽象类到具体实现
    bind(TcpProtocolHandler.class).to(GrpcTcpProtocolHandler.class).asEagerSingleton();
    bind(CustomCodecFactory.class).to(DefaultCustomCodec.class).asEagerSingleton();
}
```

### 3. 确保具体实现类有正确的作用域注解

**具体实现类应该保留 @Singleton 注解：**

```java
@Singleton
public class GrpcTcpProtocolHandler extends TcpProtocolHandler {
    // 具体实现...
}

@Singleton
public class DefaultCustomCodec extends CustomCodecFactory {
    // 具体实现...
}
```

## 完整的修复步骤

### 步骤 1：修复抽象类

**CustomCodecFactory.java**
```java
package com.dtc.core.custom;

import com.dtc.api.annotations.NotNull;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 自定义协议编解码器工厂接口
 * 提供自定义协议的编码和解码功能
 */
public abstract class CustomCodecFactory {
    // 抽象方法定义...
}
```

**TcpProtocolHandler.java**
```java
package com.dtc.core.tcp;

import com.dtc.api.annotations.NotNull;
import io.netty.channel.ChannelHandlerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * TCP 协议处理器抽象类
 * 定义 TCP 协议的处理逻辑
 */
public abstract class TcpProtocolHandler {
    // 抽象方法定义...
}
```

### 步骤 2：确保 Guice 模块配置正确

**ExtensionDependencyModule.java**
```java
@Override
protected void configure() {
    log.info("Configuring extension dependencies...");

    // 注册 MQTT 扩展依赖
    bind(MqttServer.class).asEagerSingleton();
    bind(MqttMessageHandler.class).asEagerSingleton();
    bind(MqttConnectionManager.class).asEagerSingleton();

    // 注册 TCP 扩展依赖
    bind(TcpServer.class).asEagerSingleton();
    bind(TcpMessageHandler.class).asEagerSingleton();
    bind(TcpConnectionManager.class).asEagerSingleton();
    // 绑定抽象类到具体实现
    bind(TcpProtocolHandler.class).to(GrpcTcpProtocolHandler.class).asEagerSingleton();

    // 注册 WebSocket 扩展依赖
    bind(WebSocketServer.class).asEagerSingleton();
    bind(WebSocketMessageHandler.class).asEagerSingleton();
    bind(WebSocketConnectionManager.class).asEagerSingleton();

    // 注册 Custom 扩展依赖
    bind(CustomServer.class).asEagerSingleton();
    bind(CustomMessageHandler.class).asEagerSingleton();
    bind(CustomConnectionManager.class).asEagerSingleton();
    // 绑定抽象类到具体实现
    bind(CustomCodecFactory.class).to(DefaultCustomCodec.class).asEagerSingleton();

    log.info("Extension dependencies configured successfully");
}
```

### 步骤 3：验证具体实现类

**GrpcTcpProtocolHandler.java**
```java
@Singleton
public class GrpcTcpProtocolHandler extends TcpProtocolHandler {
    // 具体实现...
}
```

**DefaultCustomCodec.java**
```java
@Singleton
public class DefaultCustomCodec extends CustomCodecFactory {
    // 具体实现...
}
```

## 最佳实践

### 1. 抽象类设计原则

- **不要**在抽象类上使用作用域注解
- **不要**在接口上使用作用域注解
- 只在具体实现类上使用作用域注解

### 2. Guice 绑定策略

```java
// 正确：绑定抽象类到具体实现
bind(AbstractClass.class).to(ConcreteClass.class).asEagerSingleton();

// 错误：直接在抽象类上使用 @Singleton
@Singleton
public abstract class AbstractClass { }
```

### 3. 依赖注入模式

```java
// 推荐：通过构造函数注入抽象类型
@Inject
public MyService(@NotNull TcpProtocolHandler protocolHandler,
                @NotNull CustomCodecFactory codecFactory) {
    this.protocolHandler = protocolHandler;
    this.codecFactory = codecFactory;
}
```

## 常见错误和解决方案

### 错误 1：在抽象类上使用 @Singleton

**错误代码：**
```java
@Singleton
public abstract class MyAbstractClass {
    // 抽象方法...
}
```

**解决方案：**
```java
public abstract class MyAbstractClass {
    // 抽象方法...
}

// 在 Guice 模块中绑定
bind(MyAbstractClass.class).to(MyConcreteClass.class).asEagerSingleton();
```

### 错误 2：在接口上使用 @Singleton

**错误代码：**
```java
@Singleton
public interface MyInterface {
    void doSomething();
}
```

**解决方案：**
```java
public interface MyInterface {
    void doSomething();
}

// 在 Guice 模块中绑定
bind(MyInterface.class).to(MyImplementation.class).asEagerSingleton();
```

### 错误 3：忘记在具体实现类上使用 @Singleton

**错误代码：**
```java
public class MyConcreteClass extends MyAbstractClass {
    // 实现...
}
```

**解决方案：**
```java
@Singleton
public class MyConcreteClass extends MyAbstractClass {
    // 实现...
}
```

## 验证修复

### 1. 编译检查

```bash
mvn clean compile -pl core
```

### 2. 运行时检查

启动应用程序，检查日志中是否还有 Guice 错误：

```
INFO  - Configuring extension dependencies...
INFO  - Extension dependencies configured successfully
```

### 3. 功能测试

```java
@Test
public void testDependencyInjection() {
    // 测试依赖注入是否正常工作
    TcpProtocolHandler handler = injector.getInstance(TcpProtocolHandler.class);
    assertNotNull("TcpProtocolHandler should be injected", handler);
    
    CustomCodecFactory factory = injector.getInstance(CustomCodecFactory.class);
    assertNotNull("CustomCodecFactory should be injected", factory);
}
```

## 总结

通过移除抽象类上的 `@Singleton` 注解并在 Guice 模块中正确配置绑定，可以解决 Guice 作用域注解错误。关键原则是：

1. ✅ 抽象类和接口不使用作用域注解
2. ✅ 具体实现类使用 `@Singleton` 注解
3. ✅ 在 Guice 模块中配置抽象类到具体实现的绑定
4. ✅ 使用构造函数注入获取依赖

这样既保持了代码的清晰性，又符合 Guice 的设计原则。
