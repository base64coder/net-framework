# MQTT 协议完整实现计划

## 📋 概述

本文档规划了 MQTT 协议 3.1、3.1.1 和 5.0 版本的完整实现，包括所有消息类型、QoS 支持、会话管理和主题订阅管理。

---

## 🎯 实现目标

### 协议版本支持

- ✅ MQTT 3.1
- ✅ MQTT 3.1.1
- ✅ MQTT 5.0

### 消息类型支持

- ✅ CONNECT / CONNACK
- ✅ PUBLISH / PUBACK / PUBREC / PUBREL / PUBCOMP
- ✅ SUBSCRIBE / SUBACK
- ✅ UNSUBSCRIBE / UNSUBACK
- ✅ PINGREQ / PINGRESP
- ✅ DISCONNECT
- ✅ AUTH (MQTT 5.0)

### QoS 支持

- ✅ QoS 0 (At most once)
- ✅ QoS 1 (At least once)
- ✅ QoS 2 (Exactly once)

### 核心功能

- ✅ 消息编解码
- ✅ 会话管理
- ✅ 主题订阅管理
- ✅ 保留消息 (Retained Messages)
- ✅ Will 消息 (Last Will and Testament)
- ✅ Keep Alive 心跳机制

---

## 📁 文件结构

```
core/src/main/java/com/dtc/core/network/mqtt/
├── message/                          # MQTT 消息类
│   ├── MqttMessageType.java          # 消息类型枚举 ✅
│   ├── MqttProtocolVersion.java     # 协议版本枚举 ✅
│   ├── MqttQoS.java                  # QoS 枚举 ✅
│   ├── MqttMessage.java              # 消息基础接口 ✅
│   ├── connect/                      # CONNECT 消息
│   │   ├── MqttConnect.java          # CONNECT 接口
│   │   ├── Mqtt3Connect.java         # MQTT 3.1/3.1.1 CONNECT
│   │   └── Mqtt5Connect.java         # MQTT 5.0 CONNECT
│   ├── connack/                      # CONNACK 消息
│   │   ├── MqttConnAck.java          # CONNACK 接口
│   │   ├── Mqtt3ConnAck.java         # MQTT 3.1/3.1.1 CONNACK
│   │   ├── Mqtt5ConnAck.java         # MQTT 5.0 CONNACK
│   │   └── MqttConnAckReturnCode.java # 返回码枚举
│   ├── publish/                      # PUBLISH 消息
│   │   ├── MqttPublish.java          # PUBLISH 接口
│   │   ├── Mqtt3Publish.java         # MQTT 3.1/3.1.1 PUBLISH
│   │   └── Mqtt5Publish.java         # MQTT 5.0 PUBLISH
│   ├── puback/                       # PUBACK 消息
│   ├── pubrec/                       # PUBREC 消息
│   ├── pubrel/                       # PUBREL 消息
│   ├── pubcomp/                      # PUBCOMP 消息
│   ├── subscribe/                    # SUBSCRIBE 消息
│   ├── suback/                       # SUBACK 消息
│   ├── unsubscribe/                 # UNSUBSCRIBE 消息
│   ├── unsuback/                     # UNSUBACK 消息
│   ├── pingreq/                      # PINGREQ 消息
│   ├── pingresp/                     # PINGRESP 消息
│   ├── disconnect/                   # DISCONNECT 消息
│   └── auth/                         # AUTH 消息 (MQTT 5.0)
├── codec/                            # 编解码器
│   ├── MqttDecoder.java              # 解码器接口
│   ├── MqttEncoder.java              # 编码器接口
│   ├── Mqtt3Decoder.java             # MQTT 3.1/3.1.1 解码器
│   ├── Mqtt3Encoder.java             # MQTT 3.1/3.1.1 编码器
│   ├── Mqtt5Decoder.java             # MQTT 5.0 解码器
│   └── Mqtt5Encoder.java             # MQTT 5.0 编码器
├── session/                          # 会话管理
│   ├── MqttSession.java              # 会话接口
│   ├── MqttSessionManager.java       # 会话管理器
│   └── MqttSessionStore.java         # 会话存储
├── subscription/                     # 订阅管理
│   ├── MqttSubscription.java         # 订阅接口
│   ├── MqttSubscriptionManager.java  # 订阅管理器
│   └── TopicMatcher.java             # 主题匹配器
└── handler/                          # 消息处理器
    ├── MqttConnectHandler.java       # CONNECT 处理器
    ├── MqttPublishHandler.java       # PUBLISH 处理器
    ├── MqttSubscribeHandler.java     # SUBSCRIBE 处理器
    └── MqttPingHandler.java          # PING 处理器
```

---

## 🔧 实现步骤

### 阶段 1: 基础消息类型 ✅ (已完成)

1. ✅ 创建消息类型枚举 (`MqttMessageType`)
2. ✅ 创建协议版本枚举 (`MqttProtocolVersion`)
3. ✅ 创建 QoS 枚举 (`MqttQoS`)
4. ✅ 创建消息基础接口 (`MqttMessage`)

### 阶段 2: CONNECT/CONNACK 消息 ✅ (已完成)

1. ✅ 实现 `Mqtt3Connect` 类
2. ✅ 实现 `Mqtt3ConnAck` 类
3. ✅ 实现 `MqttConnAckReturnCode` 枚举
4. ✅ 实现 `MqttWillPublish` 类
5. ✅ 实现 CONNECT/CONNACK 编解码器
6. ✅ 实现 `MqttConnectHandler` 处理器

### 阶段 3: PUBLISH 消息系列 ✅ (已完成)

1. ✅ 实现 `Mqtt3Publish` 类
2. ✅ 实现 `Mqtt3PubAck`、`Mqtt3PubRec`、`Mqtt3PubRel`、`Mqtt3PubComp`
3. ✅ 实现 PUBLISH 系列消息编解码器
4. ✅ 实现 QoS 0/1/2 消息处理逻辑（基础实现）

### 阶段 4: SUBSCRIBE/SUBACK 消息 ✅ (已完成)

1. ✅ 实现 `Mqtt3Subscribe` 类
2. ✅ 实现 `Mqtt3SubAck` 类
3. ✅ 实现 SUBSCRIBE/SUBACK 编解码器
4. ✅ 实现订阅处理器

### 阶段 5: 其他消息类型 ✅ (已完成)

1. ✅ 实现 UNSUBSCRIBE/UNSUBACK
2. ✅ 实现 PINGREQ/PINGRESP
3. ✅ 实现 DISCONNECT
4. ⚠️ 实现 AUTH (MQTT 5.0) - 待实现

### 阶段 6: 会话和订阅管理 ✅ (已完成)

1. ✅ 实现 `MqttSession` 会话类
2. ✅ 实现 `MqttSessionManager` 会话管理器
3. ✅ 实现 `MqttSubscriptionManager` 订阅管理器
4. ✅ 实现 `TopicMatcher` 主题匹配器（支持通配符 + 和 #）

### 阶段 7: 测试 ✅ (部分完成)

1. ✅ 单元测试（基础测试）
2. ✅ 集成测试（基础测试）
3. ⚠️ 性能测试 - 待实现

### 阶段 8: MQTT 5.0 支持 ⚠️ (待实现)

1. ⚠️ 实现 MQTT 5.0 消息类
2. ⚠️ 实现 MQTT 5.0 属性（Properties）
3. ⚠️ 实现 MQTT 5.0 原因码（Reason Codes）
4. ⚠️ 实现 MQTT 5.0 编解码器

---

## 📝 详细实现说明

### 1. MQTT 消息格式

#### 固定头部 (Fixed Header)

```
Bit    7    6    5    4    3    2    1    0
      +----+----+----+----+----+----+----+----+
Byte 1| Message Type  | DUP|QoS|RETAIN| Flags|
      +----+----+----+----+----+----+----+----+
Byte 2| Remaining Length (1-4 bytes)          |
      +----+----+----+----+----+----+----+----+
```

#### 可变头部 (Variable Header)

根据消息类型不同而不同。

#### 载荷 (Payload)

根据消息类型不同而不同。

### 2. CONNECT 消息格式

#### MQTT 3.1/3.1.1

```
Fixed Header:
  - Message Type: 1 (CONNECT)
  - Flags: 0x00

Variable Header:
  - Protocol Name: "MQTT" (UTF-8, 2 bytes length + string)
  - Protocol Level: 3 (MQTT 3.1) or 4 (MQTT 3.1.1)
  - Connect Flags: 1 byte
    - Bit 0: Clean Session
    - Bit 1: Will Flag
    - Bit 2-3: Will QoS
    - Bit 4: Will Retain
    - Bit 5: Password Flag
    - Bit 6: Username Flag
    - Bit 7: Reserved (must be 0)
  - Keep Alive: 2 bytes (seconds)

Payload:
  - Client Identifier (UTF-8, 2 bytes length + string)
  - Will Topic (if Will Flag = 1, UTF-8, 2 bytes length + string)
  - Will Message (if Will Flag = 1, 2 bytes length + binary)
  - Username (if Username Flag = 1, UTF-8, 2 bytes length + string)
  - Password (if Password Flag = 1, 2 bytes length + binary)
```

#### MQTT 5.0

在 MQTT 3.1.1 基础上增加：

- Properties (可变长度)
  - Session Expiry Interval
  - Receive Maximum
  - Maximum Packet Size
  - Topic Alias Maximum
  - Request Response Information
  - Request Problem Information
  - User Properties
  - Authentication Method
  - Authentication Data

### 3. CONNACK 消息格式

#### MQTT 3.1/3.1.1

```
Fixed Header:
  - Message Type: 2 (CONNACK)
  - Flags: 0x00

Variable Header:
  - Connect Acknowledge Flags: 1 byte
    - Bit 0: Session Present
    - Bit 1-7: Reserved (must be 0)
  - Return Code: 1 byte
    - 0: Connection Accepted
    - 1: Unacceptable Protocol Version
    - 2: Identifier Rejected
    - 3: Server Unavailable
    - 4: Bad User Name or Password
    - 5: Not Authorized
```

#### MQTT 5.0

在 MQTT 3.1.1 基础上增加：

- Reason Code (1 byte, 替代 Return Code)
- Properties (可变长度)

### 4. PUBLISH 消息格式

```
Fixed Header:
  - Message Type: 3 (PUBLISH)
  - DUP Flag: 1 bit
  - QoS Level: 2 bits (0, 1, or 2)
  - Retain Flag: 1 bit

Variable Header:
  - Topic Name (UTF-8, 2 bytes length + string)
  - Packet Identifier (2 bytes, only if QoS > 0)

Payload:
  - Application Message (binary, variable length)
```

### 5. 主题匹配规则

- **+ (单级通配符)**: 匹配一个主题级别
  - `sport/+/player` 匹配 `sport/tennis/player`，但不匹配 `sport/tennis/player/ranking`
- **# (多级通配符)**: 匹配零个或多个主题级别（必须是最后一个字符）
  - `sport/#` 匹配 `sport/tennis/player` 和 `sport/tennis/player/ranking`

---

## 🧪 测试计划

### 单元测试

1. **消息编解码测试**

   - CONNECT/CONNACK 编解码
   - PUBLISH 系列消息编解码
   - SUBSCRIBE/SUBACK 编解码
   - 所有消息类型的往返编解码测试

2. **协议版本测试**

   - MQTT 3.1 消息处理
   - MQTT 3.1.1 消息处理
   - MQTT 5.0 消息处理
   - 协议版本协商

3. **QoS 测试**

   - QoS 0 消息处理
   - QoS 1 消息确认
   - QoS 2 消息确认流程

4. **主题匹配测试**
   - 精确匹配
   - 单级通配符匹配
   - 多级通配符匹配

### 集成测试

1. **完整连接流程**

   - 客户端连接
   - 认证处理
   - 会话建立

2. **发布订阅流程**

   - 客户端订阅主题
   - 发布消息到主题
   - 消息路由到订阅者

3. **QoS 流程**

   - QoS 1 消息确认
   - QoS 2 完整流程

4. **会话恢复**
   - Clean Session = false
   - 会话持久化
   - 重连后会话恢复

---

## 📚 参考文档

- MQTT 3.1.1 规范: https://docs.oasis-open.org/mqtt/mqtt/v3.1.1/mqtt-v3.1.1.html
- MQTT 5.0 规范: https://docs.oasis-open.org/mqtt/mqtt/v5.0/mqtt-v5.0.html
- HiveMQ 实现参考: `docs/reference/hivemq-community-edition`

---

**文档版本**: 1.0.0  
**创建日期**: 2024 年 12 月  
**状态**: 进行中
