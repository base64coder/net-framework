# HTTP 请求处理：最佳实践与修复改造计划

本文档基于对 `HTTP_REQUEST_PROCESSING_LOGIC.md` 与当前实现的对照分析，给出**最佳实践**与**分阶段修复/改造计划**，便于评审与排期。

---

## 一、最佳实践（原则）

### 1. 单一写回路径

- **原则**：凡从 Netty HTTP Pipeline 写出到客户端的对象，应与 Pipeline 编码器契约一致。
- **实践**：业务层统一产出 `ResponseEntity`（或领域 DTO），在**紧靠 Channel 的边界**转换为 `FullHttpResponse`（或确保 Pipeline 中存在可编码 `ResponseEntity` 的专用 outbound 处理器）。
- **避免**：在部分分支 `writeAndFlush(FullHttpResponse)`、在另一部分 `writeAndFlush(ResponseEntity)`，而 Pipeline 仅配置 Netty 标准 `HttpResponseEncoder`（只认 `HttpObject`）。

### 2. Filter 链语义清晰

- **原则**：Filter 返回「中断」时，**不得**再执行业务链（路由、中间件、控制器）。
- **实践**：`doFilter` 结束后只消费**一份**结果：要么来自 Filter 短路时写入的 `Response`，要么来自 `targetChain` 执行一次得到的响应。
- **避免**：用「状态码是否为 200 且 body 是否为空」推断是否再跑一遍业务——该启发式不可靠，会导致双次执行或 Filter 失效。

### 3. 与文档/架构命名对齐

- **原则**：设计文档描述「统一请求/响应模型」时，应使用代码中的真实类型名（`RequestEntity` / `ResponseEntity`），并标明**派发 SPI**（`HttpRequestDispatching`）与默认实现（`CoreRoutingHttpRequestDispatching`）。
- **实践**：文档与 onboarding 以「队列线程 → `HttpMessageHandler` → `dispatch` → `HttpRequestHandler`」为准，避免混用已废弃别名（如 `HttpRequestEx`）。

### 4. 「统一包装」与实现机制一致

- **原则**：若对外宣称「AOP + ResponseWrapperAdvice」，则必须在 IoC 中通过 `bindInterceptor`（或等价机制）挂到控制器/路由方法上；否则应在文档中写明**实际生效路径**（例如 `WebControllerScanner.handleReturnValue`）。
- **实践**：二选一——**要么**补齐 AOP 注册使 `ResponseWrapperAdvice` 真实参与 HTTP 路径，**要么**将文档与 README 改为以 `WebControllerScanner` + `ApiResponseConverter` 为主叙事。

### 5. 异步消费与副作用

- **原则**：`NetworkMessageConsumer` 的重试/DLQ 会改变「失败即当场回写」的语义，应在运维/文档中说明：客户端可能超时后收到异步侧效果或仅 DLQ 记录。
- **实践**：对 HTTP 明确「是否对幂等请求重试」「DLQ 是否触发告警/补偿」策略，避免与「立即 5xx」假设冲突。

### 6. 测试覆盖关键路径

- **原则**：Filter 全通过、Filter 中断、200 空 body、非 200、发布队列失败、handler 异常等路径均应有单测或集成测试。

---

## 二、问题摘要（待修复项）

| 优先级 | 问题 | 影响 |
|--------|------|------|
| P0 | `HttpRequestHandler.handleRequest` 在 Filter 后可能再次调用 `processRequestInternal`，且 Filter 返回 false 后仍可能进入业务 | 逻辑错误、双次计费/双写风险、安全 Filter 可能被绕过 |
| P0 | `HttpExtension` 错误路径 `writeAndFlush(ResponseEntity)` 与标准 `HttpResponseEncoder` 不匹配 | 编码失败或不可预期行为 |
| P1 | 文档/README 与真实机制不一致（`ResponseWrapperAdvice` 未绑定拦截器） | 误导维护者与 Code Review |
| P2 | 文档仍使用旧类型名与过时行号 | 降低文档可信度 |

---

## 三、修复与改造计划（分阶段）

### 阶段 A：行为修复（最小改动，优先上线）

**目标**：消除双次执行与 Filter 绕过；统一错误写回类型。

1. **`HttpRequestHandler.handleRequest` 重构（P0）**
   - 删除「`statusCode != 200 || body 非空` 则 return，否则再调 `processRequestInternal`」的分支。
   - 约定：`filterRegistry.doFilter` 完成后，**仅**使用 `finalResponse[0]`（或由 Filter 在短路时显式填充的同一引用）作为唯一出口。
   - 若需支持「Filter 仅修改 response 而不调 target」：应在 Filter 契约中明确（例如中断时必须设置非占位响应），或在 `DefaultFilterChain` 中在 `return false` 时携带标志位，**禁止**在无 `targetChain` 执行时再次调用业务方法。
   - 交付：单元测试覆盖——无 Filter、Filter 全通过、Filter 返回 false、200+空 body、201+body。

2. **`HttpExtension` 错误响应与 `onException`（P0）**
   - 将 `sendErrorResponse`、`onException` 中的 `ResponseEntity` 在写出前转为 `FullHttpResponse`（抽取与 `HttpMessageHandler.convertToNettyResponse` 共用的工具方法，避免重复逻辑）。
   - 或：在 HTTP Pipeline 增加 `MessageToMessageEncoder`/`ChannelOutboundHandler`，仅用于 `ResponseEntity` → `FullHttpResponse`，且与现有编码器顺序文档化。
   - 推荐前者（共用转换），Pipeline 保持简单。

3. **回归验证**
   - 手工或自动化：发布队列失败、handler 内异常、`onException` 路径均能收到合法 HTTP 响应。

**预估**：1～2 人日（含测试）。

---

### 阶段 B：一致性与可维护性（中风险）

**目标**：文档、README 与代码机制一致；可选收敛「包装」实现。

1. **文档更新（P1）**
   - 更新 `HTTP_REQUEST_PROCESSING_LOGIC.md`（及 `HTTP_PROCESSING_FLOW_UPDATE.md` 若仍存在）：`RequestEntity`/`ResponseEntity`、`HttpRequestDispatching`、成功/错误均经 `FullHttpResponse` 写出；修正流程图。
   - 说明 `NetworkMessageConsumer` 重试/DLQ 对 HTTP 的语义。

2. **`ResponseWrapperAdvice` 决策（二选一）**
   - **方案 B1**：在合适 `AbstractModule` 中 `bindInterceptor`，使带注解的控制器方法经 `ResponseWrapperAdvice`，并与 `WebControllerScanner.handleReturnValue` 去重（避免双重包装）。
   - **方案 B2**：不启用全局 AOP，文档统一改为「`WebControllerScanner` + `ApiResponseConverter` + `I18nMessageHandler`」，`ResponseWrapperAdvice` 标记为可选/实验或删除未使用绑定。
   - 建议在架构评审会选定其一并写入 `README.md`。

**预估**：1～3 人日（视 B1/B2 与去重范围而定）。

---

### 阶段 C：增强与长期优化（可选）

1. **Filter 与 `ResponseEntity` 占位模型**
   - 评估是否引入「未处理 / 已处理」显式状态，替代「默认 200 空 body」占位，减少 Filter 误用。

2. **指标与观测**
   - 对 DLQ、重试次数、双次处理（修复后应为 0）增加 metric 或日志采样，防止回归。

3. **集成测试**
   - 端到端：Netty 启动 → HTTP 客户端 → 断言状态码与 body；覆盖 Filter 短路。

**预估**：按排期滚动。

---

## 四、验收标准（阶段 A 完成即视为本轮达标）

- [ ] 任意请求路径下，`processRequestInternal` 对同一 `RequestEntity` **最多执行一次**。
- [ ] Filter `doFilter` 返回 `false` 后，**不**再执行路由/控制器。
- [ ] `HttpExtension` 队列发布失败、`onException`、`sendErrorResponse` 写出的均为 Pipeline 可编码的 **`FullHttpResponse`**（或与明确注册的编码器一致）。
- [ ] 新增/更新单测覆盖上述场景；CI 通过。

---

## 五、建议排期

| 周次 | 内容 |
|------|------|
| 第 1 周 | 阶段 A：`HttpRequestHandler` + `HttpExtension` + 单测 + CI |
| 第 2 周 | 阶段 B：文档 + ResponseWrapper 决策与落地 |
|  backlog | 阶段 C |

---

## 六、参考文件（实施时优先打开）

- `core/src/main/java/com/dtc/core/network/http/HttpRequestHandler.java`
- `extensions/http-extension/src/main/java/com/dtc/http/HttpExtension.java`
- `core/src/main/java/com/dtc/core/messaging/handler/HttpMessageHandler.java`
- `core/src/main/java/com/dtc/core/network/netty/PipelineConfigurer.java`
- `core/src/main/java/com/dtc/core/web/filter/DefaultFilterChain.java`
- `HTTP_REQUEST_PROCESSING_LOGIC.md`
