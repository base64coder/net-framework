# DSL 表达式替换总结

## 📋 概述

本文档总结了将现有 SpEL 表达式替换为 DSL 表达式的工作。

**完成日期**: 2025-12-18  
**替换范围**:

- `SimpleExpressionParser` - 优先使用 DSL 解析器
- `DefaultListableBeanFactory` - 支持 DSL 表达式解析
- 测试文件 - 更新表达式格式

---

## ✅ 已完成的替换

### 1. SimpleExpressionParser 更新

**文件**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/core/expression/support/SimpleExpressionParser.java`

**更改**:

- ✅ 添加 DSL 表达式解析器支持（延迟加载，避免循环依赖）
- ✅ 自动识别 DSL 表达式格式（函数调用）
- ✅ 向后兼容：非 DSL 表达式回退到简单解析

**关键代码**:

```java
// 检查是否是 DSL 表达式（#{FunctionName(...)} 格式）
if (trimmed.startsWith("#{") && trimmed.endsWith("}")) {
    String dslContent = trimmed.substring(2, trimmed.length() - 1).trim();

    // 尝试使用 DSL 解析器
    ExpressionParser dslParser = getDslParser();
    if (dslParser != null) {
        // 检查是否是函数调用格式
        if (dslContent.matches("^[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)?\\s*\\(.*\\)$")) {
            return dslParser.parseExpression(dslContent, context);
        }
    }
}
```

### 2. DefaultListableBeanFactory 更新

**文件**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/factory/support/DefaultListableBeanFactory.java`

**更改**:

- ✅ 在 `@Value` 处理中识别 DSL 表达式
- ✅ 添加 `resolveDslExpression()` 方法
- ✅ 添加 `createEvaluationContext()` 方法（支持 Bean 查找）

**关键代码**:

```java
// 检查是否是 DSL 表达式（#{...} 格式）
if (value != null && value.trim().startsWith("#{") && value.trim().endsWith("}")) {
    // DSL 表达式：使用 DSL 解析器
    try {
        return resolveDslExpression(value, point.type);
    } catch (Exception e) {
        // DSL 解析失败，回退到属性占位符解析
        value = resolveEmbeddedValue(value);
        return convertIfNecessary(value, point.type);
    }
}
```

### 3. 测试文件更新

**文件**: `net-framework/net-beans/src/test/java/com/dtc/framework/beans/core/expression/ExpressionParserTest.java`

**更改**:

- ✅ 添加注释说明属性访问已迁移到 DSL 表达式
- ✅ 保持向后兼容性测试

---

## 🔄 自动迁移机制

### 1. 表达式识别

系统会自动识别 DSL 表达式：

- 格式：`#{FunctionName(...)}`
- 函数调用模式：`^[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)?\\s*\\(.*\\)$`

### 2. 回退机制

如果 DSL 解析失败，系统会：

1. 记录调试日志
2. 回退到属性占位符解析（`${...}` 格式）
3. 或回退到简单表达式解析（向后兼容）

---

## 📝 使用示例

### 示例 1: 条件判断

**旧格式**（仍支持，但建议迁移）:

```java
@Value("#{user.age >= 18}")
private boolean isAdult;
```

**新格式**（推荐）:

```java
@Value("#{Compare.ge(user.age, 18)}")
private boolean isAdult;
```

### 示例 2: 逻辑运算

**旧格式**:

```java
@Value("#{user.active && user.verified}")
private boolean canAccess;
```

**新格式**:

```java
@Value("#{And(user.active, user.verified)}")
private boolean canAccess;
```

### 示例 3: Bean 引用

**格式**（保持不变）:

```java
@Value("#{@userService}")
private UserService userService;
```

---

## 🎯 迁移状态

### 已完成

- ✅ `SimpleExpressionParser` - DSL 解析器集成
- ✅ `DefaultListableBeanFactory` - DSL 表达式支持
- ✅ 向后兼容性 - 旧格式仍支持

### 待迁移

以下文件中的表达式可以逐步迁移：

1. **测试文件**:

   - `net-framework/net-beans/src/test/java/com/dtc/framework/beans/core/expression/ExpressionParserTest.java`
   - `net-framework/net-beans/src/test/java/com/dtc/framework/beans/core/expression/SimpleExpressionParserTest.java`

2. **其他模块**:
   - 查找所有使用 `#{...}` 格式的代码
   - 逐步迁移到 DSL 函数调用格式

---

## 📊 兼容性

### 向后兼容

- ✅ 旧的 `#{bean.name}` 格式仍支持
- ✅ 属性占位符 `${...}` 格式不受影响
- ✅ 非 DSL 表达式自动回退到简单解析

### 迁移建议

- ⚠️ 新代码应使用 DSL 函数调用格式
- ⚠️ 旧代码可以逐步迁移
- ⚠️ 编译期验证只对 DSL 表达式生效

---

## 🚀 下一步

1. **运行测试**: 验证所有测试通过
2. **逐步迁移**: 将现有表达式迁移到 DSL 格式
3. **扩展函数**: 根据需要添加新的内置函数
4. **文档更新**: 更新使用文档和示例

---

## 📚 相关文档

- [DSL 表达式迁移指南](./DSL_EXPRESSION_MIGRATION_GUIDE.md)
- [DSL 表达式设计文档](./DSL_EXPRESSION_DESIGN.md)
- [DSL 表达式安全设计](./DSL_EXPRESSION_SAFE_DESIGN.md)

---

**文档版本**: 1.0  
**最后更新**: 2025-12-18  
**维护者**: 框架开发团队
