# 自定义编解码器指南

## 概述

自定义协议扩展支持通过依赖注入的方式提供编解码器实现，让用户可以灵活地自定义消息的编码和解码逻辑。

## 架构设计

### 1. 编解码器接口

```java
@Singleton
public abstract class CustomCodec {
    public abstract void decode(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf in, @NotNull java.util.List<Object> out) throws Exception;
    public abstract void encode(@NotNull ChannelHandlerContext ctx, @NotNull Object msg, @NotNull ByteBuf out) throws Exception;
    public abstract String getCodecName();
    public abstract String getCodecVersion();
    public abstract boolean supports(@NotNull Class<?> messageType);
}
```

### 2. 默认实现

系统提供了 `DefaultCustomCodec` 作为默认的长度前缀编解码器实现。

### 3. 扩展实现

用户可以通过实现 `CustomCodec` 抽象类来创建自定义的编解码器。

## 使用方式

### 1. 实现自定义编解码器

```java
@Singleton
public class MyCustomCodec extends CustomCodec {
    
    @Override
    public void decode(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf in, @NotNull java.util.List<Object> out) throws Exception {
        // 实现自定义解码逻辑
    }
    
    @Override
    public void encode(@NotNull ChannelHandlerContext ctx, @NotNull Object msg, @NotNull ByteBuf out) throws Exception {
        // 实现自定义编码逻辑
    }
    
    @Override
    @NotNull
    public String getCodecName() {
        return "MyCustomCodec";
    }
    
    @Override
    @NotNull
    public String getCodecVersion() {
        return "1.0.0";
    }
    
    @Override
    public boolean supports(@NotNull Class<?> messageType) {
        return String.class.isAssignableFrom(messageType);
    }
}
```

### 2. 配置 Guice 模块

在 `ExtensionDependencyModule` 中绑定自定义编解码器：

```java
// 绑定自定义编解码器
bind(CustomCodec.class).to(MyCustomCodec.class).asEagerSingleton();
```

### 3. 使用示例

#### JSON 编解码器示例

```java
@Singleton
public class JsonCustomCodec extends CustomCodec {
    private final ObjectMapper objectMapper;
    
    public JsonCustomCodec() {
        this.objectMapper = new ObjectMapper();
    }
    
    @Override
    public void decode(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf in, @NotNull java.util.List<Object> out) throws Exception {
        // 读取消息长度
        int messageLength = in.readInt();
        if (in.readableBytes() < messageLength) {
            in.resetReaderIndex();
            return;
        }
        
        // 读取 JSON 消息
        byte[] messageBytes = new byte[messageLength];
        in.readBytes(messageBytes);
        String jsonMessage = new String(messageBytes, StandardCharsets.UTF_8);
        
        // 解析 JSON
        Object parsedMessage = objectMapper.readValue(jsonMessage, Object.class);
        out.add(parsedMessage);
    }
    
    @Override
    public void encode(@NotNull ChannelHandlerContext ctx, @NotNull Object msg, @NotNull ByteBuf out) throws Exception {
        // 序列化为 JSON
        String jsonMessage = objectMapper.writeValueAsString(msg);
        byte[] messageBytes = jsonMessage.getBytes(StandardCharsets.UTF_8);
        
        // 写入长度和内容
        out.writeInt(messageBytes.length);
        out.writeBytes(messageBytes);
    }
}
```

#### 二进制编解码器示例

```java
@Singleton
public class BinaryCustomCodec extends CustomCodec {
    
    @Override
    public void decode(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf in, @NotNull java.util.List<Object> out) throws Exception {
        // 实现二进制解码逻辑
        if (in.readableBytes() < 8) {
            return;
        }
        
        // 读取消息类型（4字节）
        int messageType = in.readInt();
        // 读取消息长度（4字节）
        int messageLength = in.readInt();
        
        if (in.readableBytes() < messageLength) {
            in.resetReaderIndex();
            return;
        }
        
        // 读取消息内容
        byte[] messageBytes = new byte[messageLength];
        in.readBytes(messageBytes);
        
        // 创建消息对象
        BinaryMessage message = new BinaryMessage(messageType, messageBytes);
        out.add(message);
    }
    
    @Override
    public void encode(@NotNull ChannelHandlerContext ctx, @NotNull Object msg, @NotNull ByteBuf out) throws Exception {
        if (msg instanceof BinaryMessage) {
            BinaryMessage binaryMsg = (BinaryMessage) msg;
            
            // 写入消息类型
            out.writeInt(binaryMsg.getType());
            // 写入消息长度
            out.writeInt(binaryMsg.getData().length);
            // 写入消息内容
            out.writeBytes(binaryMsg.getData());
        }
    }
}
```

## 配置方式

### 1. 使用默认编解码器

```java
// 在 ExtensionDependencyModule 中
bind(CustomCodec.class).to(DefaultCustomCodec.class).asEagerSingleton();
```

### 2. 使用自定义编解码器

```java
// 在 ExtensionDependencyModule 中
bind(CustomCodec.class).to(MyCustomCodec.class).asEagerSingleton();
```

### 3. 使用 JSON 编解码器

```java
// 在 ExtensionDependencyModule 中
bind(CustomCodec.class).to(JsonCustomCodec.class).asEagerSingleton();
```

## 优势

1. **灵活性**: 用户可以根据需要实现自定义的编解码逻辑
2. **可扩展性**: 支持多种编解码器实现
3. **依赖注入**: 通过 Guice 容器管理编解码器生命周期
4. **统一接口**: 所有编解码器都遵循相同的接口规范
5. **易于测试**: 编解码器可以独立进行单元测试

## 注意事项

1. 编解码器必须是线程安全的
2. 编解码器应该处理异常情况
3. 编解码器应该支持消息的完整性检查
4. 编解码器应该提供适当的日志记录

## 总结

通过自定义编解码器，用户可以灵活地实现各种协议的消息编码和解码逻辑，满足不同业务场景的需求。系统提供了统一的接口和依赖注入机制，使得编解码器的实现和使用都变得简单和可维护。
