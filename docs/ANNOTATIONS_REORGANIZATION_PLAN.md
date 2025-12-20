# 注解模块重新规划方案

## 当前问题分析

### 1. 注解分散在多个模块
- `framework/ioc-annotations` - IoC相关注解（Component, Service, Repository, Autowired等）
- `framework/web-annotations` - Web相关注解（RestController, RequestMapping, MessageHandler等）
- `framework/persistence-annotations` - 持久化相关注解（Table, Column, Id等）
- `api/annotations` - API相关注解（NotNull, Nullable）

### 2. 存在重复注解
- `ioc-annotations` 和 `web-annotations` 都有 `Service` 和 `Repository` 注解
- 这会导致：
  - 导入混淆（不知道用哪个）
  - 维护困难（需要同时修改两个地方）
  - 依赖关系混乱

### 3. 依赖关系复杂
- `web-annotations` 依赖 `ioc-annotations`
- 但两者都有相同的注解，造成循环依赖的风险

## 重新规划方案

### 方案：统一注解模块（推荐）

创建一个统一的 `framework/annotations` 模块，内部按包分类管理所有注解。

#### 新的包结构

```
framework/annotations/
├── src/main/java/com/dtc/annotations/
│   ├── ioc/              # IoC相关注解
│   │   ├── Component.java
│   │   ├── Service.java
│   │   ├── Repository.java
│   │   ├── Autowired.java
│   │   ├── Value.java
│   │   ├── PostConstruct.java
│   │   └── PreDestroy.java
│   ├── web/              # Web相关注解
│   │   ├── RestController.java
│   │   ├── RequestMapping.java
│   │   ├── GetMapping.java
│   │   ├── PostMapping.java
│   │   ├── PutMapping.java
│   │   ├── DeleteMapping.java
│   │   ├── RequestBody.java
│   │   ├── ResponseBody.java
│   │   ├── RequestParam.java
│   │   ├── PathVariable.java
│   │   ├── MessageHandler.java
│   │   ├── TcpHandler.java
│   │   ├── UdpHandler.java
│   │   ├── WebSocketHandler.java
│   │   └── MqttHandler.java
│   ├── persistence/      # 持久化相关注解
│   │   ├── Table.java
│   │   ├── Column.java
│   │   ├── Id.java
│   │   ├── OneToOne.java
│   │   ├── OneToMany.java
│   │   ├── ManyToOne.java
│   │   ├── ManyToMany.java
│   │   ├── CascadeType.java
│   │   └── FetchType.java
│   └── api/              # API相关注解（可选，或保留在api模块）
│       ├── NotNull.java
│       └── Nullable.java
```

#### 优势

1. **统一管理**：所有注解在一个模块中，易于查找和维护
2. **避免重复**：每个注解只有一个定义
3. **清晰的包结构**：按功能分类，包名清晰
4. **简化依赖**：其他模块只需依赖一个 `annotations` 模块
5. **易于扩展**：新增注解时，只需在对应包下添加

#### 迁移步骤

1. **创建新模块**
   - 创建 `framework/annotations` 模块
   - 配置 `pom.xml`

2. **迁移注解文件**
   - 从 `ioc-annotations` 迁移到 `annotations.ioc`
   - 从 `web-annotations` 迁移到 `annotations.web`
   - 从 `persistence-annotations` 迁移到 `annotations.persistence`
   - 从 `api/annotations` 迁移到 `annotations.api`（可选）

3. **解决重复注解**
   - 保留 `ioc` 包下的 `Service` 和 `Repository`
   - 删除 `web` 包下的重复注解
   - 更新 `web` 包下的注解，使其引用 `ioc` 包的注解

4. **更新依赖**
   - 更新所有使用注解的模块的 `pom.xml`
   - 更新所有导入语句

5. **废弃旧模块**
   - 标记旧模块为废弃
   - 在下一个主版本中删除

## 实施计划

### 阶段1：准备阶段
- [ ] 创建 `framework/annotations` 模块
- [ ] 配置 `pom.xml` 和依赖关系

### 阶段2：迁移阶段
- [ ] 迁移 IoC 注解
- [ ] 迁移 Web 注解（解决重复问题）
- [ ] 迁移持久化注解
- [ ] 迁移 API 注解（可选）

### 阶段3：更新引用
- [ ] 更新 `core` 模块的导入
- [ ] 更新 `extensions` 模块的导入
- [ ] 更新所有其他使用注解的地方

### 阶段4：测试和验证
- [ ] 编译测试
- [ ] 功能测试
- [ ] 更新文档

### 阶段5：清理
- [ ] 标记旧模块为废弃
- [ ] 更新文档说明迁移路径

## 注意事项

1. **向后兼容**：在迁移期间，可以考虑在旧模块中保留注解，但标记为 `@Deprecated`，并添加迁移说明
2. **版本管理**：建议在下一个主版本（如 2.0.0）中完成迁移
3. **文档更新**：更新所有相关文档，说明新的包结构

## 替代方案

如果不想大范围重构，可以考虑：

### 方案B：保留模块分离，但统一包名
- 保留模块分离（便于按需依赖）
- 但统一包名为 `com.dtc.annotations.*`
- 解决重复注解问题

### 方案C：最小改动
- 只解决重复注解问题
- 删除 `web-annotations` 中的 `Service` 和 `Repository`
- 统一使用 `ioc-annotations` 中的定义

## 推荐

**强烈推荐方案A（统一注解模块）**，因为：
- 长期维护成本更低
- 结构更清晰
- 符合单一职责原则
- 便于团队协作

