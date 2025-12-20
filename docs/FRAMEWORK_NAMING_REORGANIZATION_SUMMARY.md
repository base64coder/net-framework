# Framework 模块命名重构总结

## 重构完成时间
2024年（当前日期）

## 重构目标
统一 framework 模块下的命名规范，消除命名混乱，提高代码可维护性。

## 重构内容

### 1. 模块重命名

| 旧模块名 | 新模块名 | 说明 |
|---------|---------|------|
| `spring-aop` | `aop` | 移除 `spring-` 前缀，避免与 Spring 框架混淆 |
| `spring-aspects` | `aop-aspects` | 明确是 AOP 的切面支持模块 |

### 2. 包名迁移

| 旧包名 | 新包名 | 说明 |
|--------|--------|------|
| `com.dtc.spring.aop.*` | `com.dtc.framework.aop.*` | 统一使用 `framework` 命名空间 |
| `com.dtc.spring.aspects.*` | `com.dtc.framework.aop.aspects.*` | 统一使用 `framework` 命名空间 |

### 3. 目录清理

- ✅ 删除 `framework/spring-aop/` 目录
- ✅ 删除 `framework/spring-aspects/` 目录
- ✅ 删除空目录 `framework/ioc-scanner/`
- ✅ 删除空目录 `framework/ioc-lifecycle/`

### 4. 文件更新

#### Maven 配置
- ✅ 更新 `framework/pom.xml`：添加新模块，注释旧模块
- ✅ 更新根 `pom.xml`：更新依赖管理和版本属性
  - `spring-aop.version` → `aop.version`
  - `spring-aspects.version` → `aop-aspects.version`
  - 更新 `<dependencyManagement>` 中的依赖声明

#### 源代码文件
- ✅ 创建 `framework/aop/` 模块，包含所有 AOP 核心接口和类
- ✅ 创建 `framework/aop-aspects/` 模块，包含切面支持接口
- ✅ 所有类已迁移到新的包名

## 新的模块结构

```
framework/
├── annotations/          # 注解模块
│   └── com.dtc.annotations.*
├── aop/                  # AOP 核心模块（新）
│   └── com.dtc.framework.aop.*
├── aop-aspects/          # AOP 切面支持（新）
│   └── com.dtc.framework.aop.aspects.*
└── ioc-core/             # IoC 核心（已废弃，保留用于参考）
    └── com.dtc.ioc.core.*
```

## 命名规范

### 模块命名
- 使用简洁的功能名称，不使用框架前缀（如 `spring-`）
- 使用连字符分隔多个单词（如 `aop-aspects`）

### 包名命名
- 统一使用 `com.dtc.framework.*` 作为框架代码的命名空间
- 按功能分类：
  - `com.dtc.framework.aop.*` - AOP 核心
  - `com.dtc.framework.aop.aspects.*` - AOP 切面支持
  - `com.dtc.framework.aop.intercept.*` - AOP 拦截器
  - `com.dtc.framework.aop.support.*` - AOP 支持类

## 优势

1. **统一命名空间**：所有框架代码都在 `com.dtc.framework.*` 下，易于识别
2. **清晰的功能划分**：按功能分类，易于理解
3. **避免混淆**：移除 `spring-` 前缀，避免与 Spring 框架混淆
4. **易于扩展**：新增功能时，命名规范清晰

## 注意事项

1. **ioc-core 模块**：根据注释，该模块已废弃，统一使用 Google Guice。目前保留用于参考，未来可以考虑删除。
2. **向后兼容**：由于是新框架，可以直接重命名，不需要保留旧名称。
3. **测试验证**：重构后需要全面测试，确保功能正常。

## 后续工作

1. ✅ 检查是否有代码使用了旧的包名，需要更新导入语句
2. ✅ 验证 Maven 构建是否正常
3. ⏳ 运行测试确保功能正常
4. ⏳ 更新相关文档

## 迁移指南

如果项目中有代码使用了旧的包名，需要按以下方式更新：

### 导入语句更新

```java
// 旧导入
import com.dtc.spring.aop.Advisor;
import com.dtc.spring.aspects.JoinPoint;

// 新导入
import com.dtc.framework.aop.Advisor;
import com.dtc.framework.aop.aspects.JoinPoint;
```

### Maven 依赖更新

```xml
<!-- 旧依赖 -->
<dependency>
    <groupId>com.dtc</groupId>
    <artifactId>spring-aop</artifactId>
</dependency>

<!-- 新依赖 -->
<dependency>
    <groupId>com.dtc</groupId>
    <artifactId>aop</artifactId>
</dependency>
```

