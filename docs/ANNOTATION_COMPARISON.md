# 注解使用说明：Spring vs JSR-330 (Jakarta Inject)

## 📋 概述

本框架同时支持 **Spring 风格的注解** 和 **JSR-330 (Jakarta Inject) 标准注解**。本文档说明两种注解的差异和使用场景。

---

## 🔍 注解对比

### 1. 依赖注入注解

| 功能         | Spring Framework               | JSR-330 (Jakarta Inject) | 本框架支持    |
| ------------ | ------------------------------ | ------------------------ | ------------- |
| **依赖注入** | `@Autowired`                   | `@Inject`                | ✅ 两者都支持 |
| **可选注入** | `@Autowired(required = false)` | `@Inject` + `@Nullable`  | ✅ 两者都支持 |
| **命名注入** | `@Qualifier("name")`           | `@Named("name")`         | ✅ 两者都支持 |

#### Spring 风格示例

```java
import com.dtc.annotations.ioc.Autowired;
import com.dtc.annotations.ioc.Service;

@Service
public class UserService {

    @Autowired(required = false)  // 可选注入
    private UserRepository userRepository;

    @Autowired
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }
}
```

#### JSR-330 标准示例

```java
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import com.dtc.api.annotations.Nullable;

@Singleton
public class UserService {

    @Nullable
    @Inject  // 标准注解，无 required 属性
    private UserRepository userRepository;

    @Inject
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }
}
```

### 2. 组件标识注解

| 功能           | Spring Framework                  | JSR-330 (Jakarta Inject) | 本框架支持    |
| -------------- | --------------------------------- | ------------------------ | ------------- |
| **通用组件**   | `@Component`                      | `@Named`                 | ✅ 两者都支持 |
| **服务层**     | `@Service`                        | `@Named` + `@Singleton`  | ✅ 两者都支持 |
| **数据访问层** | `@Repository`                     | `@Named` + `@Singleton`  | ✅ 两者都支持 |
| **控制器**     | `@Controller` / `@RestController` | `@Named` + `@Singleton`  | ✅ 两者都支持 |

#### Spring 风格示例

```java
import com.dtc.annotations.ioc.Service;
import com.dtc.annotations.ioc.Component;

@Service  // 等同于 @Component，但语义更清晰
public class UserService {
    // ...
}

@Component
public class UserHelper {
    // ...
}
```

#### JSR-330 标准示例

```java
import jakarta.inject.Named;
import jakarta.inject.Singleton;

@Singleton  // 单例作用域
@Named("userService")  // 可选：指定 Bean 名称
public class UserService {
    // ...
}
```

### 3. 作用域注解

| 功能     | Spring Framework      | JSR-330 (Jakarta Inject) | 本框架支持    |
| -------- | --------------------- | ------------------------ | ------------- |
| **单例** | `@Scope("singleton")` | `@Singleton`             | ✅ 两者都支持 |
| **原型** | `@Scope("prototype")` | 默认（无注解）           | ✅ 两者都支持 |

**重要说明**：

- 在 JSR-330 中，**默认作用域是 prototype**（每次注入都创建新实例）
- 在 Spring 中，**默认作用域是 singleton**（单例）
- 本框架遵循 **JSR-330 标准**，默认作用域是 prototype，需要单例时使用 `@Singleton`

---

## 🎯 Spring Framework 官方说明

根据 Spring Framework 官方文档（`docs/reference/spring-framework/framework-docs/modules/ROOT/pages/core/beans/standard-annotations.adoc`）：

> **JSR 330's `@Inject` annotation can be used in place of Spring's `@Autowired` annotation.**

### 主要差异

1. **`@Inject` 没有 `required` 属性**

   - Spring 的 `@Autowired(required = false)` 表示可选注入
   - JSR-330 的 `@Inject` 没有此属性，可以使用 Java 8 的 `Optional` 或 `@Nullable` 注解

2. **作用域默认值不同**

   - Spring：默认 singleton
   - JSR-330：默认 prototype（需要显式使用 `@Singleton`）

3. **组件注解**
   - Spring：`@Component`、`@Service`、`@Repository` 等（可组合）
   - JSR-330：`@Named`（不可组合，仅用于命名）

---

## 💡 本框架的设计选择

### 为什么同时支持两种注解？

1. **兼容性**：支持 Spring 开发者熟悉的注解风格
2. **标准化**：遵循 JSR-330 标准，提高框架的可移植性
3. **灵活性**：开发者可以根据项目需求选择使用哪种注解

### 推荐使用方式

#### ✅ 推荐：JSR-330 标准注解（优先）

```java
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import com.dtc.api.annotations.Nullable;

@Singleton
public class UserService {

    @Nullable
    @Inject
    private UserRepository userRepository;

    @Inject
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }
}
```

**理由**：

- ✅ 符合 Java 标准（JSR-330）
- ✅ 框架原生支持，性能更好
- ✅ 可移植性强，不依赖 Spring

#### ⚠️ 可选：Spring 风格注解

```java
import com.dtc.annotations.ioc.Autowired;
import com.dtc.annotations.ioc.Service;

@Service
public class UserService {

    @Autowired(required = false)
    private UserRepository userRepository;
}
```

**适用场景**：

- 从 Spring 项目迁移过来的代码
- 团队更熟悉 Spring 注解风格

---

## 📊 框架实现细节

### IoC 容器实现

本框架的 IoC 容器（`DefaultListableBeanFactory`）**主要基于 JSR-330 标准**：

```java
// 框架核心实现使用 @Inject
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.inject.Named;
import jakarta.inject.Provider;
```

### 注解扫描支持

框架的组件扫描器同时识别：

1. **JSR-330 注解**：

   - `@Inject` - 依赖注入
   - `@Singleton` - 单例作用域
   - `@Named` - 命名组件

2. **Spring 风格注解**（通过适配器）：
   - `@Autowired` - 映射到 `@Inject`
   - `@Service`、`@Component` - 映射到 `@Named` + `@Singleton`

### 可选注入实现

#### 方式一：使用 `@Nullable`（推荐）

```java
@Nullable
@Inject
private I18nMessageHandler i18nHandler;
```

框架会检查 `@Nullable` 注解，如果找不到 Bean，会注入 `null` 而不是抛出异常。

#### 方式二：使用 `@Autowired(required = false)`

```java
@Autowired(required = false)
private I18nMessageHandler i18nHandler;
```

框架会将 `required = false` 映射为可选注入。

---

## 🔄 迁移指南

### 从 Spring 迁移到本框架

#### 步骤 1：替换导入

```java
// Spring
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

// 本框架（JSR-330）
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
```

#### 步骤 2：替换注解

```java
// Spring
@Service
public class UserService {
    @Autowired
    private UserRepository repository;
}

// 本框架
@Singleton
public class UserService {
    @Inject
    private UserRepository repository;
}
```

#### 步骤 3：处理可选注入

```java
// Spring
@Autowired(required = false)
private OptionalService service;

// 本框架
@Nullable
@Inject
private OptionalService service;
```

---

## 📚 参考文档

1. **Spring Framework 官方文档**：

   - [Using JSR 330 Standard Annotations](docs/reference/spring-framework/framework-docs/modules/ROOT/pages/core/beans/standard-annotations.adoc)
   - [Using @Autowired](docs/reference/spring-framework/framework-docs/modules/ROOT/pages/core/beans/annotation-config/autowired.adoc)

2. **JSR-330 规范**：

   - [Jakarta Inject API](https://jakarta.ee/specifications/inject/2.0/)

3. **本框架实现**：
   - `net-framework/net-beans/src/main/java/com/dtc/framework/beans/factory/support/DefaultListableBeanFactory.java`
   - `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/`

---

## ✅ 总结

| 特性           | Spring Framework         | JSR-330 (Jakarta Inject) | 本框架              |
| -------------- | ------------------------ | ------------------------ | ------------------- |
| **主要使用**   | `@Autowired`、`@Service` | `@Inject`、`@Singleton`  | ✅ **推荐 JSR-330** |
| **可选注入**   | `required = false`       | `@Nullable`              | ✅ 两者都支持       |
| **默认作用域** | Singleton                | Prototype                | ⚠️ **遵循 JSR-330** |
| **标准化**     | Spring 专有              | Java 标准                | ✅ **推荐标准**     |

**建议**：新项目优先使用 **JSR-330 标准注解**（`@Inject`、`@Singleton`），以获得更好的可移植性和标准化支持。

---

_最后更新: 2025.12.17_
