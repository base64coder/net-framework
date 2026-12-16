---
name: net-requirements
description: net-framework 的需求分析流程。需求方提出新协议特性、核心运行时改造、集群演进或"整理一下需求"时使用：先读现状源码（ProtocolExtension、Codec/Pipeline、Disruptor Handler、.proto、extension.yml），对齐协议与架构术语，产出 docs/specs/ 下的需求单（含影响面、硬约束核对、工作包分期、可执行验收标准与待拍板项）。不用于单行缺陷修复。
---

# net-requirements · 网关需求分析

严格按 [`.agents/rules/requirements-analysis.md`](../../rules/requirements-analysis.md) 规范执行。本技能规定执行步骤与交付自检，避免重复规范正文。

## 执行步骤

1. **记录需求原话**：将需求方原话与日期写入需求单 `§1`，标出所有涉及协议、消息帧、线程、模块或配置的名词。
2. **源码现状取证**（逐条写入 `§2`，必须带 `文件:行号`）：
   - **协议与扩展层**：查 `framework/net-api` SPI 定义及 `extensions/*-extension` 下的实现类、`extension.yml`；
   - **网络与消息主链**：查 `core/src/main/java/com/dtc/core/network/`（Netty Pipeline、Framing、Broker Handler）与 `core/src/main/java/com/dtc/core/messaging/`（`NetworkMessageQueue`、`NetworkMessageConsumer`、`*MessageHandler`）；
   - **序列化与契约**：查 `core/src/main/proto/*.proto`、`framework/net-cluster/cluster-common/src/main/proto/*.proto`、`RequestEntity` / `ResponseEntity` / `ResponseEnvelopeSupport` / `GlobalExceptionHandler`；
   - **装配与配置**：查 `core/bootstrap/ioc`（Guice `Module` / `ModuleProvider`）与 `core/bootstrap/config`（YAML 解析、热刷新、加密配置）；
   - **现有单测基线**：查对应包下的 `*EmbeddedTest`、`*LiveTest`、`*IntegrationTest`。
3. **对齐术语与歧义拦截**（`§3`）：将名词精确映射到类、帧字段、消息类型码或配置键。**遇到一词多义或两种方案对线缆协议/线程模型影响差异大时，立即停下调用 `ask_question` 请需求方拍板**（推荐项置顶标 `(Recommended)`）。
4. **编写目标方案与影响面**（`§4`、`§5`）：用表格/状态流转写清帧格式、线程边界、`ByteBuf` 生命周期与异常收尾；影响面表逐项填明「动 / 不动 / 原因」。
5. **硬约束逐条核对**（`§6`）：对照 [`GEMINI.md`](../../../GEMINI.md) `§2` 核验（零 Spring/ORM、零 AOP、`jakarta.*`、仅 YAML、单向依赖），冲突项列为阻断。
6. **划分工作包与验收标准**（`§7`、`§8`）：工作包按模块/包切分确保文件不重叠；验收标准写成具体 Maven 测试命令与用例断言。
7. **落盘交付**：写入 `docs/specs/YYYY-MM-DD-<主题>.md`（本地，不入库），在对话中向需求方汇报一段话结论、高风险影响项，并用 `ask_question` 发起 `§9` 待拍板项。确认后再输出开发计划至 `docs/plans/YYYY-MM-DD-<主题>.md`。

## 交付前自检

- [ ] `§2` 每条现状陈述均有真实 `文件:行号` 支撑，无凭印象猜测
- [ ] 线缆帧结构、`.proto` 改动与公开 SPI 改动已写明兼容性策略
- [ ] 热路径改动已评估 `ByteBuf` 引用计数与 EventLoop 阻塞风险
- [ ] 验收标准可直接交给 Qwen（`bailian`）按命令复核
