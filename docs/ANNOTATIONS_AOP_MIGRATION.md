# AOP 注解迁移说明

## 迁移内容

已将 `spring-aspects` 模块中的 AOP 注解迁移到统一的 `annotations` 模块。

### 迁移的注解（7个）

| 旧包路径 | 新包路径 |
|---------|---------|
| `com.dtc.spring.aspects.Aspect` | `com.dtc.annotations.aop.Aspect` |
| `com.dtc.spring.aspects.Before` | `com.dtc.annotations.aop.Before` |
| `com.dtc.spring.aspects.After` | `com.dtc.annotations.aop.After` |
| `com.dtc.spring.aspects.AfterReturning` | `com.dtc.annotations.aop.AfterReturning` |
| `com.dtc.spring.aspects.AfterThrowing` | `com.dtc.annotations.aop.AfterThrowing` |
| `com.dtc.spring.aspects.Around` | `com.dtc.annotations.aop.Around` |
| `com.dtc.spring.aspects.Pointcut` | `com.dtc.annotations.aop.Pointcut` |

### 保留的接口（2个）

以下接口保留在 `spring-aspects` 模块中，因为它们不是注解：

- `com.dtc.spring.aspects.JoinPoint` - 连接点接口
- `com.dtc.spring.aspects.ProceedingJoinPoint` - 可执行的连接点接口

## 新的包结构

```
com.dtc.annotations
├── ioc/              # IoC相关注解 (7个)
├── web/              # Web相关注解 (15个)
├── persistence/      # 持久化相关注解 (9个)
└── aop/              # AOP相关注解 (7个) ✨ 新增
```

## 使用示例

### 迁移前
```java
import com.dtc.spring.aspects.Aspect;
import com.dtc.spring.aspects.Before;

@Aspect
public class LoggingAspect {
    @Before("execution(* com.dtc.service.*.*(..))")
    public void beforeMethod() {
        // ...
    }
}
```

### 迁移后
```java
import com.dtc.annotations.aop.Aspect;
import com.dtc.annotations.aop.Before;

@Aspect
public class LoggingAspect {
    @Before("execution(* com.dtc.service.*.*(..))")
    public void beforeMethod() {
        // ...
    }
}
```

## 注意事项

1. **接口保持不变**：`JoinPoint` 和 `ProceedingJoinPoint` 接口仍然从 `com.dtc.spring.aspects` 导入
2. **注解统一管理**：所有 AOP 注解现在都在 `com.dtc.annotations.aop` 包下
3. **依赖关系**：`spring-aspects` 模块仍然依赖 `annotations` 模块以使用 AOP 注解

