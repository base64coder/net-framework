# Core 模块包迁移脚本说明

由于文件数量较多（约150个文件），需要系统性地进行迁移。

## 迁移策略

1. **网络协议包迁移**（优先级最高）
   - `com.dtc.core.http.*` → `com.dtc.core.network.http.*`
   - `com.dtc.core.tcp.*` → `com.dtc.core.network.tcp.*`
   - `com.dtc.core.udp.*` → `com.dtc.core.network.udp.*`
   - `com.dtc.core.websocket.*` → `com.dtc.core.network.websocket.*`
   - `com.dtc.core.mqtt.*` → `com.dtc.core.network.mqtt.*`
   - `com.dtc.core.custom.*` → `com.dtc.core.network.custom.*`
   - `com.dtc.core.netty.*` → `com.dtc.core.network.netty.*`

2. **序列化包迁移**
   - `com.dtc.core.protobuf.*` → `com.dtc.core.serialization.protobuf.*`

3. **启动相关包迁移**
   - `com.dtc.core.bootstrap.NetworkServiceLauncher` → `com.dtc.core.bootstrap.launcher.NetworkServiceLauncher`
   - `com.dtc.core.bootstrap.ServiceConfigManager` → `com.dtc.core.bootstrap.config.ServiceConfigManager`
   - `com.dtc.core.bootstrap.ServerStatusDisplay` → `com.dtc.core.bootstrap.launcher.ServerStatusDisplay`
   - `com.dtc.core.bootstrap.StartupBanner` → `com.dtc.core.bootstrap.launcher.StartupBanner`
   - `com.dtc.core.config.*` → `com.dtc.core.bootstrap.config.*`（合并到 bootstrap.config）

## 需要更新的文件

### 核心文件
- `core/src/main/java/com/dtc/core/NetworkService.java`
- `core/src/main/java/com/dtc/core/bootstrap/ioc/ExtensionDependencyModule.java`
- `core/src/main/java/com/dtc/core/bootstrap/ioc/GuiceContainerFactory.java`
- `core/src/main/java/com/dtc/core/bootstrap/ioc/NettyModule.java`
- `core/src/main/java/com/dtc/core/bootstrap/ioc/CodecModule.java`
- `core/src/main/java/com/dtc/core/messaging/NetworkMessageConsumer.java`
- `core/src/main/java/com/dtc/core/netty/PipelineConfigurer.java`

### 扩展模块
- `extensions/http-extension/**`
- `extensions/tcp-extension/**`
- `extensions/udp-extension/**`
- `extensions/websocket-extension/**`
- `extensions/mqtt-extension/**`
- `extensions/custom-extension/**`

## 迁移步骤

由于文件数量较多，将使用工具逐个包进行迁移，同时更新所有引用。

