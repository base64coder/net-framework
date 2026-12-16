# net-framework 游戏长连接网关

面向异构语言后端集群的全协议生产级游戏网关基座。客户端可通过 TCP、WebSocket、MQTT 3.1.1 / 5.0、UDP 或 Custom 接入。TCP 和 WebSocket 共享游戏二进制协议，网关可以就地处理指令，也可以把已验证的身份和业务字节通过 gRPC 双向流交给大厅、匹配或房间服务。其他协议保留各自的消息语义。

网关负责连接、协议、身份、边缘准入、会话和路由。游戏规则与持久化由业务服务承担。运行时不依赖 Spring 或 ORM，Guice 负责组装，消息热路径不使用 Guice AOP 动态代理。仓库以 Netty `PARANOID` 检测检查 `ByteBuf` 生命周期。

## 快速开始

在仓库根目录使用 JDK 21 和 Maven。首次构建会生成 Protobuf 消息与 gRPC 存根。建议先运行 [GrpcGatewayEndToEndLiveTest](samples/src/test/java/com/dtc/samples/GrpcGatewayEndToEndLiveTest.java)，无需预先部署 IAM、Nacos 或 Redis。它使用静态公钥、内存服务注册表和内存会话目录，启动模拟大厅与两个房间节点，验证 TCP 与 WebSocket 玩家登录、身份透传、房间粘性和多播。

**Windows PowerShell** 先缩短临时路径，避免 JDK 21 在长路径下创建 AF_UNIX 管道失败。保留当前终端环境执行后续命令。

```powershell
New-Item -ItemType Directory -Force C:\Temp | Out-Null
$env:TMP = 'C:\Temp'
$env:TEMP = 'C:\Temp'
mvn test-compile
mvn -pl samples -am test "-Dtest=GrpcGatewayEndToEndLiveTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

**Linux**

```bash
mvn test-compile
mvn -pl samples -am test -Dtest=GrpcGatewayEndToEndLiveTest -Dsurefire.failIfNoSpecifiedTests=false
```

`-am` 同时构建上游依赖，避免使用本地旧快照。测试结束后进程退出。接入自己的服务时，先配置监听器和验签，再按下文注册本地指令或接入后端流。

## 18 个 Maven 模块与依赖方向

[根 POM](pom.xml) 管理版本。18 个 Reactor 项目包含 4 个聚合 POM（根、`framework`、`framework/net-cluster`、`extensions`）和下列 14 个实现或契约模块。箭头从使用方指向依赖方，图中省略部分可传递的边。

```mermaid
flowchart TD
  S[samples] --> E["extensions/*-extension × 5"]
  S --> G[net-gateway]
  E --> C[core]
  E --> A[net-api]
  G --> C
  G --> R[cluster-rpc]
  G --> D[cluster-discovery]
  G --> L[cluster-loadbalance]
  G --> P[cluster-common]
  R --> D
  R --> L
  R --> P
  R --> C
  L --> P
  L --> C
  D --> C
  C --> N[net-annotations]
  C --> A
  N --> A
```

| 模块路径 | 职责 |
| --- | --- |
| [framework/net-api](framework/net-api/) | 通道属性、协议接口与跨模块 SPI |
| [framework/net-annotations](framework/net-annotations/) | 游戏指令、协议处理与配置注解 |
| [core](core/) | 监听、Netty Pipeline、Guice、YAML、消息分片、协议分流与指标 |
| [framework/net-cluster/cluster-common](framework/net-cluster/cluster-common/) | 公共契约、Protobuf 消息和服务定义 |
| [cluster-loadbalance](framework/net-cluster/cluster-loadbalance/) | 随机、轮询、加权轮询和一致性哈希 |
| [cluster-discovery](framework/net-cluster/cluster-discovery/) | 内存与 Nacos 注册发现、Nacos 配置刷新 |
| [cluster-rpc](framework/net-cluster/cluster-rpc/) | gRPC 双向流、重连退避与下行控制服务 |
| [framework/net-gateway](framework/net-gateway/) | 游戏编解码、鉴权、判权、Redis 会话目录、后端代理、广播与摘流 |
| [tcp-extension](extensions/tcp-extension/) | TCP 长度域拆帧与封帧 |
| [websocket-extension](extensions/websocket-extension/) | HTTP 升级、分片聚合与 STOMP 协商 |
| [mqtt-extension](extensions/mqtt-extension/) | MQTT Broker 接入与 OIDC 认证适配 |
| [udp-extension](extensions/udp-extension/) | UDP 数据报接入 |
| [custom-extension](extensions/custom-extension/) | 自定义协议接入 |
| [samples](samples/) | 协议 Handler、模拟后端与端到端测试 |

`core` 通过 [com.dtc.api.spi](framework/net-api/src/main/java/com/dtc/api/spi/) 解耦实现。`ProtocolPipelineContributor` 按协议装配 Pipeline，`GatewayBinaryDispatcher.tryDispatch` 判断是否接管二进制帧，`GatewayTokenVerifier` 提供验签与 Opcode 准入。`com.dtc.api.ChannelAttributes` 统一定义 `CLIENT_ID`、`USER_ID`、`SESSION_ID`。核心层不反向引用网关、具体协议扩展或示例。

| 依赖组 | 版本 |
| --- | --- |
| 运行时 | Java 21、Netty 4.2.8.Final、Disruptor 4.0.0、Guice 7.0.0 |
| 集群 | gRPC 1.74.0、Protobuf 4.29.3、Nacos 2.4.3、Lettuce 6.5.3.RELEASE |
| 身份与指标 | nimbus-jose-jwt 9.47、Micrometer 1.14.3 |
| 压缩 | LZ4 1.8.0、Zstd 1.5.6-9 |

## 消息处理与双栈线协议

`TransportSelector` 在启用且原生库可用的 Linux 上选择 Epoll，Windows 或 Epoll 不可用时使用 NIO。可通过 `NettyTransportConfig` 配置 TLS/WSS 与 `IdleStateHandler`，读空闲或全空闲触发连接关闭。

`NetworkMessageQueue` 优先用物理连接的 `CLIENT_ID`，其次用 Channel ID，最后回退到事件客户端标识。[ShardedDisruptorQueue](core/src/main/java/com/dtc/core/queue/ShardedDisruptorQueue.java) 通过 `floorMod(hashCode, shardCount)` 固定分片，同一连接串行消费，不同分片并行。消费者在 `finally` 中清空槽位，避免长期持有消息和缓冲区。保序范围是分片消费，异步后端响应仍需通过序号关联。

### 两条处理路径

- 兼容路径保留 TCP 的 `0x01` 心跳、`0x02` UTF-8 数据、`0x03` 控制和 `0x04` 错误帧。WebSocket 支持文本消息与 STOMP 1.0 / 1.1 / 1.2 子协议。
- 游戏路径由 `GatewayDispatcherImpl` 接管 `0x10` 和 `0x11`。系统模块单独处理，业务指令优先查本地 `OpcodeRouter`，未命中时由 `GatewayBackendProxy` 转发。Opcode 为 `(moduleId << 16) | cmdId`。

### 二进制布局

[GamePacket](framework/net-gateway/src/main/java/com/dtc/gateway/protocol/GamePacket.java) 的内层头固定 **10 字节**，多字节整数字节序均为大端（BE）。偏移从内层首字节开始计算。

| 偏移 | 字段 | 长度 | 含义 |
| --- | --- | --- | --- |
| 0 | frameType | 1 B | `0x10` 请求或响应，`0x11` 推送 |
| 1 | moduleId | 2 B | uint16 模块号 |
| 3 | cmdId | 2 B | uint16 指令号 |
| 5 | seqId | 4 B | uint32 序号 |
| 9 | flags | 1 B | 低两位 `0=NONE`、`1=LZ4`、`2=ZSTD`，`0x04` 为错误位 |
| 10 | payload | N B | 空载荷或业务字节，可压缩 |

TCP 上下行在头前加 4 B 大端长度，值为 `10 + N`，不含长度字段自身。默认扩展的解码上限为整帧 1 MiB。WebSocket 将同一组内层字节直接放进 `BinaryWebSocketFrame`，不加 TCP 长度。`WebSocketFrameAggregator` 重组分片，默认扩展的帧与聚合上限为 65,536 B。

例如模块 2、指令 1、序号 1、无压缩、载荷为 ASCII 的 `OK` 时，TCP 发送下列 16 字节。WebSocket 只发送后 12 字节作为二进制消息体。

```text
00 00 00 0C | 10 00 02 00 01 00 00 00 01 00 | 4F 4B
```

LZ4 载荷前有 4 B 大端原始长度，Zstd 使用自身帧格式。`PayloadCompressor` 检查声明长度并限制解压输出，默认上限 1 MiB，防止 Zip-Bomb。传输层帧大小与解压上限分别生效。每个会话使用 GCRA 令牌桶（默认容量 200、每秒 100 个许可），`ReplaySeqValidator` 要求上行无符号序号严格递增，客户端从 1 开始，重复或乱序会被拒绝。

## Cinaval IAM、ABAC 与多端会话

### 验签与边缘判权

[OidcJwtVerifier](framework/net-gateway/src/main/java/com/dtc/gateway/auth/OidcJwtVerifier.java) 按配置选择一种模式。

| 模式 | 密钥来源与算法 |
| --- | --- |
| `JWKS`（默认） | 直接指定 JWKS URI 或通过 OIDC Discovery 获取，验证 ES256 / RS256。未知 `kid` 触发异步刷新，默认冷却 10 秒，SingleFlight 复用在途请求 |
| `PUBLIC_KEY` | 静态公钥，可使用 JWK 或 JWK Set JSON，验证 ES256 / RS256 |
| `HS256` | 使用配置的共享密钥，仅接受 HS256 |

验签器检查过期时间、生效时间及配置的签发者和受众，拒绝含有效 `bindTicket` 或标记为 `mfaPending` 的半态令牌。数字型 `sub` 映射为 `userId`，与 `tenantId`、`orgIds`、`appCode`、`roles`、`perms`、`attrs`、`clientType` 组成八项身份信息，并保留 `jti`、`sid` 和 `exp`。MQTT 的 `OidcMqttAuthenticator` 从 CONNECT 密码提取 JWT，可带 Bearer 前缀。已识别的 JWT 验签失败会拒绝连接，非 JWT 的回退取决于认证器配置。

ABAC 默认关闭。启用后，`GatewayPolicySnapshotSyncer` 通过 `If-None-Match` 轮询策略快照，收到 304 跳过解析，SSE 事件触发刷新。同步失败保留在用快照。尚无快照时按 `perms` 检查精确授权（如 `opcode:2:1`）或通配授权。已有快照时按 Opcode、租户、应用、用户、角色和条件匹配，拒绝优先，未命中允许规则则拒绝。[SafeAbacConditionEvaluator](framework/net-gateway/src/main/java/com/dtc/gateway/abac/SafeAbacConditionEvaluator.java) 使用受限语法和零反射求值，单个 AST 最多 32 个节点，超限拒绝编译。

### 登录、续期和断线恢复

```text
CONNECTED → AUTHENTICATED ↔ BOUND_ROOM
                  ↓             ↓
                  └── DETACHED ─┘ → CLOSED
```

1. **认证**。网关登记连接进入 `CONNECTED` 后默认有 5 秒完成认证。首包发送 `moduleId=1, cmdId=1`，UTF-8 载荷可用 `{"accessToken":"<JWT>"}`。等待认证成功再发业务请求，保存返回的 `reconnectToken`。
2. **续期与切租户**。同一用户通过 `(1, 2)` 提交新 Access Token，无需断开连接即可刷新身份与租户。默认提前 120 秒提醒，过期宽限 60 秒。系统指令 3、4、5 分别用于即将过期提醒、心跳和系统通知。
3. **多端分槽**。[GameSessionRegistry](framework/net-gateway/src/main/java/com/dtc/gateway/session/GameSessionRegistry.java) 按 `userId + clientType` 管理槽位。同端新登录替换旧会话，跨端独立共存。配置 Redis 后，`RedisSessionDirectory` 通过 Lettuce 异步执行 Lua 原子交换、按会话匹配删除，避免旧连接误删新槽位。跨网关踢线事件可以定向单会话，也可对封禁或全端吊销执行全端即时踢下线，实际时延取决于事件投递。未配置 Redis 时使用进程内目录。
4. **重连**。已认证或已绑定房间的连接闪断后进入 `DETACHED`。默认 60 秒内回到持有原会话的网关，用 `(1, 1)` 发送 `{"accessToken":"<JWT>","reconnectToken":"<ticket>","lastReceivedSeq":42}`。验证通过后重新挂接，`OutboundReplayRingBuffer` 补发窗口内仍保留且序号大于 42 的已记录推送，默认容量 128。窗口超时后会话关闭。Redis 目录不保存这份本地环形缓冲，跨进程恢复或超出容量时业务需自行同步状态。

## gRPC 透传、服务治理与广播

后端按 [gateway_stream.proto](framework/net-cluster/cluster-common/src/main/proto/gateway_stream.proto) 生成本语言存根。`GatewayTransportService.OpenStream` 是双向流，`PushDownstream` 提供独立下行调用并返回 `ControlAck`。`GrpcGatewayStreamClient` 管理流连接和重连退避。

**上行**。`UpstreamEnvelope` 携带八项身份字段（属性序列化为 `attrs_json`）、`request_id`、`session_id`、`gate_id`、`client_ip`、`module_id`、`cmd_id`、`seq_id` 和解压后的业务 `payload`。默认不转发原始凭证，仅白名单模块可收到 `raw_access_token`。

**选路**。默认模块 2、3、4 分别映射到 `lobby-service`、`match-service`、`room-service`。可接入 `NacosServiceRegistry` 订阅健康实例，使用 `NacosConfigRefresher` 监听配置。代理默认轮询，可通过 `setLoadBalancer` 替换为加权轮询或一致性哈希。无状态请求和首次进房走负载均衡。模块 4 默认有状态，绑定后优先按 `room_node_id` 定位服务实例或直连地址，解绑后恢复选路。

| 下行动作 | 网关行为 |
| --- | --- |
| `UNICAST_SESSION` | 按会话单播 |
| `UNICAST_USER_ALL_DEVICES` | 向目标用户各端投递 |
| `MULTICAST` | 按用户集合多播，可按客户端类型筛选 |
| `BROADCAST` | 广播给当前网关的已认证会话 |
| `KICK_SESSION` | 踢出指定会话 |
| `KICK_USER_ALL_DEVICES` | 踢出目标用户的所有端 |
| `BIND_ROOM` | 将会话绑定到房间节点 |
| `UNBIND_ROOM` | 解除房间绑定 |

[ZeroCopyBroadcaster](framework/net-gateway/src/main/java/com/dtc/gateway/broadcast/ZeroCopyBroadcaster.java) 对同一消息只编码、压缩一次，通过 `retainedDuplicate()` 共享底层数据。各会话序号不同时，用 `CompositeByteBuf` 拼接独立包头与共享正文切片。对失活或 `isWritable()` 为假的连接跳过即时写入，返回投递和跳过计数。零拷贝指扇出时复用正文。

`GatewayGracefulShutdownManager` 进入摘流状态后拒绝新游戏会话，已配置注册实例时发起注销，广播重连引导，清理会话并关闭策略同步、验签器和会话目录。运行时可从 `MetricsRegistry` 获取计数器、Gauge、Timer 及 `scrapePrometheus()` 输出。

## 编写本地处理器

下例把模块 20 的指令 1 注册为本地回显。将该类显式绑定到 Guice，`GatewayStartupHook` 会扫描已有绑定并调用 `OpcodeRouter.registerAnnotatedBean`。也可在自行组装路由时手动注册一次。`requireAuth` 默认开启，返回 `byte[]` 时路由器自动沿用请求的模块、指令和序号构造响应。

```java
import com.dtc.annotations.protocol.GameCmd;
import com.dtc.annotations.protocol.GameHandler;
import com.dtc.gateway.protocol.GamePacket;

@GameHandler
public class EchoGameHandler {
    @GameCmd(module = 20, cmd = 1)
    public byte[] echo(GamePacket request) {
        return request.payload();
    }
}
```

存量 TCP 的 `0x02` 数据帧可继续使用字符串匹配。参见 [SampleTcpHandler](samples/src/main/java/com/dtc/samples/handler/SampleTcpHandler.java)。

```java
import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.TcpHandler;
import io.netty.channel.ChannelHandlerContext;

@MessageHandler(protocol = "TCP", value = "sampleTcpHandler")
public class SampleTcpHandler {
    @TcpHandler(value = "ping", priority = 1)
    public String handlePing(ChannelHandlerContext ctx, String message) {
        return "pong";
    }
}
```

## 配置参考

[ServerConfiguration](core/src/main/java/com/dtc/core/bootstrap/config/ServerConfiguration.java) 通过 Builder 设置服务标识、配置目录和监听器。以下为宿主初始化片段，端口仅作示例。

```java
var server = com.dtc.core.bootstrap.config.ServerConfiguration.builder()
    .serverName("game-gateway")
    .serverId("gate-1")
    .configFolder("conf")
    .addListener("TCP", 9000, "127.0.0.1", true, "game-tcp", "Game TCP")
    .build();
```

运行时从类路径和配置目录加载 `application.yml` 或 `application.yaml`，将嵌套键展开后交给 [GatewaySecurityConfig.bindFrom](framework/net-gateway/src/main/java/com/dtc/gateway/auth/GatewaySecurityConfig.java)。下例启用了 ABAC 和 Redis，部署前需替换示例地址、签发者、受众和唯一网关 ID。

```yaml
dtc:
  gateway:
    id: gate-1
    auth:
      jwt-mode: JWKS
      jwks-uri: https://iam.example.com/oauth2/jwks
      issuer: https://iam.example.com
      audience: cinaval-game-gateway
      jwks-refresh-seconds: 300
      jwks-cooldown-ms: 10000
      clock-skew-seconds: 30
    session:
      auth-timeout-ms: 5000
      renew-remind-seconds: 120
      expired-grace-seconds: 60
      reconnect-window-seconds: 60
      replay-buffer-size: 128
    ratelimit:
      capacity: 200
      permits-per-second: 100
    protocol:
      max-uncompressed-bytes: 1048576
    abac:
      enabled: true
      app-code: game-gateway
      snapshot-uri: https://iam.example.com/api/iam/v1/runtime/snapshots/game-gateway
      events-uri: https://iam.example.com/api/iam/v1/runtime/events
      poll-seconds: 60
    proxy:
      raw-token-modules: ""
      stateful-modules: "4"
  redis:
    uri: redis://127.0.0.1:6379
    revocation-channel: "iam:revocation:events"
```

`dtc.gateway.auth` 下也可设置 `discovery-uri`，或根据验签模式提供 `public-key`、`hs256-secret`。密钥由部署环境安全注入。两个模块列表使用逗号分隔的字符串。网关 ID 应与宿主实例标识协调配置。

## 构建、静态守卫与泄漏检查

以下命令适用于 PowerShell 和 Linux shell。Windows 先执行快速开始中的短路径设置。静态守卫需要 Node.js。

```sh
node --test .agents/hooks/tests/test_net_checks.mjs
mvn -pl core -am test
mvn -pl framework/net-gateway -am test
mvn clean verify
```

泄漏检查与 `mvn clean verify` 分开执行，避免显式指定的 Surefire `argLine` 覆盖 JaCoCo 在覆盖率验证时生成的 Java Agent 参数。

**Windows PowerShell**

```powershell
mvn --% test -Djava.io.tmpdir=C:/Temp -DargLine="-Djava.io.tmpdir=C:/Temp -Dio.netty.leakDetection.level=PARANOID"
```

**Linux Bash**

```bash
mvn test -DargLine="-Dio.netty.leakDetection.level=PARANOID"
```

`verify` 执行测试及 JaCoCo 门禁。检查 Maven 汇总、各模块 `target/surefire-reports` 和控制台中的 `LEAK:` 告警。**全仓基线为 18 个 Maven 项目、635 项测试、0 失败、0 错误、10 跳过，PARANOID 下 0 条 ByteBuf 泄漏告警**。该结果覆盖本次基线实际执行的路径。
