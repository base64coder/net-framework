# DSL 表达式安全设计文档

## 📋 概述

本文档描述了受限 DSL 表达式引擎的安全设计。该设计移除了所有"危险能力"，只允许通过函数白名单进行安全操作。

**设计原则**:

- ❌ 不再接收字符串表达式
- ❌ 不再解析 SpEL
- ✅ 只接收 Rule / Predicate / Function 的引用
- ✅ DSL 在编译期完成全部校验

**设计日期**: 2025-12-18

---

## 🎯 核心设计理念

### 1. 函数式调用（唯一入口）

所有 DSL 表达式都必须是函数调用，不允许：

- 直接运算符（`a + b` → 必须使用 `Add(a, b)`）
- 方法调用（`foo.bar()` → ❌ 禁止）
- 属性访问（`user.name` → ❌ 禁止，必须通过函数）
- 静态类访问（`T(java.lang.Math)` → ❌ 禁止）

### 2. 函数白名单机制

只有注册的函数才能使用，编译期验证：

- 函数必须存在于白名单中
- 参数数量和类型必须匹配
- 返回值类型必须可用

### 3. 编译期完全校验

- 变量存在性检查
- 函数注册检查
- 类型匹配检查
- 永远为 false 的条件检测

---

## 📊 能力迁移对照表

| SpEL 能力      | SpEL 示例             | DSL 对应               | 说明                     |
| -------------- | --------------------- | ---------------------- | ------------------------ |
| **逻辑运算**   | `a && b`, `!c`        | `And(a, b)`, `Not(c)`  | 函数式调用               |
| **比较运算**   | `age >= 18`           | `Compare.ge(age, 18)`  | 强类型，编译期校验       |
| **空判断**     | `x != null`           | `Exists(x)`            | 编译期校验               |
| **集合判断**   | `list.size() > 0`     | `NotEmpty(list)`       | 无反射                   |
| **字符串**     | `str.startsWith("A")` | `StartsWith(str, "A")` | 函数白名单               |
| **三元**       | `a ? b : c`           | `If(a, b, c)`          | 可选                     |
| **数学运算**   | `a + b`               | `Add(a, b)`            | 受限支持                 |
| **方法调用**   | `foo.bar()`           | ❌                     | **禁止**                 |
| **属性访问**   | `user.name`           | ❌                     | **禁止**（必须通过函数） |
| **静态类访问** | `T(java.lang.Math)`   | ❌                     | **禁止**                 |

---

## 🔒 安全限制

### 1. 禁止的能力

#### ❌ 方法调用

```java
// SpEL（允许）
@Value("#{user.getName()}")

// DSL（禁止）
// 编译错误: Method calls are not allowed in DSL expressions
```

#### ❌ 属性访问

```java
// SpEL（允许）
@Value("#{user.name}")

// DSL（禁止）
// 编译错误: Property access is not allowed in DSL expressions
```

#### ❌ 静态类访问

```java
// SpEL（允许）
@Value("#{T(java.lang.Math).PI}")

// DSL（禁止）
// 编译错误: Static class access is not allowed in DSL expressions
```

### 2. 允许的能力

#### ✅ 函数调用

```java
// DSL（允许）
@Value("#{And(Exists(user), Compare.ge(user.age, 18))}")
private boolean isAdult;

@Value("#{If(Compare.gt(score, 100), 'excellent', 'good')}")
private String rating;

@Value("#{NotEmpty(list)}")
private boolean hasItems;
```

#### ✅ 变量引用

```java
// DSL（允许）
@Value("#{@userService}")  // Bean 引用
private UserService userService;

@Value("#{user}")  // 普通变量
private User user;
```

---

## 📝 DSL 语法

### 1. 基本语法

```
expression := functionCall

functionCall := IDENTIFIER '(' argumentList? ')'

argumentList := expression (',' expression)*

argument := literal | variableReference | functionCall | '(' expression ')'
```

### 2. 支持的函数

#### 逻辑运算

```java
And(a, b, ...)      // 逻辑与
Or(a, b, ...)       // 逻辑或
Not(a)              // 逻辑非
```

#### 比较运算

```java
Compare.ge(a, b)    // 大于等于 (a >= b)
Compare.gt(a, b)    // 大于 (a > b)
Compare.le(a, b)    // 小于等于 (a <= b)
Compare.lt(a, b)    // 小于 (a < b)
Compare.eq(a, b)    // 等于 (a == b)
Compare.ne(a, b)    // 不等于 (a != b)
```

#### 存在性判断

```java
Exists(x)           // x != null
```

#### 集合判断

```java
NotEmpty(collection)  // collection.size() > 0
IsEmpty(collection)   // collection.size() == 0
```

#### 字符串操作

```java
StartsWith(str, prefix)  // str.startsWith(prefix)
EndsWith(str, suffix)    // str.endsWith(suffix)
Contains(str, substr)     // str.contains(substr)
```

#### 条件表达式

```java
If(condition, trueValue, falseValue)  // condition ? trueValue : falseValue
```

#### 数学运算

```java
Add(a, b)           // a + b
Subtract(a, b)      // a - b
Multiply(a, b)      // a * b
Divide(a, b)        // a / b
Mod(a, b)           // a % b
Max(a, b)           // max(a, b)
Min(a, b)           // min(a, b)
```

---

## 💻 使用示例

### 1. 基本使用

```java
@Component
public class UserService {

    // Bean 引用
    @Value("#{@userRepository}")
    private UserRepository userRepository;

    // 条件判断
    @Value("#{And(Exists(user), Compare.ge(user.age, 18))}")
    private boolean isAdult;

    // 条件表达式
    @Value("#{If(Compare.gt(score, 100), 'excellent', 'good')}")
    private String rating;
}
```

### 2. 复杂表达式

```java
@Component
public class BusinessService {

    // 组合条件
    @Value("#{And(Exists(user), Compare.ge(user.age, 18), NotEmpty(user.roles))}")
    private boolean canAccess;

    // 嵌套函数调用
    @Value("#{If(And(Compare.ge(score, 90), NotEmpty(comments)), 'excellent', 'good')}")
    private String evaluation;

    // 字符串操作
    @Value("#{And(StartsWith(name, 'A'), Compare.ge(name.length(), 5))}")
    private boolean isValidName;
}
```

### 3. 与属性占位符混合使用

```java
@Component
public class ConfigService {

    // 属性占位符（由其他处理器处理）
    @Value("${app.port:8080}")
    private int port;

    // DSL 表达式（编译期验证）
    @Value("#{If(Compare.eq(${app.env}, 'prod'), 'production', 'development')}")
    private String environment;

    // 注意：DSL 表达式可以引用属性占位符的结果
    // 但属性占位符的解析在 DSL 表达式之前完成
}
```

---

## 🔍 编译期验证

### 1. 函数白名单验证

```java
// ✅ 通过：函数在白名单中
@Value("#{And(Exists(user), Compare.ge(user.age, 18))}")

// ❌ 失败：函数不在白名单中
@Value("#{UnknownFunction(a, b)}")
// 编译错误: Function 'UnknownFunction' is not in the whitelist
```

### 2. 参数数量验证

```java
// ✅ 通过：参数数量匹配
@Value("#{Compare.ge(age, 18)}")  // 2 个参数

// ❌ 失败：参数数量不匹配
@Value("#{Compare.ge(age)}")  // 只有 1 个参数
// 编译错误: Function 'Compare.ge' expects 2 arguments, but got 1
```

### 3. 类型验证

```java
// ✅ 通过：类型匹配
@Value("#{Compare.ge(age, 18)}")  // age 和 18 都是 Number
private boolean isAdult;

// ❌ 失败：类型不匹配
@Value("#{Add(name, 18)}")  // name 是 String，不能用于 Add
// 编译错误: Function 'Add' requires Number arguments
```

### 4. 永远为 false 的条件检测

```java
// ⚠️ 检测到永远为 false 的条件
@Value("#{And(Compare.lt(1, 0), Exists(user))}")
// 编译警告: Condition 'Compare.lt(1, 0)' is always false
```

---

## 🏗️ 架构设计

### 1. 核心接口

```
Rule (函数式接口)
  └── evaluate(EvaluationContext) -> Object

Predicate extends Rule
  └── test(EvaluationContext) -> boolean

Function (函数式接口)
  └── apply(EvaluationContext, Object[]) -> Object
```

### 2. 函数注册

```java
// 所有函数都在 BuiltinFunctions 中注册
BuiltinFunctions.getAllFunctions()
  ├── 逻辑运算: And, Or, Not
  ├── 比较运算: Compare.ge, Compare.gt, ...
  ├── 存在性判断: Exists
  ├── 集合判断: NotEmpty, IsEmpty
  ├── 字符串操作: StartsWith, EndsWith, Contains
  ├── 条件表达式: If
  └── 数学运算: Add, Subtract, Multiply, ...
```

### 3. 编译期处理流程

```
1. 扫描 @Value 注解
   ↓
2. 识别 DSL 表达式（#{...} 格式）
   ↓
3. ANTLR 解析 → ParseTree
   ↓
4. 验证器验证
   ├── 函数白名单检查
   ├── 参数数量检查
   ├── 类型检查
   └── 条件检测
   ↓
5. 代码生成器生成 Java 代码
   ↓
6. 编译生成的类
```

---

## 📚 相关文件

### 核心接口

1. `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/Rule.java`
2. `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/Predicate.java`
3. `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/Function.java`

### 内置函数

1. `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/functions/BuiltinFunctions.java`

### 修改的文件

1. `net-framework/net-expression/src/main/antlr4/com/dtc/framework/expression/dsl/DslExpression.g4` - 简化语法
2. `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Value.java` - 扩展支持 DSL
3. `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/validation/ValidationVisitor.java` - 函数白名单验证
4. `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/codegen/CodeGenerationVisitor.java` - 函数式代码生成

---

## 🚀 优势

### 1. 安全性

- ✅ 禁止方法调用（防止反射攻击）
- ✅ 禁止静态类访问（防止类加载攻击）
- ✅ 函数白名单（只允许安全操作）

### 2. 可预测性

- ✅ 编译期完全验证
- ✅ 运行时行为确定
- ✅ 无反射调用（可进一步优化）

### 3. 性能

- ✅ 零解析成本
- ✅ JIT 友好
- ✅ AOT 友好

---

**文档版本**: 1.0  
**最后更新**: 2025-12-18  
**维护者**: 框架开发团队
