# Framework 模块命名重构方案

## 当前问题分析

### 1. 模块命名不统一
- `spring-aop` - 使用 `spring-` 前缀
- `spring-aspects` - 使用 `spring-` 前缀  
- `ioc-core` - 使用 `ioc-` 前缀
- `annotations` - 没有前缀
- `ioc-scanner` - 使用 `ioc-` 前缀（空目录）
- `ioc-lifecycle` - 使用 `ioc-` 前缀（空目录）

### 2. 包名命名不统一
- `annotations` 模块：`com.dtc.annotations.*` ✅
- `spring-aop` 模块：`com.dtc.spring.aop.*` ❌ 使用 `spring` 命名空间
- `spring-aspects` 模块：`com.dtc.spring.aspects.*` ❌ 使用 `spring` 命名空间
- `ioc-core` 模块：`com.dtc.ioc.core.*` ❌ 使用 `ioc` 命名空间

### 3. 问题影响
- **命名混乱**：`spring-` 前缀容易让人误以为是 Spring 框架的代码
- **命名空间不一致**：混用了 `spring`、`ioc`、`annotations` 等不同的命名空间
- **可维护性差**：命名不统一，难以快速定位和理解代码结构

## 统一命名方案

### 方案：统一使用 `com.dtc.framework.*` 命名空间

#### 新的模块结构

```
framework/
├── annotations/          # 注解模块（已统一）
│   └── com.dtc.annotations.*
├── aop/                  # AOP 核心模块（重命名自 spring-aop）
│   └── com.dtc.framework.aop.*
├── aop-aspects/          # AOP 切面支持（重命名自 spring-aspects）
│   └── com.dtc.framework.aop.aspects.*
└── ioc/                  # IoC 核心模块（重命名自 ioc-core，如果保留）
    └── com.dtc.framework.ioc.*
```

#### 包名迁移对照表

| 旧包名 | 新包名 | 说明 |
|--------|--------|------|
| `com.dtc.spring.aop.*` | `com.dtc.framework.aop.*` | AOP 核心接口和类 |
| `com.dtc.spring.aspects.*` | `com.dtc.framework.aop.aspects.*` | AOP 切面接口 |
| `com.dtc.ioc.core.*` | `com.dtc.framework.ioc.*` | IoC 核心（如果保留） |

#### 模块重命名对照表

| 旧模块名 | 新模块名 | 说明 |
|---------|---------|------|
| `spring-aop` | `aop` | 简化命名，移除 `spring-` 前缀 |
| `spring-aspects` | `aop-aspects` | 明确是 AOP 的切面支持 |
| `ioc-core` | `ioc` | 简化命名（如果保留） |

## 实施步骤

### 阶段1：重命名模块
1. 重命名 `spring-aop` → `aop`
2. 重命名 `spring-aspects` → `aop-aspects`
3. 更新 `framework/pom.xml` 中的模块引用

### 阶段2：迁移包名
1. 迁移 `com.dtc.spring.aop.*` → `com.dtc.framework.aop.*`
2. 迁移 `com.dtc.spring.aspects.*` → `com.dtc.framework.aop.aspects.*`
3. 更新所有导入语句

### 阶段3：更新依赖
1. 更新所有模块的 `pom.xml` 依赖
2. 更新所有使用这些类的代码

### 阶段4：清理
1. 删除空目录 `ioc-scanner` 和 `ioc-lifecycle`（如果为空）
2. 检查 `ioc-core` 是否还需要保留

## 优势

1. **统一命名空间**：所有框架代码都在 `com.dtc.framework.*` 下
2. **清晰的功能划分**：按功能分类，易于理解
3. **避免混淆**：移除 `spring-` 前缀，避免与 Spring 框架混淆
4. **易于扩展**：新增功能时，命名规范清晰

## 注意事项

1. **ioc-core 模块**：根据注释，该模块已废弃，统一使用 Google Guice。如果确实不需要，可以考虑删除。
2. **向后兼容**：由于是新框架，可以直接重命名，不需要保留旧名称。
3. **测试验证**：重命名后需要全面测试，确保功能正常。

