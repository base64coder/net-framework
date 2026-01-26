# net-api 模块依赖关系分析

## 一、net-api 模块自身依赖

### 第三方依赖
- **netty-all** - Netty 网络框架（核心网络库）
- **slf4j-api** - 日志框架 API
- **jackson-databind** - JSON 处理库

### 特点
- ✅ **无内部依赖**：`net-api` 不依赖其他框架模块
- ✅ **基础层**：作为框架的基础 API 层，提供核心接口和抽象

## 二、依赖 net-api 的模块

### Framework 模块（6个）

1. **framework/net-annotations**
   - 用途：注解定义模块
   - 依赖原因：注解处理器可能需要使用 `net-api` 中的接口

2. **framework/net-beans**
   - 用途：Bean 管理模块
   - 依赖原因：Bean 工厂可能需要使用 `net-api` 中的接口

3. **framework/net-context**
   - 用途：应用上下文模块
   - 依赖原因：上下文管理可能需要使用 `net-api` 中的接口

4. **framework/net-core**
   - 用途：框架核心功能模块
   - 依赖原因：核心功能需要网络 API 支持

5. **framework/net-web**（可能）
   - 需要确认是否依赖

6. **framework/net-aop**（可能）
   - 需要确认是否依赖

### Core 模块（1个）

1. **core**
   - 用途：核心业务模块
   - 依赖原因：核心业务逻辑需要网络 API 支持

### Extensions 模块（6个）

1. **extensions**（父模块）
   - 用途：扩展模块父 POM
   - 依赖原因：所有扩展模块都需要 `net-api` 作为基础

2. **extensions/http-extension**
   - 用途：HTTP 协议扩展
   - 依赖原因：HTTP 扩展需要网络 API

3. **extensions/tcp-extension**
   - 用途：TCP 协议扩展
   - 依赖原因：TCP 扩展需要网络 API

4. **extensions/udp-extension**
   - 用途：UDP 协议扩展
   - 依赖原因：UDP 扩展需要网络 API

5. **extensions/websocket-extension**
   - 用途：WebSocket 协议扩展
   - 依赖原因：WebSocket 扩展需要网络 API

6. **extensions/mqtt-extension**
   - 用途：MQTT 协议扩展
   - 依赖原因：MQTT 扩展需要网络 API

7. **extensions/custom-extension**
   - 用途：自定义协议扩展
   - 依赖原因：自定义扩展需要网络 API

## 三、依赖关系图

```
net-api (基础层)
  ├── 无内部依赖
  └── 第三方依赖：netty-all, slf4j-api, jackson-databind

依赖 net-api 的模块：
  ├── Framework 模块
  │   ├── net-annotations
  │   ├── net-beans
  │   ├── net-context
  │   └── net-core
  ├── Core 模块
  │   └── core
  └── Extensions 模块
      ├── extensions (父模块)
      ├── http-extension
      ├── tcp-extension
      ├── udp-extension
      ├── websocket-extension
      ├── mqtt-extension
      └── custom-extension
```

## 四、依赖分析

### net-api 的定位

**基础 API 层**：
- 提供框架的核心接口和抽象
- 定义网络协议扩展的标准接口
- 不依赖其他框架模块，保持独立性

### 为什么这么多模块依赖 net-api？

1. **接口定义**：`net-api` 定义了框架的核心接口（如 `ExtensionMain`, `ProtocolExtension`, `MessageHandler` 等）
2. **扩展系统**：所有扩展模块都需要实现 `net-api` 中定义的接口
3. **协议抽象**：框架模块需要网络协议抽象来支持多协议
4. **统一标准**：通过 `net-api` 统一框架的 API 标准

### 依赖层级

```
Level 0: net-api (基础层，无内部依赖)
  ↓
Level 1: net-annotations, net-beans, net-context, net-core (框架基础模块)
  ↓
Level 2: core (业务核心模块)
  ↓
Level 3: extensions/* (协议扩展模块)
```

## 五、总结

### net-api 的特点

- ✅ **基础层**：位于依赖链的最底层
- ✅ **无内部依赖**：只依赖第三方库
- ✅ **广泛使用**：被 11+ 个模块依赖
- ✅ **核心接口**：定义框架的核心 API

### 依赖统计

- **直接依赖 net-api 的模块**：11+ 个
- **Framework 模块**：4 个（net-annotations, net-beans, net-context, net-core）
- **Core 模块**：1 个（core）
- **Extensions 模块**：6 个（父模块 + 5 个子模块）

### 建议

1. **保持稳定**：`net-api` 作为基础层，接口应该保持稳定
2. **向后兼容**：修改 `net-api` 接口时需要考虑向后兼容性
3. **文档完善**：确保 `net-api` 的接口文档清晰完整
