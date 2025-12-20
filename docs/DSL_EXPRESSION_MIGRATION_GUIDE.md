# DSL 表达式迁移指南

## 📋 概述

本文档指导如何将现有的 SpEL 表达式迁移到新的 DSL 表达式系统。

**迁移日期**: 2025-12-18  
**迁移范围**: 所有使用 `#{...}` 格式的表达式

---

## 🔄 迁移策略

### 1. 自动迁移支持

`SimpleExpressionParser` 已更新为：

- ✅ 优先使用 DSL 表达式解析器
- ✅ 自动识别 DSL 表达式格式（函数调用）
- ✅ 向后兼容：非 DSL 表达式回退到简单解析

### 2. 手动迁移步骤

#### 步骤 1: 识别 SpEL 表达式

查找所有使用 `#{...}` 格式的表达式：

```bash
grep -r "#{" --include="*.java" .
```

#### 步骤 2: 转换为 DSL 格式

参考以下对照表进行转换：

| SpEL 表达式                             | DSL 表达式                                          | 说明                                  |
| --------------------------------------- | --------------------------------------------------- | ------------------------------------- |
| `#{user.name}`                          | `#{GetProperty(user, "name")}`                      | 属性访问（需要添加 GetProperty 函数） |
| `#{user.age > 18}`                      | `#{Compare.gt(user.age, 18)}`                       | 比较运算                              |
| `#{user.active && user.verified}`       | `#{And(user.active, user.verified)}`                | 逻辑运算                              |
| `#{user.age >= 18 ? 'adult' : 'minor'}` | `#{If(Compare.ge(user.age, 18), 'adult', 'minor')}` | 三元表达式                            |
| `#{@userService}`                       | `#{@userService}`                                   | Bean 引用（保持不变）                 |
| `#{list.size() > 0}`                    | `#{NotEmpty(list)}`                                 | 集合判断                              |
| `#{str.startsWith("A")}`                | `#{StartsWith(str, "A")}`                           | 字符串操作                            |

#### 步骤 3: 更新代码

**迁移前**:

```java
@Value("#{user.age > 18}")
private boolean isAdult;

@Value("#{user.name}")
private String userName;
```

**迁移后**:

```java
@Value("#{Compare.gt(user.age, 18)}")
private boolean isAdult;

// 注意：属性访问需要添加 GetProperty 函数或使用其他方式
// 选项1: 添加 GetProperty 函数到 BuiltinFunctions
@Value("#{GetProperty(user, 'name')}")
private String userName;

// 选项2: 使用 Bean 引用（如果 user 是 Bean）
@Value("#{@user}")
private User user;
// 然后通过 user.getName() 访问
```

---

## 📝 迁移示例

### 示例 1: 条件判断

**迁移前**:

```java
@Value("#{user.age >= 18}")
private boolean isAdult;
```

**迁移后**:

```java
@Value("#{Compare.ge(user.age, 18)}")
private boolean isAdult;
```

### 示例 2: 逻辑运算

**迁移前**:

```java
@Value("#{user.active && user.verified}")
private boolean canAccess;
```

**迁移后**:

```java
@Value("#{And(user.active, user.verified)}")
private boolean canAccess;
```

### 示例 3: 三元表达式

**迁移前**:

```java
@Value("#{score > 100 ? 'excellent' : 'good'}")
private String rating;
```

**迁移后**:

```java
@Value("#{If(Compare.gt(score, 100), 'excellent', 'good')}")
private String rating;
```

### 示例 4: 集合判断

**迁移前**:

```java
@Value("#{list.size() > 0}")
private boolean hasItems;
```

**迁移后**:

```java
@Value("#{NotEmpty(list)}")
private boolean hasItems;
```

### 示例 5: 字符串操作

**迁移前**:

```java
@Value("#{str.startsWith('A')}")
private boolean startsWithA;
```

**迁移后**:

```java
@Value("#{StartsWith(str, 'A')}")
private boolean startsWithA;
```

---

## ⚠️ 不支持的 SpEL 特性

以下 SpEL 特性在 DSL 中**不支持**，需要重构：

### 1. 方法调用

**SpEL**:

```java
@Value("#{user.getName()}")
private String userName;
```

**迁移方案**:

- 选项 1: 使用 Bean 引用，然后调用方法
- 选项 2: 添加对应的函数到 BuiltinFunctions

### 2. 属性访问

**SpEL**:

```java
@Value("#{user.name}")
private String userName;
```

**迁移方案**:

- 选项 1: 添加 `GetProperty` 函数
- 选项 2: 使用 Bean 引用，然后通过 getter 访问

### 3. 静态类访问

**SpEL**:

```java
@Value("#{T(java.lang.Math).PI}")
private double pi;
```

**迁移方案**:

- 使用常量或配置属性替代

---

## 🔧 扩展 DSL 函数

如果需要支持新的表达式能力，可以扩展 `BuiltinFunctions`：

```java
public static class Property {
    /**
     * 获取属性值
     * GetProperty(obj, "name") - 返回 obj.name
     */
    public static final Function GET_PROPERTY = new Function() {
        @Override
        public Object apply(EvaluationContext context, Object[] args) {
            if (args.length != 2) {
                throw new IllegalArgumentException("GetProperty requires exactly 2 arguments");
            }
            Object obj = evaluateArg(args[0], context);
            String propertyName = (String) evaluateArg(args[1], context);

            // 使用反射获取属性值
            try {
                java.lang.reflect.Field field = obj.getClass().getDeclaredField(propertyName);
                field.setAccessible(true);
                return field.get(obj);
            } catch (Exception e) {
                // 尝试 getter 方法
                try {
                    String getterName = "get" + capitalize(propertyName);
                    java.lang.reflect.Method method = obj.getClass().getMethod(getterName);
                    return method.invoke(obj);
                } catch (Exception ex) {
                    throw new IllegalArgumentException("Cannot access property '" + propertyName + "'", ex);
                }
            }
        }

        // ... 其他方法
    };
}
```

---

## ✅ 迁移检查清单

- [ ] 识别所有 `#{...}` 表达式
- [ ] 转换为 DSL 函数调用格式
- [ ] 更新测试用例
- [ ] 验证编译期验证通过
- [ ] 运行测试确保功能正常
- [ ] 更新文档

---

## 📚 相关文档

- [DSL 表达式设计文档](./DSL_EXPRESSION_DESIGN.md)
- [DSL 表达式安全设计](./DSL_EXPRESSION_SAFE_DESIGN.md)
- [DSL 表达式实现总结](./DSL_EXPRESSION_IMPLEMENTATION_SUMMARY.md)

---

**文档版本**: 1.0  
**最后更新**: 2025-12-18  
**维护者**: 框架开发团队
