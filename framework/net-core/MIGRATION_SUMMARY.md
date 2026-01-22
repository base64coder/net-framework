# Core 模块迁移到 net-core 总结

## 迁移概览

将 `core` 模块中的**框架核心功能**迁移到 `framework/net-core` 模块，实现框架核心与应用实现的分离。

## 快速参考

### ✅ 必须迁移（高优先级）

1. **生命周期管理** (`lifecycle/`)
   - `LifecycleComponent.java` - 生命周期组件接口
   - `LifecycleManager.java` - 生命周期管理器

2. **扩展系统** (`extensions/`)
   - `NetworkExtension.java` - 扩展接口
   - `ExtensionManager.java` - 扩展管理器
   - `ExtensionBootstrap.java` - 扩展启动器
   - 其他扩展相关类

### ✅ 建议迁移（中优先级）

3. **消息处理接口** (`messaging/`)
   - `NetworkMessageQueue.java` - 消息队列接口
   - `NetworkMessageConsumer.java` - 消息消费者接口
   - `NetworkMessageEvent.java` - 消息事件模型
   - `MessageHandlerRegistry.java` - 消息处理器注册表

4. **序列化接口** (`serialization/`)
   - `ProtobufSerializer.java` - Protobuf序列化器接口
   - `SerializationCacheManager.java` - 序列化缓存管理器

5. **队列接口** (`queue/`)
   - `QueueConsumer.java` - 队列消费者接口
   - `DisruptorQueue.java` - Disruptor队列实现

6. **指标收集** (`metrics/`)
   - `MetricsCollector.java` - 指标收集器
   - `MetricsRegistry.java` - 指标注册表

7. **统计接口** (`statistics/`)
   - `StatisticsAware.java` - 统计感知接口
   - `StatisticsCollector.java` - 统计收集器

8. **诊断接口** (`diagnostic/`)
   - `DiagnosticService.java` - 诊断服务接口
   - `HealthChecker.java` - 健康检查器接口

### ⚠️ 可选迁移（低优先级）

9. **安全接口** (`security/`)
   - `SecurityManager.java` - 安全管理器接口
   - `AuthenticationService.java` - 认证服务接口
   - `AuthorizationService.java` - 授权服务接口

10. **验证接口** (`validation/`)
    - `AnnotationValidator.java` - 注解验证器接口

### ❌ 不建议迁移

- **网络协议实现** (`network/`) - 应用层实现，通过扩展机制提供
- **持久化实现** (`persistence/`) - 应用层实现，框架已有 `net-persistent` 模块
- **Web 实现** (`web/`) - 应用层实现，框架已有 `net-web` 模块
- **启动引导** (`bootstrap/`) - 应用特定的配置和启动器
- **NetworkService 主类** - 应用入口，保留在 `core` 模块

## 包名映射

| 原包名 | 新包名 |
|--------|--------|
| `com.dtc.core.*` | `com.dtc.framework.core.*` |

## 迁移步骤

1. **准备阶段**
   - ✅ 已更新 `framework/pom.xml` 添加 `net-core` 模块
   - ✅ 已更新 `net-core/pom.xml` 添加必要依赖

2. **迁移阶段**
   - 按优先级顺序迁移各个包
   - 更新包名和导入语句
   - 更新 IoC 模块配置

3. **测试阶段**
   - 编译测试
   - 功能测试
   - 集成测试

## 详细方案

请参考 [MIGRATION_PLAN.md](./MIGRATION_PLAN.md) 获取完整的迁移方案和详细说明。
