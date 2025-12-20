# IOC P2 优先级优化总结

## 📋 概述

本文档总结了针对 IOC 容器 P2 优先级功能的优化工作，包括：

1. Web Scope 支持（Request、Session Scope）
2. Profile 机制完善（@Profile 支持、表达式、默认 Profile）

**优化日期**: 2025-12-18  
**优化范围**: IOC 容器增强功能

---

## ✅ 已完成的优化

### 1. Web Scope 支持

#### 1.1 RequestAttributes 接口

**文件**: `net-framework/net-context/src/main/java/com/dtc/framework/context/request/RequestAttributes.java`

**功能**:

- 定义请求和会话级别的属性存储接口
- 支持 Request scope 和 Session scope
- 提供属性访问、销毁回调等功能

**主要方法**:

- `getAttribute(String name, int scope)` - 获取属性
- `setAttribute(String name, Object value, int scope)` - 设置属性
- `removeAttribute(String name, int scope)` - 移除属性
- `registerDestructionCallback(String name, Runnable callback, int scope)` - 注册销毁回调

#### 1.2 RequestContextHolder

**文件**: `net-framework/net-context/src/main/java/com/dtc/framework/context/request/RequestContextHolder.java`

**功能**:

- 使用 ThreadLocal 存储当前线程的请求属性
- 提供线程安全的请求上下文访问
- 支持请求上下文的绑定和获取

**主要方法**:

- `setRequestAttributes(RequestAttributes attributes)` - 绑定请求属性
- `getRequestAttributes()` - 获取请求属性
- `currentRequestAttributes()` - 获取请求属性（必须存在）

#### 1.3 SimpleRequestAttributes 实现

**文件**: `net-framework/net-context/src/main/java/com/dtc/framework/context/request/SimpleRequestAttributes.java`

**功能**:

- 实现 RequestAttributes 接口
- 使用 Map 存储请求和会话级别的属性
- 支持会话 ID 和会话互斥锁
- 支持销毁回调

#### 1.4 RequestScope 实现

**文件**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/scope/RequestScope.java`

**功能**:

- 实现 Request Scope
- Bean 实例在 HTTP 请求范围内共享
- 请求结束时自动清理

**使用示例**:

```java
@Component
@RequestScope
public class RequestScopedBean {
    // Bean 在请求范围内共享
}
```

#### 1.5 SessionScope 实现

**文件**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/scope/SessionScope.java`

**功能**:

- 实现 Session Scope
- Bean 实例在 HTTP 会话范围内共享
- 使用会话互斥锁保证线程安全
- 会话结束时自动清理

**使用示例**:

```java
@Component
@SessionScope
public class SessionScopedBean {
    // Bean 在会话范围内共享
}
```

#### 1.6 @RequestScope 和 @SessionScope 注解

**文件**:

- `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/RequestScope.java`
- `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/SessionScope.java`

**功能**:

- 提供便捷的注解方式声明 Scope
- 支持代理模式配置

#### 1.7 ScopedProxyMode 枚举

**文件**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ScopedProxyMode.java`

**功能**:

- 定义 Scope 代理模式
- 支持 NO、INTERFACES、TARGET_CLASS 三种模式

---

### 2. Profile 机制完善

#### 2.1 完善 AbstractEnvironment

**文件**: `net-framework/net-context/src/main/java/com/dtc/framework/context/env/AbstractEnvironment.java`

**改进**:

- 完善 `acceptsProfiles()` 方法，支持否定表达式（!profile）
- 添加 `setActiveProfiles()` 方法
- 添加 `setDefaultProfiles()` 方法
- 支持多个 Profile（OR 逻辑）

**Profile 表达式支持**:

- `"dev"` - 匹配 dev Profile
- `"!prod"` - 匹配非 prod Profile
- `"dev,test"` - 匹配 dev 或 test Profile

#### 2.2 完善 StandardEnvironment

**文件**: `net-framework/net-context/src/main/java/com/dtc/framework/context/env/StandardEnvironment.java`

**改进**:

- 支持从多个来源读取 Profile：
  - 系统属性：`spring.profiles.active`
  - 环境变量：`SPRING_PROFILES_ACTIVE`
  - 配置文件：`application.properties` 中的 `spring.profiles.active`
- 自动加载 Profile 特定的配置文件：
  - `application-{profile}.yml`
  - `application-{profile}.properties`

#### 2.3 完善 ProfileCondition

**文件**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/context/ProfileCondition.java`

**改进**:

- 支持否定表达式（!profile）
- 支持多个 Profile（OR 逻辑）
- 支持默认 Profile
- 添加详细的日志记录

#### 2.4 集成到框架

**集成点**:

- `AnnotationConfigApplicationContext` 自动注册 Web Scope
- `ClassPathBeanDefinitionScanner` 识别 `@RequestScope` 和 `@SessionScope` 注解
- `DefaultListableBeanFactory` 支持 Request 和 Session Scope

---

## 📊 功能对比

### 优化前 vs 优化后

| 功能特性                 | 优化前        | 优化后               | 提升        |
| ------------------------ | ------------- | -------------------- | ----------- |
| **Request Scope**        | ❌ 不支持     | ✅ 完整支持          | ⬆️ 功能完善 |
| **Session Scope**        | ❌ 不支持     | ✅ 完整支持          | ⬆️ 功能完善 |
| **RequestContextHolder** | ❌ 不支持     | ✅ 完整支持          | ⬆️ 功能完善 |
| **Profile 表达式**       | ⚠️ 基础支持   | ✅ 支持否定表达式    | ⬆️ 功能完善 |
| **Profile 来源**         | ⚠️ 仅系统属性 | ✅ 多来源支持        | ⬆️ 功能完善 |
| **Profile 配置文件**     | ⚠️ 仅 YAML    | ✅ YAML + Properties | ⬆️ 功能完善 |

---

## 🎯 关键改进点

### 1. Web Scope 支持

- ✅ Request Scope：Bean 在请求范围内共享
- ✅ Session Scope：Bean 在会话范围内共享（线程安全）
- ✅ RequestContextHolder：线程安全的请求上下文管理
- ✅ 自动清理：请求/会话结束时自动清理

### 2. Profile 机制

- ✅ 多来源支持：系统属性、环境变量、配置文件
- ✅ 表达式支持：否定表达式（!profile）
- ✅ 多 Profile 支持：OR 逻辑
- ✅ 默认 Profile：支持默认 Profile
- ✅ 配置文件加载：自动加载 Profile 特定的配置文件

---

## 📝 使用示例

### 1. Request Scope

```java
@Component
@RequestScope
public class RequestScopedBean {
    private String requestId;

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getRequestId() {
        return requestId;
    }
}
```

### 2. Session Scope

```java
@Component
@SessionScope
public class UserSession {
    private String userId;
    private String userName;

    // Session 级别的用户信息
}
```

### 3. Profile 使用

**配置类**:

```java
@Configuration
@Profile("dev")
public class DevConfiguration {
    @Bean
    public DataSource devDataSource() {
        return new H2DataSource();
    }
}

@Configuration
@Profile("prod")
public class ProdConfiguration {
    @Bean
    public DataSource prodDataSource() {
        return new MySQLDataSource();
    }
}
```

**激活 Profile**:

```bash
# 方式1：系统属性
-Dspring.profiles.active=dev

# 方式2：环境变量
export SPRING_PROFILES_ACTIVE=dev

# 方式3：配置文件
# application.properties
spring.profiles.active=dev
```

**Profile 表达式**:

```java
@Configuration
@Profile({"dev", "test"})  // dev 或 test
public class DevOrTestConfiguration {
    // ...
}

@Configuration
@Profile("!prod")  // 非 prod
public class NonProdConfiguration {
    // ...
}
```

### 4. 请求上下文使用

```java
// 在请求处理开始时设置请求上下文
RequestAttributes attributes = new SimpleRequestAttributes();
RequestContextHolder.setRequestAttributes(attributes);

try {
    // 处理请求
    // Request Scope 和 Session Scope 的 Bean 可以正常工作
} finally {
    // 请求结束时清理
    RequestContextHolder.resetRequestAttributes();
    if (attributes instanceof SimpleRequestAttributes) {
        ((SimpleRequestAttributes) attributes).requestCompleted();
    }
}
```

---

## 🚀 后续优化建议

### 1. Scope 代理支持

- 实现 Scope 代理（ScopedProxyMode）
- 支持在单例 Bean 中注入 Request/Session Scope 的 Bean

### 2. Profile 表达式增强

- 支持复杂表达式（如 `"dev & test"`）
- 支持 Profile 组合逻辑

### 3. 请求上下文集成

- 在 HTTP 请求处理中自动设置请求上下文
- 支持请求上下文的自动清理

---

## 📚 相关文件

### 新增文件

1. `net-framework/net-context/src/main/java/com/dtc/framework/context/request/RequestAttributes.java`
2. `net-framework/net-context/src/main/java/com/dtc/framework/context/request/RequestContextHolder.java`
3. `net-framework/net-context/src/main/java/com/dtc/framework/context/request/SimpleRequestAttributes.java`
4. `net-framework/net-beans/src/main/java/com/dtc/framework/beans/scope/RequestScope.java`
5. `net-framework/net-beans/src/main/java/com/dtc/framework/beans/scope/SessionScope.java`
6. `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/RequestScope.java`
7. `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/SessionScope.java`
8. `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ScopedProxyMode.java`

### 修改文件

1. `net-framework/net-context/src/main/java/com/dtc/framework/context/env/AbstractEnvironment.java`
2. `net-framework/net-context/src/main/java/com/dtc/framework/context/env/StandardEnvironment.java`
3. `net-framework/net-beans/src/main/java/com/dtc/framework/beans/context/ProfileCondition.java`
4. `net-framework/net-beans/src/main/java/com/dtc/framework/beans/factory/support/DefaultListableBeanFactory.java`
5. `net-framework/net-context/src/main/java/com/dtc/framework/context/AnnotationConfigApplicationContext.java`
6. `net-framework/net-context/src/main/java/com/dtc/framework/context/annotation/ClassPathBeanDefinitionScanner.java`

---

**文档版本**: 1.0  
**最后更新**: 2025-12-18  
**维护者**: 框架开发团队
