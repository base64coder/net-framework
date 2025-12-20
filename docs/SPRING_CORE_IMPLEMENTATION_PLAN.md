# Spring Framework 核心机制实现计划

## 📋 目标

实现 Spring Framework 的核心机制，使框架支持：
- **AOP** - 面向切面编程
- **IOC** - 控制反转（扩展 Guice）
- **Aspect** - 切面支持
- **Beans** - Bean 生命周期管理
- **Context** - 应用上下文
- **SpEL** - Spring Expression Language

## 🏗️ 架构设计

### 模块划分

```
framework/
├── spring-aop/          # AOP 核心模块
├── spring-aspects/      # AspectJ 注解支持
├── spring-beans/        # Bean 管理
├── spring-context/      # 应用上下文
└── spring-expression/   # SpEL 表达式语言
```

### 与现有框架集成

- **Guice 集成**：自研IOC框架实现 Bean 管理，添加 Spring 风格的注解
- **注解驱动**：支持 `@Aspect`, `@Before`, `@After`, `@Around`, `@Pointcut` 等
- **Bean 生命周期**：支持 `@PostConstruct`, `@PreDestroy`, `@DependsOn` 等
- **应用上下文**：提供 `ApplicationContext` 接口，与 Guice `Injector` 集成

## 📦 实现步骤

### 1. Spring AOP 核心模块 (`spring-aop`)

**核心接口：**
- `Advice` - 通知接口
- `Pointcut` - 切点接口
- `Advisor` - 顾问接口
- `MethodInterceptor` - 方法拦截器
- `ProxyFactory` - 代理工厂

**实现类：**
- `JdkDynamicAopProxy` - JDK 动态代理
- `CglibAopProxy` - CGLIB 代理（可选）
- `AspectJExpressionPointcut` - AspectJ 表达式切点

### 2. Spring Aspects 模块 (`spring-aspects`)

**注解支持：**
- `@Aspect` - 标识切面类
- `@Before` - 前置通知
- `@After` - 后置通知
- `@AfterReturning` - 返回后通知
- `@AfterThrowing` - 异常后通知
- `@Around` - 环绕通知
- `@Pointcut` - 切点定义

**处理器：**
- `AspectJAnnotationProcessor` - 注解处理器
- `AspectJAdvisorFactory` - 顾问工厂

### 3. Spring Beans 模块 (`spring-beans`)

**核心接口：**
- `BeanFactory` - Bean 工厂
- `BeanDefinition` - Bean 定义
- `BeanPostProcessor` - Bean 后处理器
- `BeanFactoryPostProcessor` - Bean 工厂后处理器

**实现类：**
- `DefaultListableBeanFactory` - 默认 Bean 工厂
- `BeanDefinitionRegistry` - Bean 定义注册表
- `GuiceBeanFactory` - Guice 集成 Bean 工厂

### 4. Spring Context 模块 (`spring-context`)

**核心接口：**
- `ApplicationContext` - 应用上下文
- `ConfigurableApplicationContext` - 可配置应用上下文
- `ApplicationEventPublisher` - 事件发布器
- `MessageSource` - 消息源

**实现类：**
- `GuiceApplicationContext` - 基于 Guice 的应用上下文
- `AnnotationConfigApplicationContext` - 注解配置应用上下文

### 5. Spring Expression 模块 (`spring-expression`)

**核心接口：**
- `ExpressionParser` - 表达式解析器
- `Expression` - 表达式
- `EvaluationContext` - 求值上下文

**实现类：**
- `SpelExpressionParser` - SpEL 表达式解析器
- `StandardEvaluationContext` - 标准求值上下文

## 🔗 集成方案

### 与 Guice 集成

1. **Bean 管理**：
   - 使用 Guice 的 `Injector` 作为底层 Bean 容器
   - 扩展 `BeanFactory` 接口，委托给 Guice

2. **AOP 代理**：
   - 使用 Guice 的 `AOP` 模块或自定义代理
   - 在 Bean 创建时应用 AOP 代理

3. **生命周期**：
   - 使用 Guice 的 `@PostConstruct` 和 `@PreDestroy` 支持
   - 或自定义生命周期管理

## 📝 使用示例

### AOP 使用示例

```java
@Aspect
@Component
public class LoggingAspect {
    
    @Pointcut("execution(* com.dtc.service.*.*(..))")
    public void serviceMethods() {}
    
    @Before("serviceMethods()")
    public void logBefore(JoinPoint joinPoint) {
        log.info("Before: {}", joinPoint.getSignature());
    }
    
    @Around("serviceMethods()")
    public Object logAround(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.currentTimeMillis();
        Object result = joinPoint.proceed();
        long time = System.currentTimeMillis() - start;
        log.info("Method {} took {} ms", joinPoint.getSignature(), time);
        return result;
    }
}
```

### ApplicationContext 使用示例

```java
@Configuration
public class AppConfig {
    
    @Bean
    public UserService userService() {
        return new UserServiceImpl();
    }
}

// 使用
ApplicationContext context = new AnnotationConfigApplicationContext(AppConfig.class);
UserService userService = context.getBean(UserService.class);
```

### SpEL 使用示例

```java
ExpressionParser parser = new SpelExpressionParser();
Expression exp = parser.parseExpression("'Hello ' + name");
EvaluationContext context = new StandardEvaluationContext();
context.setVariable("name", "World");
String result = exp.getValue(context, String.class);
```

## 🎯 优先级

1. **P0**：Spring AOP 核心 + Aspects 注解支持
2. **P1**：Spring Beans + Context 基础功能
3. **P2**：SpEL 表达式语言
4. **P3**：高级特性（事件、国际化等）

