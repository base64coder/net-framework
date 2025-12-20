# DSL 表达式引擎实现总结

## 📋 概述

本文档总结了基于 ANTLR 的受限 DSL 表达式引擎的实现工作。该引擎实现了"可建模、可校验、可生成"的设计目标，支持编译期验证和代码生成。

**实现日期**: 2025-12-18  
**实现范围**: 完整的 DSL 表达式引擎，从语法定义到代码生成

---

## ✅ 已完成的实现

### 1. ANTLR Grammar 定义

**文件**: `net-framework/net-expression/src/main/antlr4/com/dtc/framework/expression/dsl/DslExpression.g4`

**功能**:

- 定义完整的 DSL 语法规则
- 支持运算符优先级
- 支持嵌套表达式
- 支持字面量、变量、函数、方法调用等

**支持的语法**:

- 字面量: 字符串、数字、布尔值、null
- 变量引用: `#{user}`, `#{@beanName}`
- 属性访问: `#{user.name}`
- 方法调用: `#{user.getName()}`
- 函数调用: `#{max(a, b)}`
- 运算符: `+`, `-`, `*`, `/`, `%`, `>`, `<`, `==`, `!=`, `&&`, `||`
- 三元表达式: `#{condition ? trueValue : falseValue}`

### 2. 编译期验证器

**文件**:

- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/validation/ExpressionValidator.java`
- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/validation/AntlrExpressionValidator.java`
- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/validation/ValidationVisitor.java`
- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/validation/ValidationContext.java`
- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/validation/ValidationContextBuilder.java`

**功能**:

- **语法验证**: 使用 ANTLR 解析器验证语法
- **变量验证**: 检查变量是否存在
- **类型验证**: 检查类型是否匹配
- **函数验证**: 检查函数是否注册
- **永远为 false 的条件检测**: 检测常量表达式
- **禁用特性检查**: 检查是否使用了被禁用的能力

**验证错误类型**:

- `UNKNOWN_VARIABLE`: 变量不存在
- `TYPE_MISMATCH`: 类型不匹配
- `UNKNOWN_FUNCTION`: 函数未注册
- `INVALID_RETURN_TYPE`: 返回值类型不可用
- `ALWAYS_FALSE_CONDITION`: 永远为 false 的条件
- `DISABLED_FEATURE`: 使用了被禁用的能力
- `SYNTAX_ERROR`: 语法错误

### 3. 代码生成器

**文件**:

- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/codegen/ExpressionCodeGenerator.java`
- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/codegen/JavaCodeGenerator.java`
- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/codegen/CodeGenerationVisitor.java`

**功能**:

- **AST 遍历**: 使用 ANTLR Visitor 模式遍历语法树
- **Java 代码生成**: 将 AST 转换为 Java 源代码
- **辅助方法生成**: 生成属性访问、方法调用等辅助方法

**生成的代码特点**:

- 零解析成本（编译期已解析）
- JIT 友好（直接 Java 代码）
- AOT 友好（无反射，可进一步优化）
- 行为可预测（编译期已验证）

### 4. 注解处理器

**文件**: `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/processor/DslExpressionProcessor.java`

**功能**:

- 扫描所有 `@Value` 注解（只处理 DSL 表达式）
- 解析和验证 DSL 表达式
- 生成表达式评估类
- 编译期类型检查

**处理流程**:

1. 扫描 `@Value` 注解（只处理 DSL 表达式，即 #{...} 格式）
2. 构建验证上下文（包含 Bean 定义、函数注册等）
3. 验证表达式
4. 生成表达式类
5. 编译生成的类

### 5. IOC 集成

**文件**: `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/integration/DslValueAnnotationProcessor.java`

**功能**:

- 在 Bean 初始化后处理 `@Value` 注解中的 DSL 表达式
- 加载编译期生成的表达式类
- 评估表达式并注入值

### 6. 注解定义

**文件**: `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/annotation/DslValue.java`

**功能**:

- 定义 `@Value` 注解
- 支持宽松模式（验证失败时继续运行）

---

## 📊 架构设计

### 1. 模块结构

```
net-expression/
├── src/main/antlr4/
│   └── DslExpression.g4          # ANTLR 语法定义
├── src/main/java/
│   ├── annotation/
│   │   └── DslValue.java         # 注解定义
│   ├── codegen/
│   │   ├── ExpressionCodeGenerator.java
│   │   ├── JavaCodeGenerator.java
│   │   └── CodeGenerationVisitor.java
│   ├── integration/
│   │   └── DslValueAnnotationProcessor.java
│   ├── processor/
│   │   └── DslExpressionProcessor.java
│   ├── support/
│   │   └── SimpleEvaluationContext.java
│   ├── validation/
│   │   ├── ExpressionValidator.java
│   │   ├── ValidationContext.java
│   │   ├── AntlrExpressionValidator.java
│   │   ├── ValidationVisitor.java
│   │   └── ValidationContextBuilder.java
│   ├── DslExpression.java
│   └── DslExpressionParser.java
└── pom.xml
```

### 2. 工作流程

```
开发阶段
  ↓
@Value("#{GetProperty(user, 'name')}")  // 需要添加 GetProperty 函数
  ↓
编译期处理
  ├── ANTLR 解析 → ParseTree
  ├── 验证器验证 → ValidationResult
  ├── 代码生成器 → Java 源代码
  └── 编译生成类 → UserService_userName$DslExpression.class
  ↓
运行期
  └── 直接调用生成的类（零解析成本）
```

---

## 🎯 关键特性

### 1. 编译期验证

- ✅ **变量验证**: 检查变量是否存在
- ✅ **类型验证**: 检查类型是否匹配
- ✅ **函数验证**: 检查函数是否注册
- ✅ **条件检测**: 检测永远为 false 的条件
- ✅ **特性检查**: 检查是否使用了被禁用的能力

### 2. 代码生成

- ✅ **零解析成本**: 编译期已解析，运行时直接执行
- ✅ **JIT 友好**: 直接 Java 代码，JIT 可以完全优化
- ✅ **AOT 友好**: 无反射（可进一步优化为直接字段访问）
- ✅ **行为可预测**: 编译期已验证，运行时行为确定

### 3. IOC 集成

- ✅ **@Value 注解**: 支持字段和方法参数注入（DSL 表达式格式）
- ✅ **Bean 引用**: 支持 `#{@beanName}` 格式
- ✅ **配置集成**: 支持与 `@Value` 注解配合使用

---

## 📝 使用示例

### 1. 基本使用

```java
@Component
public class UserService {

    // Bean 引用
    @Value("#{@userRepository}")
    private UserRepository userRepository;

    // Bean 引用（直接注入 User Bean）
    @Value("#{@user}")
    private User user;

    // 方法参数注入（需要方法拦截器支持）
    public void processUser(@Value("#{@user}") User user) {
        // ...
    }
}
```

### 2. 复杂表达式

```java
@Component
public class BusinessService {

    // 条件表达式
    @Value("#{If(Compare.ge(user.age, 18), 'adult', 'minor')}")
    private String userCategory;

    // 函数调用
    @Value("#{Max(user.score, 100)}")
    private int maxScore;

    // 组合表达式
    @Value("#{And(user.active, user.verified)}")
    private boolean canAccess;
}
```

### 3. 配置集成

```java
@Component
public class ConfigService {

    // 配置属性 + 默认值
    @Value("${app.port:8080}")
    private int port;

    // 配置属性 + DSL 表达式
    @Value("#{If(Compare.eq(${app.env}, 'prod'), 'production', 'development')}")
    private String environment;
}
```

---

## 🔧 技术实现

### 1. ANTLR 集成

- 使用 ANTLR 4.13.2
- 定义完整的语法规则
- 生成解析器和访问器

### 2. 编译期处理

- 使用 Java Annotation Processor API
- 在编译期扫描和处理注解
- 生成 Java 源代码

### 3. 代码生成

- 使用 ANTLR Visitor 模式遍历 AST
- 生成优化的 Java 代码
- 支持类型推断和验证

---

## 📚 相关文件

### 新增文件

1. **ANTLR Grammar**

   - `net-framework/net-expression/src/main/antlr4/com/dtc/framework/expression/dsl/DslExpression.g4`

2. **核心接口和类**

   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/DslExpression.java`
   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/DslExpressionParser.java`

3. **注解**

   - 使用 `@Value` 注解（在 `net-annotations` 模块中定义）

4. **验证器** (5 个文件)

   - `ExpressionValidator.java`
   - `ValidationContext.java`
   - `AntlrExpressionValidator.java`
   - `ValidationVisitor.java`
   - `ValidationContextBuilder.java`

5. **代码生成器** (3 个文件)

   - `ExpressionCodeGenerator.java`
   - `JavaCodeGenerator.java`
   - `CodeGenerationVisitor.java`

6. **处理器和集成** (2 个文件)

   - `DslExpressionProcessor.java`
   - `DslValueAnnotationProcessor.java`

7. **支持类**

   - `SimpleEvaluationContext.java`

8. **构建配置**

   - `net-framework/net-expression/pom.xml`

9. **文档**
   - `docs/DSL_EXPRESSION_DESIGN.md`
   - `docs/DSL_EXPRESSION_IMPLEMENTATION_SUMMARY.md`

---

## 🚀 后续优化

### 1. 性能优化

- **直接字段访问**: 将反射访问优化为直接字段访问（需要编译期信息）
- **方法内联**: 对于简单表达式，直接内联到调用处
- **常量折叠**: 编译期计算常量表达式

### 2. 功能增强

- **集合操作**: 支持 `list[0]`、`map['key']` 等操作
- **类型转换**: 自动类型转换和验证
- **自定义函数**: 支持注册自定义函数
- **Bean 工厂集成**: 完善 Bean 引用支持

### 3. IDE 支持

- **语法高亮**: IDE 插件支持 DSL 语法高亮
- **自动补全**: 变量、函数自动补全
- **错误提示**: 实时错误提示

---

**文档版本**: 1.0  
**最后更新**: 2025-12-18  
**维护者**: 框架开发团队
