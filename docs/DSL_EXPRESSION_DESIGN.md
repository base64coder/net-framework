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
1. 开发阶段
   @Value("#{user.name}")
   private String userName;

2. 编译期
   ├── ANTLR 解析表达式 → ParseTree
   ├── 验证器验证 → ValidationResult
   ├── 代码生成器生成 → Java 源代码
   └── 编译生成的类 → UserService_userName$DslExpression.class

3. 运行期
   └── 直接调用生成的类 → 零解析成本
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
// ✅ 通过：变量存在
#{user.name}

// ❌ 失败：变量不存在
#{unknown.name}
// 编译错误: Variable 'unknown' not found
```

#### 1.2 类型验证

```java
// ✅ 通过：类型匹配
@Value("#{GetProperty(user, 'age')}")  // 需要添加 GetProperty 函数
private Integer age;

// ❌ 失败：类型不匹配
@Value("#{GetProperty(user, 'name')}")  // 需要添加 GetProperty 函数
private Integer age;
// 编译错误: Type mismatch: expected Integer, got String
```

#### 1.3 函数验证

```java
// ✅ 通过：函数已注册
#{max(a, b)}

// ❌ 失败：函数未注册
#{unknownFunc(a, b)}
// 编译错误: Function 'unknownFunc' not registered
```

#### 1.4 永远为 false 的条件检测

```java
// ❌ 检测到永远为 false 的条件
#{1 > 2 && user.name}
// 编译警告: Condition '1 > 2' is always false
```

---

## 💻 代码生成

### 1. 生成的代码示例

#### 输入

```java
@Value("#{user.name}")
private String userName;
```

#### 生成的代码

```java
package com.example;

import com.dtc.framework.expression.dsl.DslExpression;
import com.dtc.framework.beans.core.expression.EvaluationContext;

public class UserService_userName$DslExpression implements DslExpression {

    private static final String EXPRESSION_STRING = "#{user.name}";

    @Override
    public String getExpressionString() {
        return EXPRESSION_STRING;
    }

    @Override
    public Object evaluate(EvaluationContext context) {
        if (context == null) {
            throw new IllegalArgumentException("EvaluationContext cannot be null");
        }
        // 编译期生成的代码（零解析成本）
        Object user = getVariable("user", context);
        return getProperty(user, "name");
    }

    // 辅助方法...
    private Object getVariable(String name, EvaluationContext context) {
        Object value = context.lookupVariable(name);
        if (value == null) {
            throw new IllegalArgumentException("Variable '" + name + "' not found");
        }
        return value;
    }

    private Object getProperty(Object obj, String propertyName) {
        // 使用反射访问属性（可以进一步优化为直接字段访问）
        // ...
    }
}
```

### 2. 性能优势

- **零解析成本**: 表达式在编译期已解析，运行时直接执行 Java 代码
- **JIT 友好**: 生成的代码是标准 Java 代码，JIT 可以完全优化
- **AOT 友好**: 无反射调用（可以进一步优化），Native Image 完全支持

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

**文档版本**: 1.0  
**最后更新**: 2025-12-18  
**维护者**: 框架开发团队
