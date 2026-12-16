---
trigger: glob
globs: "**/*.java, **/*.proto, **/pom.xml, **/*.yml, **/*.yaml"
description: "net-framework 代码审查与编码防呆规范：Netty 内存与线程安全、Disruptor 消息处理链、多协议编解码与状态机、Guice 组装、模块分层及测试门禁。"
---

# 代码审查规范（net-framework）

> 执行流程见 [`.agents/skills/net-code-review/SKILL.md`](../skills/net-code-review/SKILL.md)，独立只读审查使用 `net-java-reviewer` 子代理（`invoke_subagent`）。
> 检查项全部源自 `net-framework` 的真实架构边界与历史缺陷修复记录。

## 1. 分级与通过标准

| 级别 | 含义 | 处置 |
| --- | --- | --- |
| **CRITICAL** | Netty `ByteBuf` 直接内存泄漏 / EventLoop 线程阻塞卡死网关 / 协议帧越界或拆包错位串包 / 并发竞态致连接假死或 PacketId 耗尽 | 阻断，必须修 |
| **HIGH** | 违反 `GEMINI.md` §2 硬约束（混入 Spring/ORM/AOP/`javax.*`/`extension.xml`/反向依赖）/ 异常被吞致客户端无响应或误 reset / 破坏协议契约未登记 | 阻断，必须修或由需求方明确拍板接受 |
| **MEDIUM** | 缺少异常分支单测、覆盖率缺口、配置热刷新未对齐、热路径存在可避免的装箱或锁竞争 | 记录，尽量本轮修 |
| **LOW** | 命名、日志粒度、注释与文档同步 | 可选 |

**通过标准** = CRITICAL / HIGH 为零，且 §3 对应层级的命令已执行并贴出原始结果。每条发现必须给出：**`文件:行号` + 具体失败场景（什么帧输入 / 并发时序 → 什么泄漏、错包或异常结果）+ 修复方法**。说不出具体失败场景的不算有效发现。

---

## 2. 检查清单

### 2.1 Netty 内存与线程安全（CRITICAL）

- [ ] **`ByteBuf` 引用计数闭合**：入站 `ByteBuf` 跨线程发布到 `NetworkMessageQueue`（Disruptor）前，已提取为字节数组/协议消息对象或显式配对 `retain()` / `release()`；解码报错、队列满拒绝、异常 catch 分支均确保释放，无 Direct Memory 泄漏。
- [ ] **EventLoop 绝不阻塞**：`ChannelInboundHandler` / `ChannelOutboundHandler` / `ByteToMessageDecoder` 内无同步网络请求、无磁盘阻塞读写、无重锁等待、无 `Thread.sleep`。
- [ ] **粘包半包与长度上限**：自定义或协议 `ByteToMessageDecoder` 在可读字节不足时正确复位 `readerIndex` 等待后续帧，且配置了合理的最大帧长度上限（防恶意超大帧 OOM）。
- [ ] **写缓冲与背压安全**：高频出站或广播路径关注 `Channel.isActive()` 与 `isWritable()`（或通过 `TcpMessageHelper` 等统一辅助类发送），不在非 EventLoop 线程裸操作非线程安全的 Handler 内部状态。

### 2.2 Disruptor 消息总线与统一处理链（HIGH）

- [ ] **协议控制帧与业务帧分流**：必须在 IO 层同步响应的控制帧（如 MQTT `CONNECT` → `CONNACK`、`PINGREQ` → `PINGRESP`）已在入队前拦截（如 `MqttBrokerChannelHandler` + `isBrokerControlPacket`），不混入 Disruptor 业务队列。
- [ ] **显式响应与异常收尾（零代理热路径）**：协议业务 Handler（如 `TcpMessageHandler` 等）内显式调用 `ResponseEnvelopeSupport` 包装返回值（对 `finalize()` 返回 `null` 或空 body 有安全兜底），捕获异常统一经 `NetworkMessageExceptionSupport` / `GlobalExceptionHandler` 转为协议错误帧（如 TCP `0x04` JSON 错误帧），**不直接吞异常，也不粗暴关闭正常长连接**。
- [ ] **`NetworkMessageEvent` 生命周期干净**：环形缓冲区预分配事件对象在消费完成后及时清理大载荷引用，防止 RingBuffer 槽位长期持有大对象阻止 GC。
- [ ] **协议类型标识准确**：`NetworkMessageHandler` 分发时显式携带 `protocolType`（与 `NetworkMessageConsumer` 大小写无关匹配一致；未指定用 `UNKNOWN`，原始流走 `Custom`，不误默认回落为 `TCP`）。

### 2.3 多协议扩展、状态机与 Protobuf 契约（HIGH）

- [ ] **TCP 帧格式单一拆包**：Pipeline 由 `LengthFieldBasedFrameDecoder` + `LengthFieldPrepender` 负责 4 字节长度头，应用层统一走 `TcpFraming`（`[1B 类型][N B 数据]`），Handler 内**不二次 `getInt(0)` 拆长度**。
- [ ] **MQTT 状态机与 PacketId 管理**：QoS 1 / QoS 2 四步握手（`PUBLISH` / `PUBACK` / `PUBREC` / `PUBREL` / `PUBCOMP`）及 Retain 语义符合规范；inflight 集合在确认完成或客户端断开时释放 Packet Identifier，无泄漏。
- [ ] **WebSocket / STOMP / UDP 边界**：WebSocket 帧聚合（`WebSocketFrameAggregator`）与 STOMP 帧头/体解析边界清晰；UDP 单报文大小受控。
- [ ] **Protobuf 与 gRPC 兼容**：`.proto` 文件修改不复用已删除字段编号；`protobuf-maven-plugin` 保持 `@generated=omit`，生成与手写代码**零 `javax.annotation.*` 依赖**。

### 2.4 Guice 组装、模块分层与 YAML 配置（HIGH）

- [ ] **严守框架纯净性**：未引入 `org.springframework.*`、`com.baomidou.*`、Guice `bindInterceptor` 或 `org.aopalliance.*`；IoC 注解统一使用 `jakarta.inject.*` 与 `jakarta.annotation.*`（无 `javax.inject.*`）。
- [ ] **严格单向依赖**：`framework/net-annotations`、`framework/net-api`、`framework/net-gateway`、`framework/net-cluster`、`core` 的 `pom.xml` 与源码未反向引用任何 `extensions/*` 或 `samples` 模块（`extensions/*` 亦不得反向引用 `samples`）；跨模块装配通过 `ModuleProvider` / Java `ServiceLoader` SPI 或显式 Guice `Module` 完成，生产扩展 POM 不使用 `maven-shade-plugin` 重复打包 `core`/`net-api`。
- [ ] **配置格式与解析安全**：仅使用 `.yml` / `.yaml`（扩展描述为 `extension.yml`，禁止 `extension.xml`）；YAML 展平与绑定对 `null` 列表元素空安全，最外层不静默吞异常返回空 Map；环境变量键名转换统一复用 `ConfigurationService.toEnvironmentVariableName()`；同一 YAML 文档无重复顶层 key，多文档分段前有 `---`。

### 2.5 集群发现、会话目录与 gRPC 双向流（`framework/net-cluster` & `framework/net-gateway`，HIGH）

- [ ] **gRPC 双向流生命周期与背压**：`cluster-rpc` 长连接 `StreamObserver` 在对端断连、异常 `onError` 或网关停机时可靠清理半开流并触发指数退避重连，不在 Netty EventLoop 线程同步阻塞等待远端 RPC 响应。
- [ ] **Nacos 服务发现与 Lettuce Redis 会话目录一致性**：`cluster-discovery` 实例上下线监听对空列表与瞬时抖动有降级保护；Lettuce Redis 玩家跨网关会话路由项具备明确 TTL 续期与断连精确比对清理（防后连新会话被旧连接断连事件误删）。
- [ ] **边缘 OIDC 验签与 Opcode ABAC 零阻塞**：`net-gateway` JWKS 公钥缓存刷新走异步后台或本地缓存命中，不在消息热路径发起同步 HTTP 拉取；未授权 `(moduleId, cmdId)` 在网关边缘即刻拦截。

### 2.6 测试与覆盖率门禁（MEDIUM，门禁失败为 HIGH）

- [ ] **编解码与状态机优先用 `EmbeddedChannel`**：无需起真实网卡端口即可确定性验证半包、粘包、异常帧与握手时序。
- [ ] **联机测试资源必关**：真实端口或本地 gRPC 服务测试（如 `*LiveTest`、`*IntegrationTest`）使用随机空闲端口或 `InProcessServer`，并在 `@AfterEach` / `finally` 中可靠优雅关闭 `EventLoopGroup`、Disruptor、gRPC `ManagedChannel`/`Server` 与 Redis/Nacos 客户端资源，不留后台僵尸线程。
- [ ] **覆盖率门禁达标**：修改 `com.dtc.core.bootstrap.config.*` 任一类时，`mvn -pl core -am verify` 的 JaCoCo 95% 指令覆盖率门禁必须通过。

---

## 3. 必跑验证命令（说通过前贴出原始结果）

Windows PowerShell（先设短路径 `TMP`/`TEMP` 防 JDK 21 AF_UNIX Selector 报错）：

```powershell
# 1. 静态守卫钩子回归自测
node --test .agents/hooks/tests/test_net_checks.mjs

# 2. 按改动模块联编单测（务必带 -am）
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn -pl core -am test
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn -pl extensions/mqtt-extension -am test

# 3. 涉及 .proto 变更、类重命名/删除、配置包改动或提交前全量门禁
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn clean verify
```

Bash（Git Bash / WSL）：

```bash
node --test .agents/hooks/tests/test_net_checks.mjs
TMP=/c/Temp TEMP=/c/Temp mvn -pl core -am test
TMP=/c/Temp TEMP=/c/Temp mvn clean verify
```
