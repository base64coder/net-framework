# Core 模块到 net-core 迁移方案

## 一、迁移原则

1. **框架核心功能**：通用的、可复用的框架基础设施应迁移到 `framework/net-core`
2. **应用特定实现**：与具体业务或协议实现相关的代码保留在 `core` 模块
3. **接口与实现分离**：核心接口和抽象类迁移，具体实现可保留在 `core` 或通过扩展机制提供

## 二、可迁移的包和类

### 2.1 生命周期管理 (lifecycle) ✅ **强烈建议迁移**

**路径**: `core/src/main/java/com/dtc/core/lifecycle/`

**迁移内容**:
- `LifecycleComponent.java` - 生命周期组件接口（框架核心接口）
- `LifecycleManager.java` - 生命周期管理器（框架核心功能）

**理由**: 生命周期管理是框架的基础能力，应该作为框架核心功能提供。

**迁移后路径**: `framework/net-core/src/main/java/com/dtc/framework/core/lifecycle/`

---

### 2.2 扩展系统 (extensions) ✅ **强烈建议迁移**

**路径**: `core/src/main/java/com/dtc/core/extensions/`

**迁移内容**:
- `NetworkExtension.java` - 扩展接口（框架核心接口）
- `ExtensionManager.java` - 扩展管理器（框架核心功能）
- `ExtensionBootstrap.java` - 扩展启动器（框架核心功能）
- `ExtensionLoader.java` - 扩展加载器（框架核心功能）
- `ExtensionLifecycleHandler.java` - 扩展生命周期处理器（框架核心功能）
- `ExtensionShutdownManager.java` - 扩展关闭管理器（框架核心功能）
- `GracefulShutdownExtension.java` - 优雅关闭扩展（框架核心功能）
- `ExtensionCreationManager.java` - 扩展创建管理器（框架核心功能）
- `ExtensionMethodInterceptor.java` - 扩展方法拦截器（框架核心功能）
- `ByteBuddyFactory.java` - ByteBuddy工厂（框架工具类）
- `model/ExtensionMetadata.java` - 扩展元数据模型（框架核心模型）
- `model/ExtensionConfig.java` - 扩展配置模型（框架核心模型）

**理由**: 扩展系统是框架的核心能力，应该作为框架基础设施提供。

**迁移后路径**: `framework/net-core/src/main/java/com/dtc/framework/core/extensions/`

---

### 2.3 消息处理核心接口 (messaging) ✅ **建议迁移接口**

**路径**: `core/src/main/java/com/dtc/core/messaging/`

**迁移内容（接口和抽象类）**:
- `NetworkMessageHandler.java` - 消息处理器接口（可抽象为接口）
- `NetworkMessageQueue.java` - 消息队列接口（框架核心接口）
- `NetworkMessageConsumer.java` - 消息消费者接口（框架核心接口）
- `NetworkMessageEvent.java` - 消息事件模型（框架核心模型）
- `NetworkMessageEventFactory.java` - 消息事件工厂（框架核心工厂）
- `MessageHandlerRegistry.java` - 消息处理器注册表（框架核心功能）

**保留内容（具体实现）**:
- `handler/` 包下的具体处理器实现保留在 `core` 模块

**理由**: 消息处理的核心抽象应该作为框架接口，具体实现可以保留在应用层。

**迁移后路径**: `framework/net-core/src/main/java/com/dtc/framework/core/messaging/`

---

### 2.4 序列化核心接口 (serialization) ✅ **建议迁移接口**

**路径**: `core/src/main/java/com/dtc/core/serialization/`

**迁移内容（接口和抽象类）**:
- `ProtobufSerializer.java` - Protobuf序列化器接口（可抽象为接口）
- `SerializationCacheManager.java` - 序列化缓存管理器（框架工具类）

**保留内容（具体实现）**:
- `OptimizedProtobufSerializer.java` - 优化实现保留在 `core`
- `BatchProtobufProcessor.java` - 批处理实现保留在 `core`

**理由**: 序列化是框架的基础能力，核心接口应该作为框架提供。

**迁移后路径**: `framework/net-core/src/main/java/com/dtc/framework/core/serialization/`

---

### 2.5 队列核心接口 (queue) ✅ **建议迁移接口**

**路径**: `core/src/main/java/com/dtc/core/queue/`

**迁移内容**:
- `QueueConsumer.java` - 队列消费者接口（框架核心接口）
- `DisruptorQueue.java` - Disruptor队列实现（框架核心实现，但可考虑抽象）

**理由**: 队列是框架的基础设施，应该作为框架核心功能提供。

**迁移后路径**: `framework/net-core/src/main/java/com/dtc/framework/core/queue/`

---

### 2.6 指标收集核心接口 (metrics) ✅ **建议迁移**

**路径**: `core/src/main/java/com/dtc/core/metrics/`

**迁移内容**:
- `MetricsCollector.java` - 指标收集器（框架核心功能）
- `MetricsRegistry.java` - 指标注册表（框架核心功能）

**理由**: 指标收集是框架的通用能力，应该作为框架基础设施提供。

**迁移后路径**: `framework/net-core/src/main/java/com/dtc/framework/core/metrics/`

---

### 2.7 统计核心接口 (statistics) ✅ **建议迁移**

**路径**: `core/src/main/java/com/dtc/core/statistics/`

**迁移内容**:
- `StatisticsAware.java` - 统计感知接口（框架核心接口）
- `StatisticsCollector.java` - 统计收集器（框架核心功能）

**理由**: 统计功能是框架的通用能力。

**迁移后路径**: `framework/net-core/src/main/java/com/dtc/framework/core/statistics/`

---

### 2.8 诊断核心接口 (diagnostic) ✅ **建议迁移**

**路径**: `core/src/main/java/com/dtc/core/diagnostic/`

**迁移内容**:
- `DiagnosticService.java` - 诊断服务接口（框架核心接口）
- `HealthChecker.java` - 健康检查器接口（框架核心接口）

**理由**: 诊断和健康检查是框架的基础能力。

**迁移后路径**: `framework/net-core/src/main/java/com/dtc/framework/core/diagnostic/`

---

### 2.9 安全核心接口 (security) ✅ **建议迁移接口**

**路径**: `core/src/main/java/com/dtc/core/security/`

**迁移内容（接口）**:
- `SecurityManager.java` - 安全管理器接口（可抽象为接口）
- `AuthenticationService.java` - 认证服务接口（框架核心接口）
- `AuthorizationService.java` - 授权服务接口（框架核心接口）

**理由**: 安全是框架的基础能力，核心接口应该作为框架提供。

**迁移后路径**: `framework/net-core/src/main/java/com/dtc/framework/core/security/`

---

### 2.10 验证核心接口 (validation) ✅ **建议迁移接口**

**路径**: `core/src/main/java/com/dtc/core/validation/`

**迁移内容（接口）**:
- `AnnotationValidator.java` - 注解验证器接口（框架核心接口）

**保留内容**:
- `ValidationInterceptor.java` - 验证拦截器实现保留在 `core`
- `ValidationExample.java` - 示例代码保留在 `core`

**理由**: 验证是框架的基础能力，核心接口应该作为框架提供。

**迁移后路径**: `framework/net-core/src/main/java/com/dtc/framework/core/validation/`

---

### 2.11 AOP 适配器 (aop) ⚠️ **可选迁移**

**路径**: `core/src/main/java/com/dtc/core/aop/`

**迁移内容**:
- `ReflectiveMethodInvocationAdapter.java` - 反射方法调用适配器（框架工具类）

**理由**: 这是框架 AOP 的适配器，如果与框架 AOP 模块紧密相关，可以考虑迁移。

**迁移后路径**: `framework/net-core/src/main/java/com/dtc/framework/core/aop/`

---

## 三、不建议迁移的包和类

### 3.1 网络协议实现 (network) ❌ **不建议迁移**

**路径**: `core/src/main/java/com/dtc/core/network/`

**保留理由**: 
- 这些是具体的协议实现（TCP/UDP/WebSocket/MQTT/HTTP），属于应用层实现
- 应该通过扩展机制（extensions）提供，而不是作为框架核心

**包含内容**:
- `network/tcp/` - TCP 协议实现
- `network/udp/` - UDP 协议实现
- `network/websocket/` - WebSocket 协议实现
- `network/mqtt/` - MQTT 协议实现
- `network/http/` - HTTP 协议实现
- `network/netty/` - Netty 相关实现

---

### 3.2 持久化实现 (persistence) ❌ **不建议迁移**

**路径**: `core/src/main/java/com/dtc/core/persistence/`

**保留理由**: 
- 这些是具体的持久化实现，属于应用层
- 框架已经有 `net-persistent` 模块提供持久化抽象

**包含内容**:
- 所有持久化相关的实现类

---

### 3.3 Web 实现 (web) ❌ **不建议迁移**

**路径**: `core/src/main/java/com/dtc/core/web/`

**保留理由**: 
- 这些是具体的 Web 实现，属于应用层
- 框架已经有 `net-web` 模块提供 Web 抽象

**包含内容**:
- 所有 Web 相关的实现类

---

### 3.4 启动引导 (bootstrap) ⚠️ **部分迁移**

**路径**: `core/src/main/java/com/dtc/core/bootstrap/`

**分析**:
- `bootstrap/ioc/IoCContainerFactory.java` - 这是应用特定的容器工厂，不建议迁移
- `bootstrap/config/` - 服务器配置相关，属于应用层，不建议迁移
- `bootstrap/launcher/` - 启动器相关，属于应用层，不建议迁移
- `bootstrap/autoconfigure/` - 自动配置相关，可以考虑迁移到框架

**建议**: 
- 自动配置相关的通用机制可以迁移
- 应用特定的配置和启动器保留在 `core`

---

### 3.5 集群注册 (cluster) ❌ **不建议迁移**

**路径**: `core/src/main/java/com/dtc/core/cluster/`

**保留理由**: 
- 这是应用特定的集群注册实现
- 框架已经有 `net-cluster` 模块提供集群抽象

---

### 3.6 NetworkService 主类 ❌ **不建议迁移**

**路径**: `core/src/main/java/com/dtc/core/NetworkService.java`

**保留理由**: 
- 这是应用的主入口类，应该保留在 `core` 模块

---

## 四、迁移步骤

### 阶段一：准备阶段

1. **更新 framework/pom.xml**
   - 在 `<modules>` 中添加 `net-core` 模块

2. **更新 net-core/pom.xml**
   - 添加必要的依赖（net-api, net-annotations, net-beans, net-context 等）
   - 添加必要的第三方依赖（如 Disruptor, ByteBuddy 等）

### 阶段二：迁移核心接口和抽象类

按以下顺序迁移：

1. **生命周期管理** (lifecycle)
2. **扩展系统** (extensions)
3. **消息处理接口** (messaging)
4. **序列化接口** (serialization)
5. **队列接口** (queue)
6. **指标收集** (metrics)
7. **统计接口** (statistics)
8. **诊断接口** (diagnostic)
9. **安全接口** (security)
10. **验证接口** (validation)

### 阶段三：更新依赖和引用

1. **更新 core 模块的 pom.xml**
   - 添加对 `net-core` 的依赖

2. **更新包名和导入**
   - 将迁移的类的包名从 `com.dtc.core.*` 改为 `com.dtc.framework.core.*`
   - 更新所有引用这些类的地方的 import 语句

3. **更新 IoC 模块配置**
   - 更新 `bootstrap/ioc/` 下的模块配置，确保能正确扫描和注册迁移后的类

### 阶段四：测试和验证

1. **编译测试**
   - 确保所有模块能正常编译

2. **功能测试**
   - 确保迁移后的功能正常工作

3. **集成测试**
   - 确保扩展系统、生命周期管理等核心功能正常

---

## 五、包名映射表

| 原包名 | 新包名 |
|--------|--------|
| `com.dtc.core.lifecycle` | `com.dtc.framework.core.lifecycle` |
| `com.dtc.core.extensions` | `com.dtc.framework.core.extensions` |
| `com.dtc.core.messaging` | `com.dtc.framework.core.messaging` |
| `com.dtc.core.serialization` | `com.dtc.framework.core.serialization` |
| `com.dtc.core.queue` | `com.dtc.framework.core.queue` |
| `com.dtc.core.metrics` | `com.dtc.framework.core.metrics` |
| `com.dtc.core.statistics` | `com.dtc.framework.core.statistics` |
| `com.dtc.core.diagnostic` | `com.dtc.framework.core.diagnostic` |
| `com.dtc.core.security` | `com.dtc.framework.core.security` |
| `com.dtc.core.validation` | `com.dtc.framework.core.validation` |
| `com.dtc.core.aop` | `com.dtc.framework.core.aop` |

---

## 六、注意事项

1. **向后兼容性**
   - 考虑在 `core` 模块中保留一些适配器类，以保持向后兼容
   - 或者提供迁移工具自动更新引用

2. **循环依赖**
   - 确保 `net-core` 不依赖 `core` 模块
   - `net-core` 应该只依赖其他 framework 模块

3. **测试覆盖**
   - 迁移后需要确保所有相关测试都能通过

4. **文档更新**
   - 更新相关文档，说明新的包结构

---

## 七、迁移优先级

### 高优先级（必须迁移）
1. ✅ 生命周期管理 (lifecycle)
2. ✅ 扩展系统 (extensions)

### 中优先级（建议迁移）
3. ✅ 消息处理接口 (messaging)
4. ✅ 序列化接口 (serialization)
5. ✅ 队列接口 (queue)
6. ✅ 指标收集 (metrics)
7. ✅ 统计接口 (statistics)
8. ✅ 诊断接口 (diagnostic)

### 低优先级（可选迁移）
9. ⚠️ 安全接口 (security)
10. ⚠️ 验证接口 (validation)
11. ⚠️ AOP 适配器 (aop)

---

## 八、总结

通过这次迁移，可以实现：
- **框架核心功能**与**应用实现**的清晰分离
- 提高框架的**可复用性**和**可扩展性**
- 使 `net-core` 成为框架的**核心基础设施模块**
- 为后续的框架演进打下良好基础
