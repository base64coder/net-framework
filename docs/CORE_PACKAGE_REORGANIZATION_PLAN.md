# Core 模块包命名重构方案

## 当前问题分析

### 1. 包名层级不一致

当前 core 模块下的包结构存在以下问题：

- **混合的层级结构**：
  - `com.dtc.core.bootstrap.ioc.*` - 使用了 `bootstrap.ioc` 子包
  - `com.dtc.core.web.*` - 直接使用功能名
  - `com.dtc.core.messaging.*` - 直接使用功能名
  - `com.dtc.core.extensions.*` - 直接使用功能名
  - 等等...

- **命名不统一**：
  - 有些功能使用 `bootstrap.ioc` 子包，有些直接使用功能名
  - 没有统一的命名规范

### 2. 当前包结构

```
com.dtc.core/
├── bootstrap/              # 启动相关
│   ├── ioc/               # IoC 相关（层级过深）
│   ├── NetworkServiceLauncher.java
│   ├── ServiceConfigManager.java
│   └── ...
├── config/                 # 配置相关
├── custom/                 # 自定义协议
├── diagnostic/            # 诊断服务
├── extensions/            # 扩展系统
├── http/                   # HTTP 服务
├── lifecycle/              # 生命周期
├── messaging/              # 消息处理
├── metrics/                # 指标收集
├── mqtt/                   # MQTT 协议
├── netty/                  # Netty 网络层
├── persistence/            # 持久化
├── protobuf/               # Protobuf 序列化
├── queue/                  # 队列
├── security/               # 安全
├── serialization/          # 序列化
├── statistics/             # 统计
├── tcp/                    # TCP 协议
├── udp/                    # UDP 协议
├── validation/             # 验证
├── web/                    # Web 框架
└── websocket/              # WebSocket 协议
```

## 统一命名方案

### 方案：统一使用 `com.dtc.core.*` 命名空间，按功能分类

#### 新的包结构

```
com.dtc.core/
├── bootstrap/              # 启动和引导
│   ├── ioc/               # IoC 容器配置（保留，但简化）
│   ├── launcher/           # 启动器
│   └── config/             # 配置管理
├── network/                # 网络协议层（统一）
│   ├── http/              # HTTP
│   ├── tcp/                # TCP
│   ├── udp/                # UDP
│   ├── websocket/          # WebSocket
│   ├── mqtt/               # MQTT
│   ├── custom/             # 自定义协议
│   └── netty/              # Netty 底层
├── messaging/              # 消息处理（保留）
├── persistence/            # 持久化（保留）
├── web/                    # Web 框架（保留）
├── extensions/             # 扩展系统（保留）
├── security/               # 安全（保留）
├── validation/             # 验证（保留）
├── metrics/                # 指标（保留）
├── statistics/             # 统计（保留）
├── diagnostic/             # 诊断（保留）
├── lifecycle/              # 生命周期（保留）
├── serialization/          # 序列化（保留）
│   └── protobuf/           # Protobuf（移到 serialization 下）
└── queue/                  # 队列（保留）
```

### 主要变更

1. **网络协议统一**：
   - 所有网络协议相关代码移到 `com.dtc.core.network.*` 下
   - `http`, `tcp`, `udp`, `websocket`, `mqtt`, `custom` 都作为 `network` 的子包

2. **启动相关简化**：
   - `bootstrap.ioc` 保留，但明确其用途
   - 启动器相关代码统一到 `bootstrap.launcher`
   - 配置管理统一到 `bootstrap.config`

3. **序列化统一**：
   - `protobuf` 移到 `serialization.protobuf`

## 实施步骤

### 阶段1：创建新的包结构
1. 创建 `com.dtc.core.network.*` 包结构
2. 创建 `com.dtc.core.bootstrap.launcher` 包
3. 创建 `com.dtc.core.bootstrap.config` 包
4. 创建 `com.dtc.core.serialization.protobuf` 包

### 阶段2：迁移网络协议相关代码
1. 迁移 `http` → `network.http`
2. 迁移 `tcp` → `network.tcp`
3. 迁移 `udp` → `network.udp`
4. 迁移 `websocket` → `network.websocket`
5. 迁移 `mqtt` → `network.mqtt`
6. 迁移 `custom` → `network.custom`
7. 迁移 `netty` → `network.netty`

### 阶段3：迁移启动相关代码
1. 迁移启动器相关代码到 `bootstrap.launcher`
2. 迁移配置管理到 `bootstrap.config`
3. 保留 `bootstrap.ioc` 用于 IoC 容器配置

### 阶段4：迁移序列化相关代码
1. 迁移 `protobuf` → `serialization.protobuf`

### 阶段5：更新导入语句
1. 更新所有导入语句
2. 更新所有引用

### 阶段6：更新 Maven 配置
1. 检查是否有需要更新的配置

## 优势

1. **统一命名空间**：所有网络协议相关代码都在 `network.*` 下
2. **清晰的功能划分**：按功能分类，易于理解
3. **易于扩展**：新增协议时，命名规范清晰
4. **减少层级**：简化包结构，提高可维护性

## 注意事项

1. **向后兼容**：由于是新框架，可以直接重命名，不需要保留旧名称
2. **测试验证**：重构后需要全面测试，确保功能正常
3. **文档更新**：需要更新相关文档

