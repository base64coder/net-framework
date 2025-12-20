# AOP 注解使用指南

## 📋 概述

本框架实现了完整的 AspectJ 风格 AOP 注解支持，参考 Spring Framework 的设计，支持 `@Aspect`、`@Before`、`@After`、`@Around`、`@AfterReturning`、`@AfterThrowing`、`@Pointcut` 等注解。

---

## 🎯 核心注解

### 1. `@Aspect`

标识一个类为切面类。

```java
@Aspect
@Component
public class LoggingAspect {
    // ...
}
```

**属性**：

- `value()`: 切面名称（可选）
- `order()`: 切面优先级（数值越小，优先级越高）

### 2. `@Before`

前置通知，在目标方法执行前执行。

```java
@Before("execution(* com.example.service.*.*(..))")
public void logBefore(JoinPoint joinPoint) {
    log.info("Before method: {}", joinPoint.getSignature());
}
```

### 3. `@After`

后置通知，在目标方法执行后执行（无论是否抛出异常）。

```java
@After("execution(* com.example.service.*.*(..))")
public void logAfter(JoinPoint joinPoint) {
    log.info("After method: {}", joinPoint.getSignature());
}
```

### 4. `@AfterReturning`

返回后通知，在目标方法正常返回后执行。

```java
@AfterReturning(value = "execution(* com.example.service.*.*(..))", returning = "result")
public void logAfterReturning(JoinPoint joinPoint, Object result) {
    log.info("After returning: {}", result);
}
```

**属性**：

- `value()`: 切点表达式
- `returning()`: 返回值参数名（用于在通知方法中获取返回值）

### 5. `@AfterThrowing`

异常后通知，在目标方法抛出异常后执行。

```java
@AfterThrowing(value = "execution(* com.example.service.*.*(..))", throwing = "ex")
public void logAfterThrowing(JoinPoint joinPoint, Throwable ex) {
    log.error("Exception in method: {}", joinPoint.getSignature(), ex);
}
```

**属性**：

- `value()`: 切点表达式
- `throwing()`: 异常参数名（用于在通知方法中获取异常对象）

### 6. `@Around`

环绕通知，在目标方法执行前后都可以执行逻辑，可以控制方法是否执行。

```java
@Around("execution(* com.example.service.*.*(..))")
public Object logAround(ProceedingJoinPoint pjp) throws Throwable {
    log.info("Around: Before method: {}", pjp.getSignature());
    try {
        Object result = pjp.proceed(); // 继续执行目标方法
        log.info("Around: After method: {}, result: {}", pjp.getSignature(), result);
        return result;
    } catch (Throwable ex) {
        log.error("Around: Exception in method: {}", pjp.getSignature(), ex);
        throw ex;
    }
}
```

**注意**：

- 必须使用 `ProceedingJoinPoint` 作为参数类型
- 必须调用 `pjp.proceed()` 来执行目标方法
- 可以修改返回值或抛出异常

### 7. `@Pointcut`

定义可重用的切点表达式。

```java
@Aspect
@Component
public class LoggingAspect {

    @Pointcut("execution(* com.example.service.*.*(..))")
    public void serviceMethods() {}

    @Before("serviceMethods()")
    public void logBefore(JoinPoint joinPoint) {
        // ...
    }
}
```

**属性**：

- `value()`: 切点表达式
- `name()`: 切点名称（可选）

---

## 📝 切点表达式

### 支持的切点原语

框架支持以下 AspectJ 切点原语：

- `execution`: 方法执行切点
- `args`: 参数匹配
- `within`: 类型匹配
- `this`: 代理对象匹配
- `target`: 目标对象匹配
- `@annotation`: 注解匹配
- `@within`: 类级别注解匹配
- `@args`: 参数注解匹配
- `@target`: 目标对象注解匹配

### 常用切点表达式示例

```java
// 匹配所有 public 方法
execution(public * *(..))

// 匹配指定包下的所有方法
execution(* com.example.service.*.*(..))

// 匹配指定类的所有方法
execution(* com.example.service.UserService.*(..))

// 匹配指定方法
execution(* com.example.service.UserService.getUser(..))

// 匹配带指定注解的方法
@annotation(com.example.annotation.Logged)

// 匹配指定类型的所有方法
within(com.example.service.*)

// 组合切点（AND）
execution(* com.example.service.*.*(..)) && @annotation(com.example.annotation.Logged)

// 组合切点（OR）
execution(* com.example.service.*.*(..)) || execution(* com.example.controller.*.*(..))
```

---

## 🔧 完整示例

### 示例 1：日志切面

```java
package com.example.aop;

import com.dtc.annotations.aop.*;
import com.dtc.annotations.ioc.Component;
import com.dtc.framework.aop.aspectj.JoinPoint;
import com.dtc.framework.aop.aspectj.ProceedingJoinPoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Aspect
@Component
public class LoggingAspect {

    private static final Logger log = LoggerFactory.getLogger(LoggingAspect.class);

    @Pointcut("execution(* com.example.service.*.*(..))")
    public void serviceMethods() {}

    @Before("serviceMethods()")
    public void logBefore(JoinPoint joinPoint) {
        log.info("Before: {}", joinPoint.getSignature());
    }

    @After("serviceMethods()")
    public void logAfter(JoinPoint joinPoint) {
        log.info("After: {}", joinPoint.getSignature());
    }

    @AfterReturning(value = "serviceMethods()", returning = "result")
    public void logAfterReturning(JoinPoint joinPoint, Object result) {
        log.info("After returning: {} -> {}", joinPoint.getSignature(), result);
    }

    @AfterThrowing(value = "serviceMethods()", throwing = "ex")
    public void logAfterThrowing(JoinPoint joinPoint, Throwable ex) {
        log.error("After throwing: {}", joinPoint.getSignature(), ex);
    }

    @Around("serviceMethods()")
    public Object logAround(ProceedingJoinPoint pjp) throws Throwable {
        long start = System.currentTimeMillis();
        try {
            Object result = pjp.proceed();
            long duration = System.currentTimeMillis() - start;
            log.info("Around: {} executed in {}ms", pjp.getSignature(), duration);
            return result;
        } catch (Throwable ex) {
            long duration = System.currentTimeMillis() - start;
            log.error("Around: {} failed after {}ms", pjp.getSignature(), duration, ex);
            throw ex;
        }
    }
}
```

### 示例 2：性能监控切面

```java
@Aspect
@Component
public class PerformanceAspect {

    @Around("execution(* com.example.service.*.*(..))")
    public Object measurePerformance(ProceedingJoinPoint pjp) throws Throwable {
        long start = System.nanoTime();
        try {
            return pjp.proceed();
        } finally {
            long duration = System.nanoTime() - start;
            if (duration > 1_000_000_000) { // 超过 1 秒
                log.warn("Slow method: {} took {}ms", pjp.getSignature(), duration / 1_000_000);
            }
        }
    }
}
```

### 示例 3：事务切面

```java
@Aspect
@Component
public class TransactionAspect {

    @Around("@annotation(com.example.annotation.Transactional)")
    public Object manageTransaction(ProceedingJoinPoint pjp) throws Throwable {
        // 开始事务
        beginTransaction();
        try {
            Object result = pjp.proceed();
            // 提交事务
            commitTransaction();
            return result;
        } catch (Throwable ex) {
            // 回滚事务
            rollbackTransaction();
            throw ex;
        }
    }
}
```

---

## 🎯 通知执行顺序

当多个通知匹配同一个方法时，执行顺序如下：

1. **@Around** (开始)
2. **@Before**
3. 目标方法执行
4. **@AfterReturning** (如果正常返回)
5. **@AfterThrowing** (如果抛出异常)
6. **@After** (无论是否异常)
7. **@Around** (结束)

**注意**：`@After` 在 `finally` 块中执行，所以会在 `@AfterReturning` 和 `@AfterThrowing` 之后执行。

---

## 🔍 JoinPoint 和 ProceedingJoinPoint

### JoinPoint 接口

所有通知方法都可以使用 `JoinPoint` 参数：

```java
public interface JoinPoint {
    Method getMethod();        // 获取目标方法
    Object[] getArgs();        // 获取方法参数
    Object getThis();          // 获取代理对象
    Object getTarget();        // 获取目标对象
    String getSignature();     // 获取方法签名
    String getKind();          // 获取连接点类型
}
```

### ProceedingJoinPoint 接口

`@Around` 通知必须使用 `ProceedingJoinPoint`：

```java
public interface ProceedingJoinPoint extends JoinPoint {
    Object proceed() throws Throwable;                    // 继续执行目标方法
    Object proceed(Object[] args) throws Throwable;      // 使用新参数继续执行
}
```

---

## ⚙️ 配置

AOP 注解支持已通过 `AopModule` 自动配置：

```java
// AopModule 会自动注册：
// - InterceptorRegistry
// - AopProxyPostProcessor
// - AspectJAnnotationProcessor
```

无需额外配置，框架会自动扫描所有 `@Aspect` 注解的类并创建 Advisor。

---

## 📊 与 Spring 的对比

| 特性                | Spring Framework | 本框架          |
| ------------------- | ---------------- | --------------- |
| **@Aspect**         | ✅ 支持          | ✅ 支持         |
| **@Before**         | ✅ 支持          | ✅ 支持         |
| **@After**          | ✅ 支持          | ✅ 支持         |
| **@Around**         | ✅ 支持          | ✅ 支持         |
| **@AfterReturning** | ✅ 支持          | ✅ 支持         |
| **@AfterThrowing**  | ✅ 支持          | ✅ 支持         |
| **@Pointcut**       | ✅ 支持          | ✅ 支持         |
| **切点表达式**      | ✅ 完整支持      | ✅ 支持主要原语 |
| **参数绑定**        | ✅ 完整支持      | ⚠️ 基础支持     |
| **JoinPointMatch**  | ✅ 支持          | ❌ 未实现       |

---

## 🎨 最佳实践

### 1. 切面类必须是 Bean

```java
@Aspect
@Component  // 或 @Service, @Repository
public class LoggingAspect {
    // ...
}
```

### 2. 使用 @Pointcut 定义可重用切点

```java
@Aspect
@Component
public class LoggingAspect {

    @Pointcut("execution(* com.example.service.*.*(..))")
    public void serviceMethods() {}

    @Before("serviceMethods()")
    public void logBefore(JoinPoint joinPoint) {
        // ...
    }
}
```

### 3. 合理使用通知类型

- **@Before**: 参数验证、日志记录、权限检查
- **@After**: 资源清理、日志记录
- **@AfterReturning**: 结果处理、日志记录
- **@AfterThrowing**: 异常处理、日志记录
- **@Around**: 性能监控、事务管理、缓存

### 4. 注意通知执行顺序

多个切面匹配同一方法时，使用 `@Aspect` 的 `order()` 属性控制优先级：

```java
@Aspect(order = 1)  // 数值越小，优先级越高
@Component
public class FirstAspect {
    // ...
}

@Aspect(order = 2)
@Component
public class SecondAspect {
    // ...
}
```

---

## 🚀 实现细节

### 核心组件

1. **AspectJAnnotationProcessor**: 扫描和解析 `@Aspect` 类
2. **AspectJAdvisorFactory**: 创建 Advisor
3. **AspectJExpressionPointcut**: 解析切点表达式
4. **各种 Advice 实现**: `AspectJMethodBeforeAdvice`, `AspectJAroundAdvice` 等

### 工作流程

1. 容器启动时，`AspectJAnnotationProcessor` 扫描所有 Bean
2. 发现 `@Aspect` 注解的类，使用 `AspectJAdvisorFactory` 解析
3. 为每个通知方法创建 `Advisor` 并注册到 `InterceptorRegistry`
4. `AopProxyPostProcessor` 为匹配的 Bean 创建代理
5. 方法调用时，代理根据切点表达式匹配并执行通知

---

## 📚 相关文档

- [注解清单](ANNOTATION_INVENTORY.md) - 所有注解的使用状态
- [AOP 框架设计](docs/AOP_FRAMEWORK_DESIGN.md) - AOP 框架架构说明

---

_最后更新: 2025.12.17_
