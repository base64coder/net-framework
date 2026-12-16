# net-framework — 游戏长连接网关框架研发与架构基准

> 基于 **Java 21 + Netty 4.2 + LMAX Disruptor 4.0 + Google Guice 7.0 + Protobuf 4.29 / gRPC 1.74 双向流 + Nacos 2.4 + Lettuce Redis 6.5 + Cinaval IAM OIDC (`ES256` / `RS256` JWKS)** 的高性能、模块化游戏长连接网关基座（当前分支：`game-gateway`）。
> - **方案与工单落点**：`docs/`（已在 `.gitignore` 忽略，本地持久化，不入库）：需求单 `docs/specs/`、开发计划 `docs/plans/`。
> - **团队研发规范（`.agents/`）**：研发与派发流程 [`.agents/rules/workflow.md`](.agents/rules/workflow.md)、需求分析 [`.agents/rules/requirements-analysis.md`](.agents/rules/requirements-analysis.md)、代码审查 [`.agents/rules/code-review.md`](.agents/rules/code-review.md)；技能 `net-requirements` / `net-code-review` / `net-verify`；独立只读审查子代理 `net-java-reviewer`（[`.agents/agents/net-java-reviewer.md`](.agents/agents/net-java-reviewer.md)）；静态守卫钩子 [`.agents/hooks.json`](.agents/hooks.json) + `.agents/hooks/`；编排插件 `net-orchestrator`（[`.agents/plugins/net-orchestrator/`](.agents/plugins/net-orchestrator/plugin.json)）。

---

## 1. 模块分层与构建验证

### 1.1 模块单向依赖关系

```text
net-framework (pom)
├── framework/
│   ├── net-annotations          # 统一注解（@GameHandler、@GameCmd、@TcpHandler、@MqttHandler、@MessageHandler、配置注解等；已清退 Web/AOP/ORM 死注解）
│   ├── net-api                  # 细粒度 Netty 契约与跨模块 SPI（ChannelAttributes、ProtocolPipelineContributor、GatewayBinaryDispatcher、GatewayTokenVerifier）
│   ├── net-gateway              # 游戏网关核心面：二进制信封编解码（LZ4/Zstd）、Cinaval IAM OIDC ES256/RS256 JWKS 验签 + 边缘 Opcode ABAC、会话与限流、后端路由转发
│   └── net-cluster/             # 集群发现与双向流通信（已下线 cluster-raft / SOFAJRaft / H2）
│       ├── cluster-common       # 集群公共模型与 gateway/rpc proto 契约
│       ├── cluster-loadbalance  # 负载均衡与有状态一致性哈希路由策略
│       ├── cluster-discovery    # Nacos 服务注册发现 + Lettuce Redis 跨网关玩家会话路由表
│       └── cluster-rpc          # gRPC 1.74 双向流长连接转发通道与断路重连
├── core                         # 核心运行时：Netty 引导、Disruptor 4.0 RingBuffer、Guice 7 组装、YAML 配置、SPI 驱动 Pipeline 与二进制网关接管分流
├── extensions/                  # 纯净长连接协议扩展（依赖 net-api + core；零测试/示例路由污染）
│   ├── tcp-extension            # TCP 4B 长度域 Pipeline SPI 与稳定连接接入
│   ├── mqtt-extension           # MQTT 3.1.1/5.0 Broker + OidcMqttAuthenticator（JWT 验签与平滑回退）
│   ├── websocket-extension      # WebSocket 二进制/文本游戏帧 + STOMP 1.2 双模 Pipeline SPI
│   ├── udp-extension            # UDP 数据报扩展
│   └── custom-extension         # 自定义协议扩展
└── samples                      # 独立示例与游戏指令演示模块（承载 @GameHandler/@GameCmd 及各协议示例 Handler）
```

### 1.2 构建与测试命令

Windows PowerShell 下执行构建与测试前**必须先将临时目录指向短路径**（防 JDK 21 `Selector.open()` AF_UNIX 管道在长 `TMP` 下报 `Invalid argument`）：

```powershell
# 1. 全仓编译检查（含 Protobuf / gRPC 存根生成）
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn test-compile

# 2. 全仓单测 + JaCoCo 覆盖率门禁（core 配置包 verify 阶段指令覆盖率须 >= 95%）
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn clean verify

# 3. 按模块联编测试（必须带 -am，防止吃到 D:\dev\.m2\repository 里的旧 1.0-SNAPSHOT）
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn -pl core -am test
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn -pl framework/net-gateway -am test
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn -pl extensions/mqtt-extension -am test

# 4. 指定单个/多个测试类（PowerShell 中 -D 参数务必加引号，防 . 被拆参）
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn -pl core -am test "-Dtest=ProtocolGatewayLiveTest,TcpGatewayLiveTest" "-Dsurefire.failIfNoSpecifiedTests=false"

# 5. 工作区静态守卫钩子自检
node --test .agents/hooks/tests/test_net_checks.mjs
```

---

## 2. 硬约束（未经需求方明确授权严禁突破）

| 领域 | 硬约束内容 |
| --- | --- |
| **网关职责边界** | 已彻底清退 Servlet/JPA/JTA/H2/HikariCP/SOFAJRaft 等遗留依赖与 `cluster-raft` 模块。**严禁引入 Spring / Spring Boot / MyBatis-Plus 等 Web 或业务持久层框架**；网关专注连接承载、二进制协议编解码、边缘 OIDC 鉴权与集群双向流路由。 |
| **边缘鉴权契约** | 对齐 **Cinaval IAM** OIDC 标准：采用 `nimbus-jose-jwt` 执行离线 **`ES256` / `RS256` JWKS** 验签与边缘 `(moduleId, cmdId)` Opcode 级 ABAC 准入（`GatewayTokenVerifier` SPI），零阻塞热路径。 |
| **零代理热路径** | 已彻底移除 Guice `bindInterceptor` 与 `aopalliance` 切面。**严禁在业务或消息热路径引入动态代理切面**；统一响应包装与异常转换必须在协议 Handler 内显式调用 `ResponseEnvelopeSupport`、`NetworkMessageExceptionSupport` 与 `GlobalExceptionHandler`。 |
| **IoC 与命名空间** | IoC 统一走 **Google Guice 7.0**（`core/bootstrap/ioc` + `GuiceApplicationContext` 门面 + `ModuleProvider` SPI）。注解统一使用 **`jakarta.inject.*`、`jakarta.annotation.*`、`jakarta.validation.*`**，**严禁引入 `javax.inject.*` 或 `javax.annotation.*`**（`protobuf-maven-plugin` 统一配置 `@generated=omit`）。 |
| **配置仅用 YAML** | 应用配置只用 `application.yml` / `application-{profile}.yml`；扩展描述只用 `extensions/*-extension/extension.yml`（**严禁新建 `extension.xml` 或 `.properties` 应用配置**）。敏感字段用 `{enc-aes}` / `{enc-rsa}` 加密配置。 |
| **模块单向依赖** | 依赖方向严格单向：`samples` → `extensions/*` & `framework/*` & `core`；`extensions/*` → `net-api` & `core`；**`core` / `net-api` / `net-annotations` / `net-gateway` / `net-cluster` 绝不可反向依赖 `extensions/*` 或 `samples`**；生产扩展包严禁混入示例/测试路由 Handler。 |
| **Maven 与发布安全** | 本机多项目共用 `D:\dev\.m2\repository`，并行工作包严禁无隔离执行 `mvn install`（需用 `-Dmaven.repo.local=C:\Temp\m2-<工作包>`）。根 `pom.xml` 已配内网 Nexus `distributionManagement`（`11.0.0.122:8894`），**未经明确指示严禁执行 `mvn deploy`、`git commit`、`git push`**。 |

---

## 3. 已知地雷（排障与编码必查）

1. **Netty EventLoop 与 Disruptor 4.0 职责分流**：
   - Netty IO 线程只做连接接入、编解码与轻量协议控制帧；重业务逻辑必须发布为 `NetworkMessageEvent` 进入 `NetworkMessageQueue`（Disruptor 4.0 RingBuffer），**严禁在 EventLoop 线程执行阻塞 IO 或 `Thread.sleep`**。
   - MQTT `CONNECT`、`PINGREQ` 等 Broker 控制包在 `MqttBrokerChannelHandler` 入队前同步拦截响应，**不进入 Disruptor**（`isBrokerControlPacket` 双保险），改 MQTT Pipeline 时严禁破坏该分流。
2. **Netty `ByteBuf` 引用计数与 `GatewayBinaryDispatcher` 所有权契约**：
   - `GatewayBinaryDispatcher.tryDispatch(ctx, protocol, framePayload)` 调用方保留 `framePayload` 所有权并在调用结束后释放；实现类如需跨线程投递，必须自行拷贝字节数组或调用 `retain()`。
   - `NetworkMessageQueue.publish(event)` 在返回 `false` 时已于内部 `finally` 自动调用 `ReferenceCountUtil.safeRelease(event.getMessage())`，扩展层 `else (!published)` 分支**严禁二次 `safeRelease`**（防 Double-Release）；扩展层仅在进入 `publish` 之前的早退（如 `isBrokerControlPacket`）或 `publish` 前异常分支中通过 `handedToQueue` 守卫释放 `ReferenceCounted` 帧缓冲。
3. **建连纯净度与稳定 `ChannelAttributes.CLIENT_ID`**：
   - `TcpExtension.onConnect` 严禁主动下发任何文本欢迎横幅（防止污染客户端首个二进制协议帧头）；所有扩展构造 `NetworkMessageEvent` 时必须从 `ctx.channel().attr(ChannelAttributes.CLIENT_ID)`（兜底 `ctx.channel().id().asShortText()`）读取稳定连接 ID，严禁使用 `"client-" + System.currentTimeMillis()`。
4. **TCP 帧格式禁止二次拆长度**：
   - TCP Pipeline 仅保留 `LengthFieldBasedFrameDecoder` + `LengthFieldPrepender` 处理 4B 长度头；应用层统一走 `TcpFraming`（`[1B 类型][N B 数据]`，`0x10/0x11` 交游戏二进制网关分发）。`TcpMessageHandler` 收到的是剥离长度头后的载荷，**严禁二次调用 `getInt(0)` 拆长度**。
5. **MQTT QoS 握手与 Packet Identifier 归还**：
   - QoS 1 / QoS 2 四步握手及 Retain 消息必须保证 inflight 状态可追踪，在收到 `PUBACK` / `PUBCOMP` 或会话断开清理时归还 Packet Identifier，防止会话长连后耗尽 ID。
6. **YAML 解析与配置绑定**：
   - 展平 YAML 列表时须防 `null` 元素触发 `Object::toString` NPE，且严禁在最外层 catch 静默吞掉异常返回空 Map；环境变量名映射统一走 `ConfigurationService.toEnvironmentVariableName()`（`.` 与 `-` 均转 `_` 大写）；同一 YAML 文档严禁出现同名顶层 key，多文档追加前必须写 `---`。
7. **增量编译与覆盖率门禁**：
   - 删改 `.proto`、移动或重命名 Java 类后必须带 `clean` 重建，防止 `target/classes` 残留旧类；修改 `com.dtc.core.bootstrap.config.*` 后务必跑 `mvn -pl core -am verify` 确认满足 JaCoCo 95% 指令覆盖率门禁。
