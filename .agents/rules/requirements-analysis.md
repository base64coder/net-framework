---
trigger: glob
globs: "**/docs/specs/**, **/docs/plans/**, **/docs/WORKORDER_*.md"
description: "net-framework 需求分析规范：编写或评审网关协议扩展、核心运行时或集群模块的需求单（docs/specs/）与开发计划（docs/plans/）时适用。"
---

# 需求分析规范（net-framework）

> 执行流程见 [`.agents/skills/net-requirements/SKILL.md`](../skills/net-requirements/SKILL.md)；产出统一放入本地 `docs/specs/`（已在 `.gitignore` 忽略，不入库）。

## 1. 开工前三件事（缺一件不写方案）

1. **先读现状源码，不凭印象假设**：
   把需求涉及的协议扩展（`extensions/*-extension`）、编解码器与帧定义（如 `TcpFraming`、`.proto`）、Netty Pipeline 装配、Disruptor 事件与消费者（`NetworkMessageQueue` / `NetworkMessageConsumer` / `*MessageHandler`）、Guice 模块（`ModuleProvider`）以及 `application*.yml` / `extension.yml` 逐一找到，在需求单里写出「当前怎么实现的」并附上 `文件:行号`。若 `README.md` 与源码不一致，**以源码为准**并记录差异。
2. **先找本仓既有范式**：
   同类协议或核心能力在本仓是如何落地的（例如：协议控制包在入队前拦截还是进 Disruptor、返回值如何经 `ResponseEnvelopeSupport` 包装、异常如何经 `NetworkMessageExceptionSupport` 转错误帧、配置如何绑定 `@ConfigurationProperties` / `@RefreshScope`）。新设计默认沿用既有范式；确需另起炉灶必须写明性能或语义理由。
3. **对齐协议与架构术语**：
   把需求里的每个名词精确映射到代码中的接口、帧字段、消息类型字节、Topic/Opcode、配置键或模块名。若存在歧义或两种做法差异显著，**立即用 `ask_question` 停下来请需求方拍板**。

---

## 2. 需求单标准模板（`docs/specs/YYYY-MM-DD-<主题>.md`）

```markdown
# <主题>

## 0. 结论摘要（一段话：做什么、不做什么、核心性能/兼容性风险）
## 1. 需求原话与背景（记录需求方原话 + 日期）
## 2. 现状取证（带真实证据：`文件:行号` / 现有帧结构 / 现有测试覆盖）
## 3. 术语与契约映射表（业务/协议名词 → 模块 / 类 / 帧字段 / 配置键）
## 4. 目标方案（帧格式、状态机流转、线程边界与背压策略，用表格/伪代码/状态图写清）
## 5. 影响面评估（逐项写明「动 / 不动 / 原因」）
   | 维度 | 动 / 不动 | 具体说明与兼容策略 |
   | --- | --- | --- |
   | 线缆协议帧 / `.proto` 契约 | | |
   | Netty Pipeline & `ByteBuf` 生命周期 | | |
   | Disruptor 队列 / 线程模型 / 背压 | | |
   | 统一实体 / 响应包装 / 异常处理 | | |
   | Guice 装配 / `ModuleProvider` SPI | | |
   | YAML 配置键与热刷新（`extension.yml` / `application.yml`） | | |
   | 模块依赖树（`net-annotations` / `net-api` / `core` / `net-cluster` / `extensions/*`） | | |
   | 测试门禁（`EmbeddedChannel` / 联机测试 / JaCoCo 95% 配置包门禁） | | |
## 6. 硬约束核对（对照 `GEMINI.md` §2 逐条核验：零 Spring/ORM、零 AOP 代理、`jakarta.*`、仅 YAML、单向依赖）
## 7. 分期与工作包拆分（每期可独立编译验证与回滚，标注不重叠的文件归属）
## 8. 可执行验收标准（具体 Maven 测试命令、用例类名、边界断言指标；拒绝写"功能正常"）
## 9. 待需求方拍板事项（每项附 `(Recommended)` 推荐方案与后果说明，同步用 `ask_question` 发起）
```

---

## 3. 关键判断准则

- **线缆协议或公开 SPI 破坏性变更**：改字节帧头、Opcode 路由、MQTT/STOMP 握手行为、`RequestEntity`/`ResponseEntity` JSON 信封键名或 `ProtocolExtension` 接口签名时，必须在「影响面评估」单列客户端/下游网关升级与兼容策略。
- **热路径性能敏感改动**：凡在每条消息必经路径（Codec → Disruptor → `*MessageHandler` → `ResponseEnvelopeSupport`）新增逻辑，必须说明对象分配、锁竞争与阻塞风险。
- **验收标准必须可复核**：必须写成明确的测试类/方法（如 `EmbeddedChannel` 半包粘包用例、QoS 握手重传用例、异常帧返回断言）及 Maven 验证命令。

---

## 4. 决策留痕口径

- 需求方的每次拍板结果都回写进需求单 §9（日期 + 选定项 + 落到哪一节）。
- 原结论变更时使用 `~~旧结论~~` + 新结论与原因，保留演进脉络，不直接抹除历史记录。
