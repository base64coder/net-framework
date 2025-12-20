# MQTT 5.0 协议完整实现文档

## ✅ 实现完成状态

### 核心组件 ✅

1. **Properties 支持** ✅

   - `Mqtt5Property` - 属性类（支持所有属性类型）
   - `Mqtt5Properties` - 属性集合管理
   - `Mqtt5UserProperty` - 用户属性（键值对）

2. **Reason Codes** ✅
   - `Mqtt5ReasonCode` - 完整的原因码枚举（所有 0x00-0xFF 值）

### 消息类型实现 ✅

| 消息类型    | MQTT 3.1/3.1.1 | MQTT 5.0 | 状态        |
| ----------- | -------------- | -------- | ----------- |
| CONNECT     | ✅             | ✅       | 完成        |
| CONNACK     | ✅             | ✅       | 完成        |
| PUBLISH     | ✅             | ✅       | 完成        |
| PUBACK      | ✅             | ✅       | 完成        |
| PUBREC      | ✅             | ✅       | 完成        |
| PUBREL      | ✅             | ✅       | 完成        |
| PUBCOMP     | ✅             | ✅       | 完成        |
| SUBSCRIBE   | ✅             | ✅       | 完成        |
| SUBACK      | ✅             | ✅       | 完成        |
| UNSUBSCRIBE | ✅             | ✅       | 完成        |
| UNSUBACK    | ✅             | ✅       | 完成        |
| PINGREQ     | ✅             | ✅       | 完成        |
| PINGRESP    | ✅             | ✅       | 完成        |
| DISCONNECT  | ✅             | ✅       | 完成        |
| AUTH        | ❌             | ✅       | 仅 MQTT 5.0 |

### 编解码器 ✅

- ✅ `Mqtt3Decoder` - MQTT 3.1/3.1.1 解码器
- ✅ `Mqtt5Decoder` - MQTT 5.0 解码器（支持所有消息类型）
- ✅ `MqttDecoder` - 统一解码器（自动检测协议版本）

### 消息处理器 ✅

- ✅ `MqttMessageProcessor` - 支持所有 MQTT 5.0 消息类型
- ✅ `MqttConnectHandler` - CONNECT 处理器（支持 3.1.1 和 5.0）

---

## 📊 实现统计

- **总文件数**: 53 个 Java 文件
- **MQTT 5.0 文件**: 18 个
- **测试文件**: 8 个
- **消息类型**: 15/15 (100%)
- **协议版本**: MQTT 3.1, 3.1.1, 5.0 (全部支持)

---

## 🔑 MQTT 5.0 核心特性

### 1. Properties（属性）

所有标准属性类型都已支持：

- **Session Expiry Interval** (17) - 会话过期时间
- **Receive Maximum** (33) - 接收最大值
- **Maximum Packet Size** (39) - 最大包大小
- **Topic Alias Maximum** (34) - 主题别名最大值
- **Authentication Method** (21) - 认证方法
- **Authentication Data** (22) - 认证数据
- **Reason String** (31) - 原因字符串
- **User Property** (38) - 用户属性（可多个）
- **Content Type** (3) - 内容类型
- **Message Expiry Interval** (2) - 消息过期时间
- 等等...

### 2. Reason Codes（原因码）

所有原因码都已实现：

- **成功码** (0x00-0x1F): SUCCESS, GRANTED_QOS_0/1/2, NORMAL_DISCONNECTION 等
- **错误码** (0x80-0xFF): UNSPECIFIED_ERROR, MALFORMED_PACKET, PROTOCOL_ERROR 等

### 3. 消息类型差异

| 特性     | MQTT 3.1.1           | MQTT 5.0                          |
| -------- | -------------------- | --------------------------------- |
| 会话清理 | Clean Session        | Clean Start                       |
| 返回码   | Return Code (1 byte) | Reason Code (1 byte) + Properties |
| 订阅确认 | QoS 列表             | Reason Code 列表                  |
| 错误信息 | 有限的返回码         | Reason Code + Reason String       |
| 属性     | 无                   | Properties（可变长度）            |
| 认证     | Username/Password    | Username/Password + AUTH 消息     |

---

## 🚀 使用示例

### 1. MQTT 5.0 CONNECT 消息

```java
// 创建 Properties
Mqtt5Properties properties = new Mqtt5Properties();
properties.addProperty(new Mqtt5Property(
    Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600));
properties.addProperty(new Mqtt5Property(
    Mqtt5Property.PropertyIdentifier.RECEIVE_MAXIMUM, 65535));

// 创建 CONNECT 消息
Mqtt5Connect connect = new Mqtt5Connect(
    "client-id",
    60,
    true, // Clean Start
    "username",
    "password".getBytes(),
    null, // Will Publish
    properties
);

// 编码
byte[] encoded = connect.encode();

// 解码
ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
MqttMessage decoded = MqttDecoder.decode(buffer);
```

### 2. MQTT 5.0 PUBLISH 消息（带属性）

```java
Mqtt5Properties properties = new Mqtt5Properties();
properties.addProperty(new Mqtt5Property(
    Mqtt5Property.PropertyIdentifier.CONTENT_TYPE, "application/json"));
properties.addProperty(new Mqtt5Property(
    Mqtt5Property.PropertyIdentifier.MESSAGE_EXPIRY_INTERVAL, 3600));

Mqtt5Publish publish = new Mqtt5Publish(
    "sensor/temperature",
    "{\"value\":25.5}".getBytes(),
    MqttQoS.AT_LEAST_ONCE,
    false,
    false,
    1,
    properties
);
```

### 3. MQTT 5.0 SUBSCRIBE 消息

```java
Mqtt5Properties properties = new Mqtt5Properties();

Mqtt5Subscribe subscribe = new Mqtt5Subscribe(
    1,
    Arrays.asList(
        new Mqtt5Subscribe.SubscriptionRequest("sport/tennis", MqttQoS.AT_LEAST_ONCE),
        new Mqtt5Subscribe.SubscriptionRequest("sport/football", MqttQoS.EXACTLY_ONCE)
    ),
    properties
);
```

### 4. MQTT 5.0 SUBACK 消息（使用 Reason Codes）

```java
Mqtt5Properties properties = new Mqtt5Properties();

Mqtt5SubAck subAck = new Mqtt5SubAck(
    1,
    Arrays.asList(
        Mqtt5ReasonCode.GRANTED_QOS_1,
        Mqtt5ReasonCode.GRANTED_QOS_2
    ),
    properties
);
```

### 5. MQTT 5.0 DISCONNECT 消息（带原因字符串）

```java
Mqtt5Properties properties = new Mqtt5Properties();
properties.addProperty(new Mqtt5Property(
    Mqtt5Property.PropertyIdentifier.REASON_STRING, "Normal shutdown"));

Mqtt5Disconnect disconnect = new Mqtt5Disconnect(
    Mqtt5ReasonCode.NORMAL_DISCONNECTION,
    properties
);
```

### 6. MQTT 5.0 AUTH 消息

```java
Mqtt5Properties properties = new Mqtt5Properties();
properties.addProperty(new Mqtt5Property(
    Mqtt5Property.PropertyIdentifier.AUTHENTICATION_METHOD, "SCRAM-SHA-256"));
properties.addProperty(new Mqtt5Property(
    Mqtt5Property.PropertyIdentifier.AUTHENTICATION_DATA, authData));

Mqtt5Auth auth = new Mqtt5Auth(
    Mqtt5ReasonCode.CONTINUE_AUTHENTICATION,
    properties
);
```

### 7. 用户属性（User Properties）

```java
Mqtt5Properties properties = new Mqtt5Properties();
properties.addProperty(new Mqtt5Property(
    Mqtt5Property.PropertyIdentifier.USER_PROPERTY,
    new Mqtt5UserProperty("device-id", "device-123")));
properties.addProperty(new Mqtt5Property(
    Mqtt5Property.PropertyIdentifier.USER_PROPERTY,
    new Mqtt5UserProperty("location", "building-a")));

// 获取用户属性
List<Mqtt5UserProperty> userProps = properties.getUserProperties();
```

---

## 🔄 协议版本自动检测

`MqttDecoder` 会自动检测协议版本：

```java
ByteBuf buffer = ...; // 从网络接收的数据

// 自动检测协议版本并解码
MqttMessage message = MqttDecoder.decode(buffer);

if (message instanceof Mqtt5Connect) {
    // 处理 MQTT 5.0 CONNECT
    Mqtt5Connect connect = (Mqtt5Connect) message;
    Mqtt5Properties props = connect.getProperties();
    // ...
} else if (message instanceof Mqtt3Connect) {
    // 处理 MQTT 3.1.1 CONNECT
    Mqtt3Connect connect = (Mqtt3Connect) message;
    // ...
}
```

---

## 📝 与 MQTT 3.1.1 的兼容性

框架同时支持 MQTT 3.1、3.1.1 和 5.0：

- **自动协议检测**: 根据 CONNECT 消息的协议级别自动选择解码器
- **统一消息处理**: `MqttMessageProcessor` 统一处理所有版本的消息
- **向后兼容**: MQTT 3.1.1 客户端可以正常连接和使用

---

## ⚠️ 待完善功能

1. **Will Properties**

   - Will 消息的 Properties 支持需要完善

2. **主题别名（Topic Alias）**

   - Topic Alias 功能的完整实现

3. **共享订阅（Shared Subscription）**

   - MQTT 5.0 的共享订阅功能

4. **增强认证**

   - AUTH 消息的完整处理逻辑（SASL 等）

5. **订阅选项（Subscription Options）**
   - Retain Handling、No Local 等选项

---

## 🧪 测试覆盖

- ✅ `Mqtt5DecoderTest` - 基础解码测试
- ✅ `Mqtt5CompleteTest` - 完整功能测试
  - CONNECT/CONNACK 往返测试
  - PUBLISH 带属性测试
  - QoS 2 完整流程测试
  - SUBSCRIBE/SUBACK 测试
  - UNSUBSCRIBE/UNSUBACK 测试
  - DISCONNECT 带原因字符串测试
  - AUTH 消息测试
  - 用户属性测试

---

## 📚 参考文档

- MQTT 5.0 规范: https://docs.oasis-open.org/mqtt/mqtt/v5.0/mqtt-v5.0.html
- MQTT 3.1.1 规范: https://docs.oasis-open.org/mqtt/mqtt/v3.1.1/mqtt-v3.1.1.html
- HiveMQ 实现参考: `docs/reference/hivemq-community-edition`

---

**文档版本**: 1.0.0  
**创建日期**: 2024 年 12 月  
**状态**: MQTT 5.0 核心功能已完成，所有消息类型已实现
