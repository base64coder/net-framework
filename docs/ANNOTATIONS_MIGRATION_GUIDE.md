# 注解模块迁移指南

## 概述

所有注解已统一迁移到 `framework/annotations` 模块，新的包结构如下：

- `com.dtc.annotations.ioc` - IoC相关注解
- `com.dtc.annotations.web` - Web相关注解  
- `com.dtc.annotations.persistence` - 持久化相关注解
- `com.dtc.annotations.aop` - AOP相关注解

## 导入语句迁移对照表

### IoC 注解

| 旧导入 | 新导入 |
|--------|--------|
| `com.dtc.ioc.annotations.Component` | `com.dtc.annotations.ioc.Component` |
| `com.dtc.ioc.annotations.Service` | `com.dtc.annotations.ioc.Service` |
| `com.dtc.ioc.annotations.Repository` | `com.dtc.annotations.ioc.Repository` |
| `com.dtc.ioc.annotations.Autowired` | `com.dtc.annotations.ioc.Autowired` |
| `com.dtc.ioc.annotations.Value` | `com.dtc.annotations.ioc.Value` |
| `com.dtc.ioc.annotations.PostConstruct` | `com.dtc.annotations.ioc.PostConstruct` |
| `com.dtc.ioc.annotations.PreDestroy` | `com.dtc.annotations.ioc.PreDestroy` |

### Web 注解

| 旧导入 | 新导入 |
|--------|--------|
| `com.dtc.web.annotations.RestController` | `com.dtc.annotations.web.RestController` |
| `com.dtc.web.annotations.RequestMapping` | `com.dtc.annotations.web.RequestMapping` |
| `com.dtc.web.annotations.GetMapping` | `com.dtc.annotations.web.GetMapping` |
| `com.dtc.web.annotations.PostMapping` | `com.dtc.annotations.web.PostMapping` |
| `com.dtc.web.annotations.PutMapping` | `com.dtc.annotations.web.PutMapping` |
| `com.dtc.web.annotations.DeleteMapping` | `com.dtc.annotations.web.DeleteMapping` |
| `com.dtc.web.annotations.RequestBody` | `com.dtc.annotations.web.RequestBody` |
| `com.dtc.web.annotations.ResponseBody` | `com.dtc.annotations.web.ResponseBody` |
| `com.dtc.web.annotations.RequestParam` | `com.dtc.annotations.web.RequestParam` |
| `com.dtc.web.annotations.PathVariable` | `com.dtc.annotations.web.PathVariable` |
| `com.dtc.web.annotations.MessageHandler` | `com.dtc.annotations.web.MessageHandler` |
| `com.dtc.web.annotations.TcpHandler` | `com.dtc.annotations.web.TcpHandler` |
| `com.dtc.web.annotations.UdpHandler` | `com.dtc.annotations.web.UdpHandler` |
| `com.dtc.web.annotations.WebSocketHandler` | `com.dtc.annotations.web.WebSocketHandler` |
| `com.dtc.web.annotations.MqttHandler` | `com.dtc.annotations.web.MqttHandler` |

**注意**：`Service` 和 `Repository` 注解已统一到 `com.dtc.annotations.ioc` 包，不再在 `web` 包中重复定义。

### 持久化注解

| 旧导入 | 新导入 |
|--------|--------|
| `com.dtc.persistence.annotations.Table` | `com.dtc.annotations.persistence.Table` |
| `com.dtc.persistence.annotations.Column` | `com.dtc.annotations.persistence.Column` |
| `com.dtc.persistence.annotations.Id` | `com.dtc.annotations.persistence.Id` |
| `com.dtc.persistence.annotations.OneToOne` | `com.dtc.annotations.persistence.OneToOne` |
| `com.dtc.persistence.annotations.OneToMany` | `com.dtc.annotations.persistence.OneToMany` |
| `com.dtc.persistence.annotations.ManyToOne` | `com.dtc.annotations.persistence.ManyToOne` |
| `com.dtc.persistence.annotations.ManyToMany` | `com.dtc.annotations.persistence.ManyToMany` |
| `com.dtc.persistence.annotations.CascadeType` | `com.dtc.annotations.persistence.CascadeType` |
| `com.dtc.persistence.annotations.FetchType` | `com.dtc.annotations.persistence.FetchType` |

### AOP 注解

| 旧导入 | 新导入 |
|--------|--------|
| `com.dtc.spring.aspects.Aspect` | `com.dtc.annotations.aop.Aspect` |
| `com.dtc.spring.aspects.Before` | `com.dtc.annotations.aop.Before` |
| `com.dtc.spring.aspects.After` | `com.dtc.annotations.aop.After` |
| `com.dtc.spring.aspects.AfterReturning` | `com.dtc.annotations.aop.AfterReturning` |
| `com.dtc.spring.aspects.AfterThrowing` | `com.dtc.annotations.aop.AfterThrowing` |
| `com.dtc.spring.aspects.Around` | `com.dtc.annotations.aop.Around` |
| `com.dtc.spring.aspects.Pointcut` | `com.dtc.annotations.aop.Pointcut` |

**注意**：`JoinPoint` 和 `ProceedingJoinPoint` 接口仍然从 `com.dtc.spring.aspects` 导入，因为它们不是注解。

## Maven 依赖更新

### 旧依赖（已废弃）

```xml
<dependency>
    <groupId>com.dtc</groupId>
    <artifactId>ioc-annotations</artifactId>
    <version>${project.version}</version>
</dependency>
<dependency>
    <groupId>com.dtc</groupId>
    <artifactId>web-annotations</artifactId>
    <version>${project.version}</version>
</dependency>
<dependency>
    <groupId>com.dtc</groupId>
    <artifactId>persistence-annotations</artifactId>
    <version>${project.version}</version>
</dependency>
```

### 新依赖（推荐）

```xml
<dependency>
    <groupId>com.dtc</groupId>
    <artifactId>annotations</artifactId>
    <version>${project.version}</version>
</dependency>
```

## 迁移步骤

1. **更新 Maven 依赖**
   - 在 `pom.xml` 中，将旧的三个依赖替换为一个 `annotations` 依赖

2. **更新导入语句**
   - 使用 IDE 的全局替换功能，或手动更新所有导入语句
   - 参考上面的对照表进行替换

3. **编译测试**
   - 运行 `mvn clean compile` 确保没有编译错误
   - 运行测试确保功能正常

## 向后兼容性

旧的注解模块（`ioc-annotations`、`web-annotations`、`persistence-annotations`）暂时保留，但已标记为废弃。建议尽快迁移到新的统一模块。

## 常见问题

### Q: Service 和 Repository 注解应该从哪里导入？

A: 统一从 `com.dtc.annotations.ioc` 导入，不再从 `web` 包导入。

### Q: 如果同时使用多个注解模块，会有冲突吗？

A: 不会，但建议只使用新的 `annotations` 模块，避免混淆。

### Q: 旧模块什么时候会被删除？

A: 计划在下一个主版本（2.0.0）中删除旧模块。在此之前，旧模块会保留以保持向后兼容。

