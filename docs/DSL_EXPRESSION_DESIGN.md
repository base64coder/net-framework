# DSL 表达式引擎设计文档

## 📋 概述

本文档描述了基于 ANTLR 的受限 DSL 表达式引擎的设计和实现。该引擎支持编译期验证和代码生成，实现"零解析成本、JIT 友好、AOT 友好"的目标。

**设计日期**: 2025-12-18  
**设计目标**: 实现类似 Micronaut / Quarkus 的 AOT 编译能力

---

## 🎯 设计目标

### 1. 编译期验证

- ✅ 变量是否存在
- ✅ 变量类型是否匹配
- ✅ 函数是否注册
- ✅ 返回值是否可用于当前上下文
- ✅ 是否存在永远为 false 的条件
- ✅ 是否使用了被禁用的能力

### 2. 运行期优势

- ✅ **零解析成本**: 编译期已解析，运行时直接执行
- ✅ **JIT 友好**: 直接 Java 代码，JIT 可以完全优化
- ✅ **AOT 友好**: 无反射，Native Image 完全支持
- ✅ **行为可预测**: 编译期已验证，运行时行为确定
- ✅ **IDE / Debug 友好**: 生成的代码可以调试

---

## 🏗️ 架构设计

### 1. 核心组件

```
DSL 表达式引擎
├── ANTLR Grammar (DslExpression.g4)
│   └── 定义 DSL 语法规则
├── 编译期处理器 (DslExpressionProcessor)
│   ├── 解析表达式
│   ├── 验证表达式
│   └── 生成 Java 代码
├── 验证器 (ExpressionValidator)
│   ├── 语法验证
│   ├── 类型验证
│   ├── 变量验证
│   └── 函数验证
└── 代码生成器 (ExpressionCodeGenerator)
    ├── AST 遍历
    └── Java 代码生成
```

### 2. 工作流程

```
1. 开发阶段（仅写声明式 DSL，不写解析/反射逻辑）
   @Value("#{If(Compare.ge(age, 18), 'adult', 'minor')}")
   private String userCategory;

2. 编译期
   ├── ANTLR 解析表达式 → ParseTree（仅函数调用树）
   ├── 验证器验证 → ValidationResult（变量/类型/函数/恒假）
   ├── 代码生成器生成 → Java 源代码（调用 BuiltinFunctions）
   └── 编译生成的类 → BusinessService_userCategory$DslExpression.class

3. 运行期
   └── 直接调用生成的类 → 零解析成本、无反射
```

---

## 📝 DSL 语法

### 1. 支持的表达式类型

#### 1.1 字面量

```java
"hello"           // 字符串
123               // 数字
true              // 布尔值
null              // 空值
```

#### 1.2 变量引用

```java
#{user}           // 普通变量
#{@userService}   // Bean 引用
```

#### 1.3 函数调用（唯一支持的表达式类型）

```java
#{And(a, b)}                    // 逻辑运算
#{Compare.ge(a, 10)}            // 比较运算
#{If(Compare.gt(a, 0), 'positive', 'negative')}  // 条件表达式
#{Max(a, b)}                    // 数学函数
#{NotEmpty(list)}                // 集合判断
```

**注意**:

- ❌ 属性访问（`#{user.name}`）已禁止
- ❌ 方法调用（`#{user.getName()}`）已禁止
- ❌ 直接运算符（`#{a + b}`）已禁止
- ✅ 所有操作必须通过函数调用实现

---

## 🔍 编译期验证

### 1. 验证类型

#### 1.1 变量验证

```java
// ✅ 通过：变量存在（变量引用仅支持简单标识符或 Bean 引用）
#{user}
#{@userService}

// ✅ 通过：函数参数中引用的变量在上下文中存在
#{And(Exists(user), Compare.ge(age, 18))}

// ❌ 失败：变量不存在
#{UnknownVar}
// 编译错误: Variable 'UnknownVar' not found
```

#### 1.2 类型验证

```java
// ✅ 通过：类型匹配（函数返回值与注入类型一致）
@Value("#{If(Compare.ge(age, 18), 'adult', 'minor')}")
private String userCategory;

// ✅ 通过：配置属性通过 GetProperty(key) 获取
@Value("#{GetProperty('app.port', '8080')}")
private String port;

// ❌ 失败：类型不匹配
@Value("#{Compare.ge(age, 18)}")  // 返回 Boolean
private Integer value;
// 编译错误: Type mismatch: expected Integer, got Boolean
```

#### 1.3 函数验证

```java
// ✅ 通过：函数已注册
#{Compare.ge(a, b)}
#{And(Exists(user), true)}

// ❌ 失败：函数未注册
#{UnknownFunc(a, b)}
// 编译错误: Function 'UnknownFunc' not registered
```

#### 1.4 永远为 false 的条件检测

```java
// ❌ 检测到永远为 false 的条件（需通过函数调用表达）
#{And(Compare.gt(1, 2), Exists(user))}
// 编译警告: Condition 'Compare.gt(1, 2)' is always false
```

---

## 💻 代码生成

### 1. 生成的代码示例

DSL **仅支持函数调用**，禁止属性访问（`user.name`）和方法调用。以下示例为合法函数式表达式。

#### 输入

```java
@Value("#{If(Compare.ge(age, 18), 'adult', 'minor')}")
private String userCategory;
```

#### 生成的代码

```java
package com.example;

import com.dtc.framework.expression.dsl.DslExpression;
import com.dtc.framework.beans.core.expression.EvaluationContext;

public class BusinessService_userCategory$DslExpression implements DslExpression {

    private static final String EXPRESSION_STRING = "#{If(Compare.ge(age, 18), 'adult', 'minor')}";

    @Override
    public String getExpressionString() {
        return EXPRESSION_STRING;
    }

    @Override
    public Object evaluate(EvaluationContext context) {
        if (context == null) {
            throw new IllegalArgumentException("EvaluationContext cannot be null");
        }
        // 编译期生成的代码（零解析成本，仅调用已注册函数）
        return com.dtc.framework.expression.dsl.functions.BuiltinFunctions.IF.apply(context,
            new Object[] {
                com.dtc.framework.expression.dsl.functions.BuiltinFunctions.Compare.GE.apply(context, new Object[]{ getVariable("age", context), 18 }),
                "adult",
                "minor"
            });
    }

    private Object getVariable(String name, EvaluationContext context) {
        Object value = context.lookupVariable(name);
        if (value == null) {
            throw new IllegalArgumentException("Variable '" + name + "' not found");
        }
        return value;
    }
}
```

### 2. 性能优势

- **零解析成本**: 表达式在编译期已解析，运行时直接执行生成的 Java 代码（调用 `BuiltinFunctions` 等）
- **JIT 友好**: 生成的代码是标准 Java 代码，JIT 可以完全优化
- **AOT 友好**: 仅调用已注册函数，无运行时解析与反射，Native Image 完全支持

---

## 🔌 IOC 集成

### 1. @Value 注解

```java
@Component
public class UserService {

    @Value("#{@userRepository}")
    private UserRepository userRepository;

    @Value("${app.maxUsers:100}")
    private int maxUsers;

    public void processUser(@Value("#{@user}") User user) {
        // ...
    }
}
```

### 2. 处理流程

```
1. Bean 初始化前
   └── DslValueAnnotationProcessor 处理 @Value

2. 字段注入
   ├── 加载编译期生成的表达式类
   ├── 创建评估上下文（包含 BeanFactory、Environment 等）
   ├── 评估表达式
   └── 注入值

3. 方法参数注入
   └── 在方法调用时处理（需要方法拦截器支持）
```

---

## 📊 与 Spring SpEL 对比

| 特性         | Spring SpEL       | 当前 DSL                    |
| ------------ | ----------------- | --------------------------- |
| **解析时机** | 运行时解析        | 编译期解析                  |
| **验证时机** | 运行时验证        | 编译期验证                  |
| **代码生成** | ❌ 无             | ✅ 生成 Java 代码           |
| **性能**     | ⚠️ 运行时解析开销 | ✅ 零解析成本               |
| **AOT 支持** | ⚠️ 部分支持       | ✅ 完全支持                 |
| **类型安全** | ⚠️ 运行时检查     | ✅ 编译期检查               |
| **IDE 支持** | ⚠️ 有限           | ✅ 完整（可调试生成的代码） |

---

## 🚀 使用示例

### 1. 基本使用

```java
@Component
public class MyService {

    // Bean 引用
    @Value("#{@userService}")
    private UserService userService;

    // Bean 引用
    @Value("#{@user}")
    private User user;

    // 注意：方法调用和属性访问已禁止，需要使用函数或 Bean 引用
    public void processUser(@Value("#{@user}") User user) {
        // ...
    }
}
```

### 2. 复杂表达式

所有操作必须通过**函数调用**完成，禁止 `user.age`、`user.getName()` 等属性/方法访问。

```java
@Component
public class BusinessService {

    // 条件表达式（变量 age 由上下文提供）
    @Value("#{If(Compare.ge(age, 18), 'adult', 'minor')}")
    private String userCategory;

    // 函数调用（变量 score 由上下文提供）
    @Value("#{Max(score, 100)}")
    private int maxScore;

    // 组合表达式（Exists/And 等均为已注册函数）
    @Value("#{And(Exists(user), Compare.ge(age, 18))}")
    private boolean canAccess;
}
```

### 3. 配置集成

```java
@Component
public class ConfigService {

    // 配置属性 + 默认值（${...} 为占位符，非 DSL）
    @Value("${app.port:8080}")
    private int port;

    // DSL 中通过 GetProperty 获取配置（key 为字符串字面量）
    @Value("#{GetProperty('app.env', 'dev')}")
    private String envKey;

    // 条件表达式：变量 env 需由上下文或占位符注入
    @Value("#{If(Compare.eq(env, 'prod'), 'production', 'development')}")
    private String environment;
}
```

---

## 🔧 实现细节

### 1. ANTLR Grammar

**文件**: `DslExpression.g4`

- 定义完整的语法规则
- 支持运算符优先级
- 支持嵌套表达式

### 2. 验证器

**文件**: `AntlrExpressionValidator.java`

- 使用 ANTLR Visitor 模式遍历 AST
- 执行各种验证检查
- 推断表达式类型

### 3. 代码生成器

**文件**: `JavaCodeGenerator.java`

- 使用 ANTLR Visitor 模式遍历 AST
- 生成 Java 源代码
- 生成辅助方法

### 4. 注解处理器

**文件**: `DslExpressionProcessor.java`

- 扫描 @Value 注解
- 调用验证器和代码生成器
- 生成表达式类

---

## 📚 相关文件

### 新增文件

1. **ANTLR Grammar**

   - `net-framework/net-expression/src/main/antlr4/com/dtc/framework/expression/dsl/DslExpression.g4`

2. **核心接口**

   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/DslExpression.java`
   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/DslExpressionParser.java`

3. **注解**

   - 使用 `@Value` 注解（在 `net-annotations` 模块中定义）

4. **验证器**

   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/validation/ExpressionValidator.java`
   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/validation/ValidationContext.java`
   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/validation/AntlrExpressionValidator.java`
   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/validation/ValidationVisitor.java`
   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/validation/ValidationContextBuilder.java`

5. **代码生成器**

   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/codegen/ExpressionCodeGenerator.java`
   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/codegen/JavaCodeGenerator.java`
   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/codegen/CodeGenerationVisitor.java`

6. **处理器**

   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/processor/DslExpressionProcessor.java`
   - `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/integration/DslValueAnnotationProcessor.java`

7. **构建配置**
   - `net-framework/net-expression/pom.xml`

---

## 🎯 后续优化

### 1. 性能优化

- **直接字段访问**: 将反射访问优化为直接字段访问（需要编译期信息）
- **方法内联**: 对于简单表达式，直接内联到调用处
- **常量折叠**: 编译期计算常量表达式

### 2. 功能增强

- **集合操作**: 支持 `list[0]`、`map['key']` 等操作
- **类型转换**: 自动类型转换和验证
- **自定义函数**: 支持注册自定义函数

### 3. IDE 支持

- **语法高亮**: IDE 插件支持 DSL 语法高亮
- **自动补全**: 变量、函数自动补全
- **错误提示**: 实时错误提示

---

## 📐 采用 DSL 方式的设计与最佳实践

本节在「DSL 方式」下统一说明：何谓 DSL 方式、与编译期/AOT 的对应关系，以及本引擎应遵循的最佳实践（与 [编译期 Bean 生成](COMPILE_TIME_BEAN_GENERATION.md) 等编译期方案同源）。

### 1. 何谓「DSL 方式」

在本引擎中，**DSL 方式**指：

- **声明式**：开发者只写 `@Value("#{...}")` 和表达式文本，不写解析、反射或运行时求值逻辑；行为由引擎在编译期和运行时按约定完成。
- **仅函数调用**：表达式顶层及参数只能是字面量、变量引用、或**已注册函数调用**；禁止属性链、方法调用、自由运算符，从而形成封闭、可枚举的「表达式面」。
- **编译期闭环**：解析、验证、代码生成均在编译期完成；运行时仅加载生成类并调用其 `evaluate(context)`，无字符串解析、无反射、无动态脚本。
- **可观测**：生成类名、包与源码可读可调，便于 IDE 与 AOT/Native Image 友好。

与 Spring SpEL 等「运行时解析字符串」的方式相对：本 DSL 是**编译期定型的领域表达式子语言**，而非通用脚本。

### 2. 最佳实践总览

| 实践 | 说明 | 在本 DSL 中的体现 |
|------|------|-------------------|
| **仅处理显式标注** | 只处理显式参与 DSL 的入口，避免隐式、全局解析 | 只处理带 `@Value("#{...}")` 的字段/参数；`${...}` 占位符不进入 DSL 解析 |
| **封闭语法面** | 语法与能力可枚举，便于验证与安全 | 顶层仅 `functionCall`；参数仅 literal / variableReference / functionCall；禁止属性、方法、运算符 |
| **函数白名单** | 可用能力由「已注册函数」决定，无任意调用 | 仅可使用 `BuiltinFunctions` 中注册的函数（如 Compare.ge、If、And、GetProperty）；未注册即编译错误 |
| **变量与类型在编译期可验证** | 变量存在性、类型、返回值与注入点一致在编译期检查 | ValidationContext 提供变量/类型信息；验证器检查变量存在、函数签名、返回值与字段类型匹配、恒假条件 |
| **生成代码可读可调** | 生成 Java 源码与类名稳定，便于调试与 AOT | 生成类实现 `DslExpression`，名如 `Xxx_fieldName$DslExpression`；evaluate 内为对 `BuiltinFunctions.xxx.apply(context, args)` 的直接调用 |
| **命名与发现约定** | 生成类命名、包与调用方式固定，便于工具与运行时加载 | 后缀 `$DslExpression`；与宿主类同包；运行时通过类名加载生成类并调用 `evaluate(context)` |
| **零反射** | 运行时不依赖反射解析或调用 | 不解析字符串；不反射调用方法；仅调用已生成的静态路径（BuiltinFunctions）与生成类的接口方法 |
| **支持增量/多 Round** | 编译期处理可增量、不重复生成 | 处理器只处理当前 Round 的 `@Value("#{...}")`；使用 `Filer` 按规范生成，避免重复生成同一类 |
| **与 IoC 边界清晰** | DSL 只负责「表达式求值」，不替代 IoC 职责 | 求值结果由 `DslValueAnnotationProcessor` 注入字段；上下文（变量、Bean、配置）由 IoC/Environment 提供 |

### 3. 与编译期 Bean 生成的对照

两者同属「声明式 + 编译期生成」路线，可对照理解：

| 维度 | 编译期 Bean 工厂（见 COMPILE_TIME_BEAN_GENERATION.md） | 本 DSL 表达式引擎 |
|------|--------------------------------------------------------|-------------------|
| **声明入口** | `@Singleton` / `@Inject` 构造器 | `@Value("#{...}")` |
| **生成物** | `Xxx__Factory`（实现 `GeneratedBeanFactory<T>`） | `Xxx_fieldName$DslExpression`（实现 `DslExpression`） |
| **运行时使用** | 容器调用 `factory.create(deps)` 创建 Bean | BeanPostProcessor 调用 `expr.evaluate(context)` 得到值并注入 |
| **能力边界** | 构造器参数类型、依赖顺序 | 函数白名单、变量/类型在验证上下文中可解析 |
| **零反射** | 实例化通过生成代码 `new Xxx(dep1, dep2)` | 求值通过生成代码调用 `BuiltinFunctions.xxx.apply(...)` |

扩展 DSL 功能（如新增函数、集合索引）时，应保持：**仅扩大函数与参数形式的白名单，不开放任意表达式或反射**，以维持「DSL 方式」与上述最佳实践。

### 4. 设计决策速查

- **为何禁止属性访问（user.name）？** 属性链需在运行时解析类型与成员，易引入反射与不可枚举的面；用函数（如后续可选的 `GetProperty(obj, 'name')`）可在编译期确定调用目标与类型。
- **为何禁止方法调用（user.getName()）？** 同上；方法白名单难以与 Java 类型系统在编译期完全对齐，且易扩大攻击面。
- **为何使用 ANTLR？** 语法清晰、错误位置准确、便于扩展规则（如新函数形式）；与手写解析器相比更易维护。
- **为何生成 Java 源码而非字节码？** 可读可调、与 JDK 版本解耦、便于审查；性能由 JIT 保证，与手写调用等价。

---

## 📐 实现与设计对照

以下为当前代码与本文档设计的一致性检查，便于后续维护与扩展。

| 设计项 | 文档约定 | 实现位置 | 状态 |
|--------|----------|----------|------|
| **语法仅函数调用** | 禁止属性访问、方法调用、直接运算符；expression → functionCall | `DslExpression.g4`：`expression : functionCall EOF`，argument 仅 literal / variableReference / functionCall | ✅ 一致 |
| **变量引用** | 支持 `#{user}`、`#{@beanName}` | grammar：`variableReference : IDENTIFIER \| '@' IDENTIFIER`；CodeGenerationVisitor 生成 getVariable / getBean | ✅ 一致 |
| **编译期处理器** | 扫描 @Value(#{...})，验证并生成类 | `DslExpressionProcessor`：只处理 `#{...}`，调用 AntlrExpressionValidator + JavaCodeGenerator | ✅ 一致 |
| **验证器** | 变量、类型、函数、恒假条件 | `AntlrExpressionValidator`、`ValidationVisitor`、`ValidationContextBuilder`；函数信息来自 BuiltinFunctions 注册 | ✅ 已实现 |
| **代码生成** | 生成实现 DslExpression 的类，evaluate 内调用函数 | `JavaCodeGenerator` + `CodeGenerationVisitor`：生成 BuiltinFunctions.xxx.apply(context, args) | ✅ 一致 |
| **内置函数** | And、Or、Compare.ge/gt/eq、If、Max、Exists、NotEmpty、GetProperty 等 | `BuiltinFunctions.java`：Compare.GE/GT/EQ/NE、If、And、Or、Exists、NotEmpty、GetProperty(config)、Max 等 | ✅ 已实现 |
| **GetProperty 语义** | 文档中为「配置键」取值 | BuiltinFunctions.GET_PROPERTY：GetProperty(key) / GetProperty(key, default)，从 EvaluationContext 解析配置 | ✅ 一致（非对象属性） |
| **生成类命名** | 与 Bean/字段关联的表达式类 | 处理器生成 `Xxx_fieldName$DslExpression`，后缀 `$DslExpression` | ✅ 一致 |
| **IoC 集成** | Bean 初始化前处理 @Value，加载生成类并注入 | `DslValueAnnotationProcessor`（BeanPostProcessor）在 net-expression 模块 | ✅ 已实现 |
| **后续优化** | 直接字段访问、常量折叠、自定义函数 | 当前未实现；文档「后续优化」已列 | ⚠️ 待做 |

**结论**：实现与「仅函数调用、编译期验证与代码生成」的设计一致；文档中的示例已统一为合法函数式写法，与 grammar 及 BuiltinFunctions 对齐。

---

**文档版本**: 1.2  
**最后更新**: 2025-12-18（新增「采用 DSL 方式的设计与最佳实践」、工作流程示例与编译期 Bean 对照）  
**维护者**: 框架开发团队
