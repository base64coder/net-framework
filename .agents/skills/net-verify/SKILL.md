---
name: net-verify
description: net-framework 的构建与测试验证流程。改完代码准备说"完成 / 通过"前、提交检查点前、或测试结果可疑时使用：选对 Reactor 模块与测试层级（模块单测 / EmbeddedChannel / Live 联机测试 / core JaCoCo 95% 门禁 / 钩子自测），通过 cursor-agent-orchestrator 的 bailian (Qwen) 运行时执行并核实原始数字，排查 Windows JDK 21 环境假失败。
---

# net-verify · 构建与测试验证

**铁律：说「完成 / 通过 / 已修好」之前，必须贴出真实执行的命令与原始汇总行；没跑的层级明确写没跑；Maven 测试通过 `cursor-agent-orchestrator` 的 `bailian`（Qwen）派发执行并核对数字，不在主管会话静默代跑。**

## 1. 按改动范围选择验证层级

| 改动内容 | 至少要跑的验证命令 |
| --- | --- |
| `.agents/hooks/` 钩子或守卫规则 | `node --test .agents/hooks/tests/test_net_checks.mjs` |
| `extensions/<xxx>-extension` 单独改动 | `mvn -pl extensions/<xxx>-extension -am test`（若协议核心实现在 `core`，同步跑 `core` 对应协议测试） |
| `core` 协议 Handler / Netty / Disruptor / Guice | `mvn -pl core -am test`（可先定向跑对应 `*Test` / `*EmbeddedTest` / `*LiveTest`，收尾跑全模块） |
| `core/bootstrap/config/**` 配置加载/加密/刷新 | `mvn -pl core -am verify`（**必跑 `verify`**：触发 `check-config-coverage` JaCoCo 95% 指令覆盖率门禁） |
| `framework/net-cluster/*`（RPC / LoadBalance / Raft） | `mvn -pl framework/net-cluster -am test`（或指定子模块如 `framework/net-cluster/cluster-raft`） |
| `net-annotations` / `net-api` / `.proto` / 删改类名 / 提交前收口 | `mvn clean verify`（全仓重编 Protobuf + 全模块单测 + JaCoCo 门禁） |

## 2. 标准命令写法

派给 Qwen（`runtime: "bailian"`, `report: "once"`, `cwd: "e:/Projects/plan-project/net-framework"`）时，使用单条无管道命令，并显式设置短临时目录：

Windows PowerShell：

```powershell
# 全仓编译 + 单测 + 覆盖率门禁
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn clean verify

# 指定模块联编测试（必须带 -am，防读取 D:\dev\.m2\repository 陈旧快照）
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn -pl core -am test

# 定向跑指定测试类（PowerShell 中 -D 参数必须加引号，防止 . 被拆参）
$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'; mvn -pl core -am test "-Dtest=ProtocolGatewayLiveTest,MqttBrokerQoSRetainEmbeddedTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

Bash（Git Bash / Qwen CLI 沙箱）：

```bash
TMP=/c/Temp TEMP=/c/Temp mvn clean verify
TMP=/c/Temp TEMP=/c/Temp mvn -pl core -am test
TMP=/c/Temp TEMP=/c/Temp mvn -pl core -am test -Dtest=ProtocolGatewayLiveTest -Dsurefire.failIfNoSpecifiedTests=false
```

> **并行隔离提醒**：若并行工作包确需本地 `install` 测试跨模块产物，必须加 `-Dmaven.repo.local=C:\Temp\m2-<工作包>`，严禁直接写入共享仓 `D:\dev\.m2\repository`。

## 3. 本机常见环境假失败排查（先排除环境，再怀疑代码）

| 现象 | 根因 | 处置办法 |
| --- | --- | --- |
| Netty `NioEventLoop` / `Selector.open()` 抛 `IOException: Invalid argument: connect` | Windows 下 JDK 21 用 AF_UNIX 套接字建管道，默认长 `TMP` 路径触发系统限制 | 命令前固定设置 `$env:TMP = 'C:\Temp'; $env:TEMP = 'C:\Temp'`（或 `TMP=/c/Temp TEMP=/c/Temp`） |
| PowerShell 跑 `mvn -Dtest=a.b` 报 `Unknown lifecycle phase ".b"` | PowerShell 未加引号时把 `-Dkey=a.b` 按 `.` 拆成了多个参数 | 给所有 `-D...` 参数加双引号：`"-Dtest=ClassA"` |
| 子模块编译报找不到 `net-api` / `core` 新增方法 | 未加 `-am`，Maven 从 `D:\dev\.m2\repository` 解析到了旧快照 | 加上 `-am` 从当前 Reactor 源码联编上游模块 |
| 改了 `.proto` 或删改 Java 类后报错诡异 / 旧类仍被扫描到 | `target/classes` 或 `generated-sources` 残留旧产物 | 加上 `clean` 重新生成编译 |
| `core` 单测全绿但 `mvn verify` 失败（`Rule violated for package com.dtc.core.bootstrap.config`） | `core/pom.xml` 配置了 `com.dtc.core.bootstrap.config` 8 个核心类指令覆盖率 >= 95% 门禁 | 查看 `core/target/site/jacoco/index.html` 补齐未覆盖分支单测，严禁调低或注释门禁 |

## 4. 验证结果汇报格式

```markdown
- `<实际执行的命令>` → `Tests run: N, Failures: 0, Errors: 0, Skipped: K`（核对自 Surefire 原始输出；若含 verify 说明 JaCoCo 门禁结果）
- 未执行的测试层级及原因（如有）
```
