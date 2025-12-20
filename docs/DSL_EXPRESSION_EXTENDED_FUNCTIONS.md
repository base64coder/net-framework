# DSL 表达式扩展函数文档

## 📋 概述

本文档介绍 DSL 表达式系统中新增的扩展函数，包括配置属性访问和规则引擎相关函数。

**更新日期**: 2025-12-18  
**版本**: 1.1.0

---

## 🔧 配置属性访问

### GetProperty

获取配置属性值，支持从配置文件中读取属性。

**语法**:

- `GetProperty(key)` - 获取配置属性值
- `GetProperty(key, defaultValue)` - 获取配置属性值，如果不存在返回默认值

**参数**:

- `key` (String) - 配置属性键（支持 `${key}` 或 `key` 格式）
- `defaultValue` (String, 可选) - 默认值

**返回值**: String - 配置属性值

**示例**:

```java
@Component
public class ConfigService {

    // 基本使用
    @Value("#{GetProperty('app.name')}")
    private String appName;

    // 带默认值
    @Value("#{GetProperty('app.port', '8080')}")
    private String port;

    // 在条件表达式中使用
    @Value("#{If(Compare.eq(GetProperty('app.env'), 'prod'), 'production', 'development')}")
    private String environment;

    // 组合使用
    @Value("#{If(Compare.eq(GetProperty('app.env'), 'prod'), GetProperty('prod.db.url'), GetProperty('dev.db.url'))}")
    private String dbUrl;
}
```

**注意**:

- 配置属性键会自动处理 `${...}` 包装
- 支持默认值格式：`key:defaultValue`
- 如果配置属性不存在且未提供默认值，返回 `null`

---

## 🎯 规则引擎函数

### All

所有规则都为 true 时返回 true（逻辑与的扩展版本）。

**语法**: `All(rule1, rule2, ...)`

**参数**: 可变参数，每个参数必须是 boolean 或 Rule

**返回值**: Boolean

**示例**:

```java
@Value("#{All(Compare.ge(age, 18), Exists(user), NotEmpty(roles))}")
private boolean canAccess;

@Value("#{All(Compare.eq(status, 'active'), Compare.ge(score, 60))}")
private boolean isQualified;
```

---

### Any

任意规则为 true 时返回 true（逻辑或的扩展版本）。

**语法**: `Any(rule1, rule2, ...)`

**参数**: 可变参数，每个参数必须是 boolean 或 Rule

**返回值**: Boolean

**示例**:

```java
@Value("#{Any(Compare.eq(status, 'active'), Compare.eq(status, 'pending'))}")
private boolean isActiveOrPending;

@Value("#{Any(Compare.eq(role, 'admin'), Compare.eq(role, 'manager'))}")
private boolean isAdminOrManager;
```

---

### None

所有规则都为 false 时返回 true（全部不匹配）。

**语法**: `None(rule1, rule2, ...)`

**参数**: 可变参数，每个参数必须是 boolean 或 Rule

**返回值**: Boolean

**示例**:

```java
@Value("#{None(Compare.eq(status, 'deleted'), Compare.eq(status, 'archived'))}")
private boolean isNotDeletedOrArchived;
```

---

### Count

返回集合元素数量。

**语法**: `Count(collection)`

**参数**:

- `collection` - Collection, Map, String, 或 Array

**返回值**: Integer

**示例**:

```java
@Value("#{Count(users)}")
private int userCount;

@Value("#{Count(roles)}")
private int roleCount;

@Value("#{If(Compare.ge(Count(items), 10), 'large', 'small')}")
private String itemScale;
```

---

### Size

返回集合元素数量（Count 的别名）。

**语法**: `Size(collection)`

**参数**: 同 Count

**返回值**: Integer

**示例**:

```java
@Value("#{Size(users)}")
private int userCount;
```

---

### In

判断值是否在集合中。

**语法**: `In(value, collection)`

**参数**:

- `value` - 要查找的值
- `collection` - Collection, Map, String, 或 Array

**返回值**: Boolean

**示例**:

```java
@Value("#{In(role, roles)}")
private boolean hasRole;

@Value("#{In(status, ['active', 'pending', 'processing'])}")
private boolean isActiveStatus;

@Value("#{In(userId, activeUserIds)}")
private boolean isActiveUser;
```

---

### Between

判断值是否在 [min, max] 范围内（包含边界）。

**语法**: `Between(value, min, max)`

**参数**:

- `value` (Number) - 要判断的值
- `min` (Number) - 最小值
- `max` (Number) - 最大值

**返回值**: Boolean

**示例**:

```java
@Value("#{Between(score, 60, 100)}")
private boolean isPassing;

@Value("#{Between(age, 18, 65)}")
private boolean isWorkingAge;

@Value("#{If(Between(price, 0, 100), 'cheap', 'expensive')}")
private String priceCategory;
```

---

### Match

判断字符串是否匹配正则表达式。

**语法**: `Match(str, pattern)`

**参数**:

- `str` (String) - 要匹配的字符串
- `pattern` (String) - 正则表达式模式

**返回值**: Boolean

**示例**:

```java
@Value("#{Match(email, '^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$')}")
private boolean isValidEmail;

@Value("#{Match(phone, '^1[3-9]\\d{9}$')}")
private boolean isValidPhone;

@Value("#{Match(url, '^https?://.*')}")
private boolean isHttpUrl;
```

---

## 🔄 组合使用示例

### 复杂规则判断

```java
@Component
public class ComplexRuleService {

    // 组合多个规则
    @Value("#{All(Compare.ge(age, 18), Compare.le(age, 65), In(role, ['user', 'admin']), Match(email, '^.*@.*\\.com$'))}")
    private boolean isValidUser;

    // 配置属性 + 规则引擎
    @Value("#{If(All(Compare.eq(GetProperty('app.env'), 'prod'), Between(GetProperty('app.version'), 1, 10)), 'production', 'development')}")
    private String environment;

    // 计数和条件判断
    @Value("#{If(Compare.ge(Count(users), 100), 'large', If(Compare.ge(Count(users), 10), 'medium', 'small'))}")
    private String userScale;

    // 范围判断和包含判断
    @Value("#{All(Between(score, 60, 100), In(status, ['active', 'pending']))}")
    private boolean isQualified;
}
```

---

## 📊 函数分类总结

| 类别         | 函数          | 说明               |
| ------------ | ------------- | ------------------ |
| **配置属性** | `GetProperty` | 获取配置属性值     |
| **规则引擎** | `All`         | 全部匹配           |
|              | `Any`         | 任意匹配           |
|              | `None`        | 全部不匹配         |
| **集合操作** | `Count`       | 计数               |
|              | `Size`        | 大小（Count 别名） |
|              | `In`          | 包含判断           |
| **范围判断** | `Between`     | 范围判断           |
| **字符串**   | `Match`       | 正则匹配           |

---

## ✅ 实现状态

- [x] `GetProperty` 函数实现
- [x] `All` 函数实现
- [x] `Any` 函数实现
- [x] `None` 函数实现
- [x] `Count` 函数实现
- [x] `Size` 函数实现
- [x] `In` 函数实现
- [x] `Between` 函数实现
- [x] `Match` 函数实现
- [x] `SimpleEvaluationContext` 支持 `StringValueResolver`
- [x] `DefaultListableBeanFactory` 注入 `StringValueResolver`

---

## 🚀 后续计划

- [ ] 添加更多数学函数（Round, Floor, Ceil, Abs, Sqrt 等）
- [ ] 添加日期时间函数（Now, FormatDate, ParseDate 等）
- [ ] 支持自定义函数注册
- [ ] 添加集合操作函数（Filter, Map, Reduce 等）

---

**文档版本**: 1.1.0  
**最后更新**: 2025-12-18  
**维护者**: 框架开发团队
