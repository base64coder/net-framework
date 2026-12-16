# 研发流程与主管编排口径（net-framework）

> 团队共享（Antigravity 工作区配置 `.agents/`）。仓库根 [`GEMINI.md`](../../GEMINI.md) 里的硬约束优先于本文件；本文件优先于任何内置或通用插件技能。

## 1. 五个研发阶段与对应工具

| 阶段 | 产出 | 用什么 | 本仓口径 |
| --- | --- | --- | --- |
| 需求分析 | 需求单 `docs/specs/YYYY-MM-DD-<主题>.md` | `net-requirements` 技能 + `ask_question` | 按 [`.agents/rules/requirements-analysis.md`](requirements-analysis.md) 模板；**有两种读法且影响协议契约/线程模型时先问** |
| 开发计划 | 计划 `docs/plans/YYYY-MM-DD-<主题>.md` | 计划编写（复杂改造可建议 `/plan`） | 拆分为可独立编译验证、文件不重叠的工作包；写清 Reactor 模块编译顺序 |
| 编码实现 | 代码 + 单元/管道测试 | 主管子代理 + TDD + [`.agents/rules/code-review.md`](code-review.md) §2 | 新协议/状态机逻辑先写失败的 `EmbeddedChannel` 或单测；改存量代码先补特征测试再改 |
| 测试验证 | 跑过的真实命令与原始汇总行 | `net-verify` 技能 + Qwen（`bailian`） | 说「完成 / 通过」前必须贴出真实命令与原始 `Tests run` 汇总行；没跑的层级明确写没跑 |
| 代码审查 | 分级的发现清单 | `net-code-review` 技能 / `net-java-reviewer` 子代理 | 按 [`.agents/rules/code-review.md`](code-review.md)；CRITICAL / HIGH 不清零不准进入提交检查点 |

---

## 2. 本仓工作流覆盖项

1. **文档落点**：需求单写到 `docs/specs/`、开发计划写到 `docs/plans/`（本仓 `docs/` 已在 `.gitignore` 忽略，本地保存不入库）。不要把长篇架构设计或改造计划只留在会话临时目录里。
2. **提交与发布禁令**：
   - 只有需求方明确说「提交」才执行 `git commit`（计划里的 Commit 步骤仅代表可提交检查点）；提交说明严禁附带 `Co-authored-by: Cursor <cursoragent@cursor.com>`。
   - 未经需求方明确指示，**严禁执行** `git push`、`mvn deploy`（根 `pom.xml` 配有内网私服 `11.0.0.122:8894`）、建分支、建 worktree、`git reset --hard` / `checkout --` / `restore`。
3. **不用隔离 worktree、严防跨项目 SNAPSHOT 污染**：
   - 本机多仓库共用本地 Maven 仓库 `D:\dev\.m2\repository`。子代理一律使用默认 `Workspace="inherit"`；
   - 并行工作包在未获主管统一安排前**严禁无隔离执行 `mvn install`**，需要本地安装调试时必须指定独立本地仓 `-Dmaven.repo.local=C:\Temp\m2-<工作包>`。
4. **语言约定**：与需求方对话一律用中文；代码注释沿用所在文件的语言（本仓以中文技术注释与标准 Javadoc 为主）。

---

## 3. 什么时候必须停下来问（统一使用 `ask_question`）

凡遇以下需需求方拍板的事项，**一律使用 `ask_question` 工具生成 2～4 个互斥选项卡片**（推荐项置顶并以 `(Recommended)` 开头，写明对线缆协议、模块依赖、吞吐/延迟或下游兼容性的影响），严禁只在正文列文字让需求方手打回复：

1. 需求有两种读法且实现差异大（改线缆帧格式 / 改 `.proto` 字段语义 / 改模块依赖边界 / 改 Disruptor 线程语义）；
2. 需要突破 [`GEMINI.md`](../../GEMINI.md) §2「硬约束」中的任何一条（如引入新三方重依赖、调整模块分层、变更配置格式）；
3. 需要执行不可逆或对外动作：推送远端、发布 Nexus 私服（`mvn deploy`）、删除已有协议扩展模块。

拿到裁决后，将「日期 + 所选方案 + 落点章节」回写进 `docs/specs/` 或 `docs/plans/` 文档（旧结论用 `~~删除线~~` 保留演变记录）。

---

## 4. 主管编排与多工种分工

Antigravity 任**项目主管**：查现状 → 写方案 → 用 `ask_question` 拿裁决 → 划分文件不重叠的工作包 → 派发执行 → 派 Qwen 验证测试数字 → 派独立审查 → 汇总汇报。

### 4.1 工种通道表

| 工种 | 交给谁 | 调用通道 | 口径说明 |
| --- | --- | --- | --- |
| 后端编码（`core` / `framework/*` / `extensions/*`） | 主管子代理（`invoke_subagent`，`TypeName="self"`，`Workspace="inherit"`） | Antigravity 子代理 | 按模块或包拆分工作包，**并行工作包的文件清单绝不重叠**；子代理可跑 `mvn test-compile` 编译自检，测试统一交 Qwen |
| 测试验证（Maven 单测 / JaCoCo / Node 钩子测试） | 百炼 Qwen（`runtime: "bailian"`，`report: "once"`） | `cursor-agent-orchestrator`（或插件 `net-orchestrator`）的 `cursor_agent_spawn` | 只跑白名单测试命令、只允许修改测试代码；测试失败时只给根因与修改建议，不改产品源码 |
| 独立代码审查 | `net-java-reviewer`（`invoke_subagent`，`TypeName="net-java-reviewer"`，`Workspace="inherit"`） | Antigravity 只读子代理 | 改动涉及协议帧编解码、Netty `ByteBuf`/EventLoop、Disruptor、MQTT QoS/Raft 状态机或大批文件时必派；只给范围，不喂主管结论 |
| 跨仓前端联调（若有配套管理端/客户端） | `cursor-agent`（`runtime: "cursor"`，固定 `model: "grok-4.7-high-fast"`） | `cursor_agent_spawn` | 本仓纯后端网关无前端代码；仅当需求跨仓涉及前端仓库时按全局公约派发，严禁传 `gpt-5.*` / `claude-*` 按量模型 |

### 4.2 Orchestrator 通道使用规则

- MCP 服务配置位于工作区根 [`.mcp.json`](../../.mcp.json)、工作区插件 [`.agents/plugins/net-orchestrator/mcp_config.json`](../plugins/net-orchestrator/mcp_config.json) 及全局 `~/.gemini/config/mcp_config.json`。
- **同源调用铁律**：一个会话从哪个服务名（`cursor-agent-orchestrator` 或 `net-orchestrator_cursor-agent-orchestrator`）执行 `spawn`，后续 `check` / `reply` / `result` / `kill` **必须走同一个服务名**（会话状态保存在各自进程内，混用会找不到 `session_id`）。
- `spawn` 返回后，按提示用 `run_command` 在后台启动 watcher 命令，随即结束当前轮等待异步通知，**不要轮询**。
- 若当前会话工具列表中未加载 `cursor_agent_spawn`：如实报告待跑命令、工作目录与原因，请需求方确认 MCP 连接，**不在主管会话里静默代跑冒充 Qwen 结果**。

### 4.3 派发编码子代理时必须附带的禁止事项

每次派发工作包时，任务描述中必须显式写清以下红线：

1. Windows 下跑 Maven 前先设 `$env:TMP='C:\Temp'; $env:TEMP='C:\Temp'`；不执行无隔离 `mvn install` 污染 `D:\dev\.m2\repository`（确需安装用 `-Dmaven.repo.local=C:\Temp\m2-<工作包>`），绝不执行 `mvn deploy`。
2. 不执行 `git commit` / `push`、不建分支或 worktree、不执行 `git reset --hard` / `clean -f` / `checkout --` / `restore`。
3. 只修改本工作包列明的文件，严禁顺手改动其他模块文件。
4. 严格遵守 [`GEMINI.md`](../../GEMINI.md) §2 硬约束（禁引入 Spring / MyBatis / Guice AOP / `javax.inject` / `javax.annotation` / `extension.xml`）与 [`.agents/rules/code-review.md`](code-review.md) 检查清单。
5. 交付时列出：修改文件清单、编译检查命令与输出、待主管派 Qwen 执行的测试命令、未覆盖部分。

### 4.4 测试与修复闭环

1. 编码子代理交付后，主管按 `net-verify` 技能确定验证命令，派 Qwen（`runtime: "bailian"`）执行（单条无管道命令，写清 `cwd` 与需回报的 `Tests run / Failures / Errors`）。
2. 若测试失败，主管核实 Qwen 的分析建议后，派回原编码子代理修复（主管不亲自下场改被测业务源码），修完再次派 Qwen 复测。
3. 主管核对 Surefire / JaCoCo 原始报告数字无误后，方可写入方案记录并向需求方汇报。
