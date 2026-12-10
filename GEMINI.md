# net-framework — 网关框架研发与架构基准

> 基于 **Java 21 + Netty 4.2 + LMAX Disruptor 3.4 + Google Guice 7.0 + Protobuf 4.29 / gRPC 1.74 + SOFAJRaft 1.3** 的高性能、模块化长连接网关基座（当前分支：`game-gateway`）。
> - **方案与工单落点**：`docs/`（已在 `.gitignore` 忽略，本地持久化，不入库）：需求单 `docs/specs/`、开发计划 `docs/plans/`。
> - **团队研发规范（`.agents/`）**：研发与派发流程 [`.agents/rules/workflow.md`](.agents/rules/workflow.md)、需求分析 [`.agents/rules/requirements-analysis.md`](.agents/rules/requirements-analysis.md)、代码审查 [`.agents/rules/code-review.md`](.agents/rules/code-review.md)；技能 `net-requirements` / `net-code-review` / `net-verify`；独立只读审查子代理 `net-java-reviewer`（[`.agents/agents/net-java-reviewer.md`](.agents/agents/net-java-reviewer.md)）；静态守卫钩子 [`.agents/hooks.json`](.agents/hooks.json) + `.agents/hooks/`；编排插件 `net-orchestrator`（[`.agents/plugins/net-orchestrator/`](.agents/plugins/net-orchestrator/plugin.json)）。

---

## 1. 模块分层与构建验证

### 1.1 模块单向依赖关系

```text
net-framework (pom)
├── framework/
│   ├── net-annotations          # 统一注解（@TcpHandler、@MqttHandler、@MessageHandler、配置注解等）
│   ├── net-api                  # 协议无关契约与 SPI（ProtocolExtension、ProtocolRequest/ResponseExtension）
│   └── net-cluster/             # 集群通信与一致性（依赖 core）
│       ├── cluster-common       # 集群公共模型与 rpc_protocol.proto
│       ├── cluster-loadbalance  # 负载均衡策略
│       ├── cluster-rpc          # Netty + ByteBuddy 集群 RPC
│       └── cluster-raft         # SOFAJRaft 一致性状态机与 H2 存储引擎
├── core                         # 核心运行时：Netty 引导、Disruptor 队列、Guice 组装、YAML 配置、协议 Handler
└── extensions/                  # 可插拔长连接协议扩展（依赖 net-api + core）
    ├── tcp-extension
    ├── mqtt-extension
    ├── websocket-extension
    ├── udp-extension
    └── custom-extension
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
| **网关职责边界** | `game-gateway` 分支已移除 HTTP/Servlet 垂直栈（`http-extension`、`net-web`、`net-http-mvc`、`net-netty-servlet`、`core/network/http`）及自研 ORM / 分布式事务栈。**严禁引入 Spring / Spring Boot / MyBatis-Plus 等 Web 或业务持久层框架**；业务持久化与 REST 管理面由网关进程外独立服务承担。 |
| **零代理热路径** | 已彻底移除 Guice `bindInterceptor` 与 `aopalliance` 切面。**严禁在业务或消息热路径引入动态代理切面**；统一响应包装与异常转换必须在协议 Handler 内显式调用 `ResponseEnvelopeSupport`、`NetworkMessageExceptionSupport` 与 `GlobalExceptionHandler`。 |
| **IoC 与命名空间** | IoC 统一走 **Google Guice**（`core/bootstrap/ioc` + `GuiceApplicationContext` 门面 + `ModuleProvider` SPI）。注解统一使用 **`jakarta.inject.*`、`jakarta.annotation.*`、`jakarta.validation.*`**，**严禁引入 `javax.inject.*` 或 `javax.annotation.*`**（`protobuf-maven-plugin` 统一配置 `@generated=omit`）。 |
| **配置仅用 YAML** | 应用配置只用 `application.yml` / `application-{profile}.yml`；扩展描述只用 `extensions/*-extension/extension.yml`（**严禁新建 `extension.xml` 或 `.properties` 应用配置**）。敏感字段用 `{enc-aes}` / `{enc-rsa}` 加密配置。 |
| **模块单向依赖** | 依赖方向严格自上而下：`extensions/*` → `framework/*` & `core`；`core` / `net-api` / `net-annotations` **绝不可反向依赖** `extensions/*`。 |
| **Maven 与发布安全** | 本机多项目共用 `D:\dev\.m2\repository`，并行工作包严禁无隔离执行 `mvn install`（需用 `-Dmaven.repo.local=C:\Temp\m2-<工作包>`）。根 `pom.xml` 已配内网 Nexus `distributionManagement`（`11.0.0.122:8894`），**未经明确指示严禁执行 `mvn deploy`、`git commit`、`git push`**。 |

---

## 3. 已知地雷（排障与编码必查）

1. **Netty EventLoop 与 Disruptor 职责分流**：
   - Netty IO 线程只做连接接入、编解码与轻量协议控制帧；重业务逻辑必须发布为 `NetworkMessageEvent` 进入 `NetworkMessageQueue`（Disruptor RingBuffer），**严禁在 EventLoop 线程执行阻塞 IO 或 `Thread.sleep`**。
   - MQTT `CONNECT`、`PINGREQ` 等 Broker 控制包在 `MqttBrokerChannelHandler` 入队前同步拦截响应，**不进入 Disruptor**（`isBrokerControlPacket` 双保险），改 MQTT Pipeline 时严禁破坏该分流。
2. **Netty `ByteBuf` 引用计数与跨线程安全**：
   - 入站 `ByteBuf` 从 Netty Pipeline 跨线程投递到 Disruptor 前，必须拷贝为协议帧对象/字节数组或严格配对 `retain()` / `release()`；解码失败、背压拒绝、异常分支必须确保释放缓冲区，杜绝 Direct Memory 泄漏。
3. **TCP 帧格式禁止二次拆长度**：
   - TCP Pipeline 仅保留 `LengthFieldBasedFrameDecoder` + `LengthFieldPrepender` 处理 4B 长度头；应用层统一走 `TcpFraming`（`[1B 类型][N B 数据]`）。`TcpMessageHandler` 收到的是剥离长度头后的载荷，**严禁二次调用 `getInt(0)` 拆长度**。
4. **MQTT QoS 握手与 Packet Identifier 归还**：
   - QoS 1 / QoS 2 四步握手及 Retain 消息必须保证 inflight 状态可追踪，在收到 `PUBACK` / `PUBCOMP` 或会话断开清理时归还 Packet Identifier，防止会话长连后耗尽 ID。
5. **协议类型兜底与空安全**：
   - `NetworkMessageHandler` 未指定协议时使用 `UNKNOWN`（原始字节流走 `Custom`），不再默认回落为 `TCP`；`TcpMessageHandler` 对 `finalize()` 返回 `null` 或空 body 须做空安全兜底，异常统一经 `NetworkMessageExceptionSupport` 转错误帧（如 TCP `0x04` JSON 错误帧）而非直接粗暴 reset 连接。
6. **YAML 解析与配置绑定**：
   - 展平 YAML 列表时须防 `null` 元素触发 `Object::toString` NPE，且严禁在最外层 catch 静默吞掉异常返回空 Map；环境变量名映射统一走 `ConfigurationService.toEnvironmentVariableName()`（`.` 与 `-` 均转 `_` 大写）；同一 YAML 文档严禁出现同名顶层 key，多文档追加前必须写 `---`。
7. **增量编译与覆盖率门禁**：
   - 删改 `.proto`、移动或重命名 Java 类后必须带 `clean` 重建，防止 `target/classes` 残留旧类；修改 `com.dtc.core.bootstrap.config.*` 后务必跑 `mvn -pl core -am verify` 确认满足 JaCoCo 95% 指令覆盖率门禁。
