---
name: net-code-review
description: net-framework 的代码审查流程。完成一段编码后、提交检查点前、或需求方说"review / 审查 / 看看这次改动"时使用：按 .agents/rules/code-review.md 的分级与检查清单审当前 diff，核验必跑命令结果，产出带文件:行号与具体失败场景的发现清单。涉及协议编解码、Netty 内存/线程、Disruptor 或大批文件改动时，通过 invoke_subagent 派 net-java-reviewer 独立审查。
---

# net-code-review · 网关代码审查

审查标准与检查清单见 [`.agents/rules/code-review.md`](../../rules/code-review.md)。本技能规定审查执行顺序与输出格式。

## 执行步骤

1. **圈定改动范围**：
   执行 `git status --short`、`git diff --stat` 及 `git ls-files --others --exclude-standard`，确认本次改动覆盖的所有模块（`net-annotations`、`net-api`、`core`、`net-cluster/*`、`extensions/*`）。
2. **按风险优先级审阅源码**：
   - 第一优先：Netty Pipeline / `ByteToMessageDecoder` / `ByteBuf` 引用计数与 EventLoop 线程边界；
   - 第二优先：Disruptor 入队/消费分流（`NetworkMessageQueue` / `*MessageHandler`）与显式响应/异常包装（`ResponseEnvelopeSupport` / `NetworkMessageExceptionSupport`）；
   - 第三优先：协议状态机（TCP Framing、MQTT QoS & PacketId、WebSocket/STOMP、UDP）与 `.proto` 定义；
   - 第四优先：Guice 装配（`ModuleProvider`）、`pom.xml` 单向依赖、YAML 配置解析与绑定；
   - 第五优先：单元测试覆盖（`EmbeddedChannel`、异常分支、资源关闭、`core` 配置包 95% 门禁）。
3. **逐项对照清单记录发现**：
   对照 [`.agents/rules/code-review.md`](../../rules/code-review.md) `§2`，每条有效发现必须写清：`级别 | 文件:行号 | 问题 | 具体失败场景（输入帧/并发时序 -> 错误后果） | 修复方案`。说不出具体失败场景的不记。
4. **核验必跑命令**：
   跑钩子检查 `node --test .agents/hooks/tests/test_net_checks.mjs`，并按 `net-verify` 技能派 Qwen（`bailian`）执行对应模块的 Maven 测试/门禁，核对原始 `Tests run / Failures / Errors` 数字。
5. **独立子代理复核（按需必派）**：
   凡改动涉及协议编解码、Netty `ByteBuf`/线程安全、Disruptor 队列、MQTT QoS/Raft 状态机或跨多模块大批文件时，调用 `invoke_subagent`（`TypeName="net-java-reviewer"`, `Workspace="inherit"`），**只给 diff 范围与 `.agents/rules/code-review.md` 路径，不附带主会话结论**；收回报告后逐条核实采信。

## 标准输出格式

```markdown
### 审查结论：通过 / 不通过（CRITICAL n · HIGH n · MEDIUM n · LOW n）

| 级别 | 位置（文件:行号） | 问题描述 | 具体失败场景 | 修复建议 |
| --- | --- | --- | --- | --- |

### 已核验的命令与原始结果
- `<命令>` → `<原始汇总结果>`

### 协议契约 / 模块依赖变更说明
### 未覆盖部分及原因
```
