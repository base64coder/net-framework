# Guice 迁移后续：移除与改造计划

本文档承接 **`删除模块.md`** 中已完成项（`bootstrap/ioc` → Guice、`GuiceApplicationContext` 门面、`com.dtc.framework.beans/context` 占位等），列出**后续移除与改造**的分阶段计划、建议顺序与风险说明。

**主链路约束**：不得破坏 Netty → 扩展 → Disruptor → Consumer → 各协议 Handler 的异步消息架构（参见 `docs/TCP_REQUEST_PROCESSING_LOGIC.md`、`docs/ARCHITECTURE_MERMAID.md`）。

---

## 一、总体目标

1. **减少「类 Spring」表面**：逐步弱化 **`ApplicationContext` / `getBean` / `getBeansOfType`**，改为 **`Injector` 注入、显式 `bind()`、或窄接口门面**。
2. **收缩占位代码**：将 **`core` 下 `com.dtc.framework.beans/*`、`com.dtc.framework.context/*`** 中与 **`net-annotations`**、`ServerConfiguration`、`ConfigurationService` 可合并的部分迁出或删除，避免长期「假 framework 包」。
3. **测试与文档对齐**：恢复或重写占位 / `@Disabled` 测试；**`README.md` / `删除模块.md` / `plan.md`** 已与当前 **Guice、`net-api` / `net-netty-servlet` / `net-http-mvc` 边界** 对齐（**`docs/`** 其余篇目仍建议随代码渐进更新）。
4. **保持可编译可演进**：优先小步 PR，每步 **`mvn compile -pl core -am`**（及目标模块）通过。

---

## 二、阶段 A：门面与扩展（影响面大，宜分 PR）

**状态（仓库当前）**：A1～A5 **主干已完成**；HTTP 与 `net-web` 解耦通过 **`net-api`**（`HttpRequestDispatching`）、**`net-netty-servlet`**（Servlet 适配）、**`net-http-mvc`**（可选 Servlet MVC + `ModuleProvider`）落地，`core` **不再** Maven 依赖 `net-web`。

| 序号 | 项 | 现状（历史） | 改造方向 | 预期产出 |
|------|----|------|----------|----------|
| A1 | **`ExtensionLifecycleHandler`** | ~~大量 `applicationContext.getBean(...)`~~ | 改为注入 **`Injector`**… | ~~去掉对通用 `ApplicationContext` 的强依赖~~ **已完成** |
| A2 | **`NetworkService`** | ~~仍通过 `getBean` 取核心组件~~ | 启动期持有 **`Injector`**… | **已完成**（`getInjector()` 等） |
| A3 | **`MessageHandlerRegistry`…** | ~~依赖 `ApplicationContext`~~ | 改为 **`Injector`**… | **已完成**（含 `ComponentScanConfig(Injector)` 等） |
| A4 | **`http-extension`** | ~~`ApplicationContext`…~~ | 扩展侧 **`Injector`**… | **已完成** |
| A5 | **HTTP 与 `net-web`** | ~~`UnifiedHttpRequestHandler` 在 `core` 依赖 `DispatcherServlet`~~ | SPI + 集成模块 | **已完成**：契约 **`HttpRequestDispatching`**；适配 **`net-netty-servlet`**；MVC 集成 **`net-http-mvc`** |

**风险与节奏**：A 阶段已合入主干；后续以 **B～F** 小步收尾为主，仍保持 **`mvn compile -pl core -am`**（及含 `net-http-mvc` 场景）可演进。

---

## 三、阶段 B：`ApplicationContext` 门面本身（依赖 A 的进度）

**状态（仓库当前）**：B1～B3 **已完成**（单 `Injector` + 门面缓存与契约收缩；`register` 已从接口移除）。

| 序号 | 项 | 改造方向 | 状态 |
|------|----|----------|------|
| B1 | **`GuiceApplicationContexts` 子注入器 + `ApplicationContext` 绑定** | ~~子/父双 `Injector`~~ → **同一 `Injector`** 末尾追加模块绑定 `ApplicationContext`（惰性 `Provider` 指向已构造的 `GuiceApplicationContext`） | **已完成** |
| B2 | **`getBeansOfType` / 定义名** | `getBeanDefinitionNames`、`containsBean` 仅遍历 **绑定键**并做**名集合缓存**；`getBeansOfType` 文档化 **Guice 下会 `getInstance`**（`Object.class` 慎用）；组件扫描仍以 **`Injector` + `GuiceBeans`** 为主 | **已完成** |
| B3 | **`ApplicationContext.register(...)`** | 从接口与 `GuiceApplicationContext` **删除**；自动配置处理器已随阶段 C **整体移除** | **已完成** |

---

## 四、阶段 C：自动配置与条件注解（~~已删除~~）

**决策**：Guice 下以 **`Module` / `ModuleProvider` / 显式 `bind()`** 为唯一装配扩展点，**不再保留** Spring Boot 式自动配置与 `ConditionalOn*` 条件注解栈。

| 序号 | 项 | 说明 |
|------|----|------|
| ~~C1~~ | **`AutoConfigurationSelector`、`com.dtc.framework.beans.annotation.*`（条件注解）** | 已从 **`core`** 删除 |
| ~~C2~~ | **`AutoConfigurationProcessor`、`AutoConfigurationLoader`、`META-INF/dtc/autoconfigure.imports`** | 已从 **`core`** 删除 |
| ~~C3~~ | **`ConditionContextImpl`、`DefaultListableBeanFactory`** | 已删除；**`com.dtc.framework.beans.env.*`**、**`ReflectionUtils`** 等其它占位仍保留（供配置/反射路径） |
| 附加 | **`net-annotations`**：`@AutoConfiguration`、`@EnableAutoConfiguration`、`com.dtc.annotations.condition.*`、**`com.dtc.framework.annotations.ConditionalOn*`** | 已删除，避免与已移除能力同名残留 |

---

## 五、阶段 D：AOP / 反射适配层（技术债清理）

| 序号 | 项 | 改造方向 |
|------|----|----------|
| D1 | **`ReflectiveMethodInvocationAdapter` + `ValidationModule` 动态代理** | 与 **`SmartTransactionInterceptor`** 对齐：直接实现 **`org.aopalliance.intercept.MethodInterceptor`**，去掉 `Object` / `Proxy` 中间层 |
| D2 | **`TransactionInterceptor`、`DistributedTransactionInterceptor`** | 若与 **`PersistenceModule`** 中 **Smart** 路径重复，评估合并或只保留一条事务链 |
| D3 | **`PostConstructModule` + `javax.annotation.PostConstruct`** | **已完成**：已迁 **`jakarta.annotation.PostConstruct`**（`PostConstructModule` / `MessageHandlerInitializer`）；可选后续为降低 `TypeListener` 扫描成本再评估 Guice 扩展 |

---

## 六、阶段 E：配置与 `@Value`（能力补全）

| 序号 | 项 | 改造方向 |
|------|----|----------|
| E1 | **`ValueInjectionTest`（当前 `@Disabled`）** | 实现 **`@Value` 等价策略**：Guice **`@Provides` + 显式绑定**、或从 **`ConfigurationService`** 绑定到配置 POJO |
| E2 | **`HttpServiceConfiguration` 等 `@ConfigurationProperties`** | 与 **`ConfigurationService` / YAML** 的填充路径对齐；缺则补 **启动时绑定或初始化** |

---

## 七、阶段 F：测试恢复与 CI

| 序号 | 项 | 说明 |
|------|----|------|
| F1 | **`net-persistent`：`JdbcRepositoryTest`、`TransactionTest`（占位）** | 用 **`Guice.createInjector` + H2 + 事务相关 Module** 重写最小 CRUD / 回滚 |
| F2 | **`net-web`：`WebPersistenceIntegrationTest`（占位）** | 用 **`Injector` + `DispatcherServlet`** 或等价最小集成重写 |
| F3 | **全量 `mvn test` / `test-compile`** | 修复与迁移无关的历史失败用例，统一 CI 口径 |

---

## 八、阶段 G：文档与对外叙事

| 序号 | 项 | 状态 / 说明 |
|------|-----|----------------|
| G1 | 更新 **`README.md`** 中仍描述「自研 IoC / net-beans」的章节 | **进行中**：**`README.md` / `删除模块.md` / `plan.md`** 已与 Guice、`net-api` / `net-netty-servlet` / `net-http-mvc` 对齐；已补充 **Protobuf/gRPC 与 `@GrpcGenerated` / 无 `javax.annotation-api`** 说明；**`docs/`** 仍建议逐项对照 |
| G2 | **`docs/`** 架构图、启动序列中若仍写 `AnnotationConfigApplicationContext`，改为 **Guice + 门面** | 待办 |
| G3 | **`NET_API_DEPENDENCY_ANALYSIS.md`、`GUICE_MIGRATION_FEASIBILITY.md`** 与当前 `framework` 模块列表对齐或标注「历史稿」 | **部分完成**：**`GUICE_MIGRATION_FEASIBILITY.md`** 文首已标注历史稿；**`NET_API_DEPENDENCY_ANALYSIS.md`** 仍待对照或标注 |
| G4 | **Protobuf / gRPC 代码生成与 `javax.annotation`** | **已完成**：父 POM 升级 **`protobuf` 4.29.x**、**`grpc-java` 1.74.x**；`protoc-gen-grpc-java` 与运行时对齐；存根使用 **`@io.grpc.stub.annotations.GrpcGenerated`**，**`core` 已移除 `javax.annotation-api`**；`xolstice/protobuf-maven-plugin` 保留 **`@generated=omit`** 以兼容旧插件默认行为 |

---

## 九、建议执行顺序（简版）

1. ~~**A1 → A5**（扩展与消息 / Web 扫描 / HTTP 与 `net-web` 解耦）~~ — **主干已完成**。  
2. ~~**B1～B3**（`ApplicationContext` 门面：单 `Injector`、`register` 移除、名缓存）~~ — **已完成**。  
3. **D1**（校验拦截器直写 AOP Alliance）— 相对独立、风险低。  
4. ~~**C1～C3**（自动配置 / 条件注解）~~ — **已删除**，扩展请用 **`ModuleProvider`**。  
5. **F1～F3**（测试与 CI）。  
6. **E\*、G\*** — 随主链稳定后收尾（**G** 含 README / `删除模块.md` / `docs` 与 Guice、模块边界对齐；**G4** 工具链与 Jakarta 对齐见上表）。

---

## 十、参考文档

- **`删除模块.md`**：已删除模块清单、当前迁移快照（第十一节）。  
- **`docs/TCP_REQUEST_PROCESSING_LOGIC.md`、`docs/ARCHITECTURE_MERMAID.md`**：禁止误删的主链路说明。

---

*计划随仓库演进更新；实施前请以当前分支与编译结果为准。*
