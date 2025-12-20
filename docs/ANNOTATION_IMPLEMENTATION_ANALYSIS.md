# 框架注解实现详细分析报告

## 📋 概述

本文档详细分析当前框架中所有注解的实现机制，按照三层模型（API 层、抽象模型层、容器执行层）进行架构分析，并检查各个核心功能的实现状态。

**最后更新**: 2025.12.17

**更新日志**:

- 2025.12.17: 新增 DSL 表达式模块的配置属性访问和规则引擎函数支持

---

## 🏗️ 三层架构模型

```
┌───────────────┐
│  API 层        │  JSR-330 / 自定义注解
│  (@Inject)    │  @Component, @Autowired, @Value 等
└───────▲───────┘
        │ 解析
┌───────┴───────┐
│  抽象模型层    │  BeanDefinition / InjectionPoint
│  (核心)       │  AnnotatedBeanDefinition
└───────▲───────┘
        │ 执行
┌───────┴───────┐
│  容器执行层    │  实例化 / 生命周期 / AOP
│               │  DefaultListableBeanFactory
└───────────────┘
```

---

## 一、API 层：注解定义

### 1.1 IoC 容器注解 (7 个)

#### 1.1.1 `@Component`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Component.java`
- **用途**: 标识一个类为容器管理的组件
- **元注解**: `@Target(ElementType.TYPE)`, `@Retention(RetentionPolicy.RUNTIME)`
- **属性**: `value()` - Bean 名称（可选）

#### 1.1.2 `@Service`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Service.java`
- **用途**: 标识服务层组件（继承自 `@Component`）
- **元注解**: `@Component`

#### 1.1.3 `@Repository`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Repository.java`
- **用途**: 标识数据访问层组件（继承自 `@Component`）
- **元注解**: `@Component`

#### 1.1.4 `@Autowired`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Autowired.java`
- **用途**: 自动注入依赖（字段、构造器、方法）
- **属性**: `required()` - 是否必需（默认 true）

#### 1.1.5 `@Value`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Value.java`
- **用途**: 注入配置值或表达式
- **属性**: `value()` - 配置键或表达式（如 `${app.name}` 或 `#{beanName.method()}`）

#### 1.1.6 `@PostConstruct`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/PostConstruct.java`
- **用途**: 标识初始化方法（Bean 创建后调用）
- **JSR-250 兼容**: 是

#### 1.1.7 `@PreDestroy`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/PreDestroy.java`
- **用途**: 标识销毁方法（Bean 销毁前调用）
- **JSR-250 兼容**: 是

### 1.2 Web 框架注解 (17 个)

#### 1.2.1 `@RestController`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/RestController.java`
- **用途**: 标识 REST 控制器类
- **元注解**: `@Component`

#### 1.2.2 `@RequestMapping`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/RequestMapping.java`
- **用途**: 映射 HTTP 请求路径
- **属性**: `value()`, `method()`, `params()`, `headers()`

#### 1.2.3 `@GetMapping`, `@PostMapping`, `@PutMapping`, `@DeleteMapping`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/`
- **用途**: HTTP 方法特定的映射注解
- **元注解**: `@RequestMapping`

#### 1.2.4 `@PathVariable`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/PathVariable.java`
- **用途**: 绑定路径变量
- **属性**: `value()` - 路径变量名

#### 1.2.5 `@RequestParam`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/RequestParam.java`
- **用途**: 绑定查询参数
- **属性**: `value()`, `required()`, `defaultValue()`

#### 1.2.6 `@RequestBody`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/RequestBody.java`
- **用途**: 绑定请求体（JSON）

#### 1.2.7 `@ResponseBody`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/ResponseBody.java`
- **用途**: 标识方法返回值为响应体

#### 1.2.8 `@ControllerAdvice`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/ControllerAdvice.java`
- **用途**: 标识全局异常处理器类

#### 1.2.9 `@ExceptionHandler`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/ExceptionHandler.java`
- **用途**: 标识异常处理方法
- **属性**: `value()` - 异常类型数组

#### 1.2.10 `@MessageHandler`, `@TcpHandler`, `@UdpHandler`, `@WebSocketHandler`, `@MqttHandler`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/`
- **用途**: 标识消息处理器类和方法

### 1.3 AOP 注解 (7 个)

#### 1.3.1 `@Aspect`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/aop/Aspect.java`
- **用途**: 标识切面类
- **元注解**: `@Component`
- **属性**: `value()` - 切面名称, `order()` - 优先级

#### 1.3.2 `@Pointcut`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/aop/Pointcut.java`
- **用途**: 定义可重用的切点表达式
- **属性**: `value()` - 切点表达式

#### 1.3.3 `@Before`, `@After`, `@Around`, `@AfterReturning`, `@AfterThrowing`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/aop/`
- **用途**: 各种通知类型
- **属性**: `value()` - 切点表达式, `returning()`, `throwing()`

### 1.4 自动配置注解 (2 个)

#### 1.4.1 `@AutoConfiguration`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/autoconfigure/AutoConfiguration.java`
- **用途**: 标识自动配置类
- **属性**: `before()`, `after()`, `beforeName()`, `afterName()`

#### 1.4.2 `@EnableAutoConfiguration`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/autoconfigure/EnableAutoConfiguration.java`
- **用途**: 启用自动配置
- **属性**: `exclude()`, `excludeName()`

### 1.5 条件注解 (6 个)

#### 1.5.1 `@Conditional`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/condition/Conditional.java`
- **用途**: 通用条件注解
- **属性**: `value()` - Condition 实现类数组

#### 1.5.2 `@ConditionalOnClass`

- **位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ConditionalOnClass.java`
- **用途**: 类路径中存在指定类时生效
- **元注解**: `@Conditional(OnClassCondition.class)`

#### 1.5.3 `@ConditionalOnMissingClass`

- **位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ConditionalOnMissingClass.java`
- **用途**: 类路径中不存在指定类时生效
- **元注解**: `@Conditional(OnMissingClassCondition.class)`

#### 1.5.4 `@ConditionalOnBean`

- **位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ConditionalOnBean.java`
- **用途**: 容器中存在指定 Bean 时生效
- **元注解**: `@Conditional(OnBeanCondition.class)`

#### 1.5.5 `@ConditionalOnMissingBean`

- **位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ConditionalOnMissingBean.java`
- **用途**: 容器中不存在指定 Bean 时生效
- **元注解**: `@Conditional(OnMissingBeanCondition.class)`

#### 1.5.6 `@ConditionalOnProperty`

- **位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ConditionalOnProperty.java`
- **用途**: 配置属性满足条件时生效
- **元注解**: `@Conditional(OnPropertyCondition.class)`
- **属性**: `name()`, `prefix()`, `havingValue()`, `matchIfMissing()`

### 1.6 上下文注解 (1 个)

#### 1.6.1 `@ComponentScan`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/context/ComponentScan.java`
- **用途**: 配置组件扫描的基础包
- **属性**: `basePackages()`, `basePackageClasses()`, `useDefaultFilters()`, `includeFilters()`, `excludeFilters()`

### 1.7 Profile 注解 (1 个)

#### 1.7.1 `@Profile`

- **位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/Profile.java`
- **用途**: 指定 Bean 在特定 Profile 下生效
- **元注解**: `@Conditional(ProfileCondition.class)`
- **属性**: `value()` - Profile 名称数组

### 1.8 JSR-330 标准注解支持

#### 1.8.1 `@Inject` (JSR-330)

- **支持**: ✅ 已实现
- **实现位置**: `DefaultListableBeanFactory.findInjectionPoints()`
- **说明**: 支持字段注入，与 `@Autowired` 等价

#### 1.8.2 `@Named` (JSR-330)

- **支持**: ✅ 已实现
- **实现位置**: `DefaultListableBeanFactory.resolveDependency()`
- **说明**: 用于指定 Bean 名称

#### 1.8.3 `@Singleton` (JSR-330)

- **支持**: ✅ 已实现
- **实现位置**: `BeanDefinition.scope` 处理
- **说明**: 标识单例 Bean

---

## 二、抽象模型层：元数据抽象

### 2.1 BeanDefinition

**位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/factory/config/BeanDefinition.java`

**核心属性**:

```java
public class BeanDefinition {
    private String beanClassName;        // Bean类名
    private Class<?> beanClass;          // Bean类
    private String scope;                // 作用域（singleton/prototype）
    private boolean lazyInit;             // 是否懒加载
    private boolean primary;              // 是否主Bean
    private String factoryBeanName;       // 工厂Bean名称
    private String factoryMethodName;     // 工厂方法名称
    private String initMethodName;        // 初始化方法名
    private String destroyMethodName;     // 销毁方法名
    private List<String> dependsOn;       // 依赖的Bean名称
    private List<PropertyPropertyValue> propertyValues; // 属性值
}
```

**功能**:

- ✅ 存储 Bean 的完整元数据
- ✅ 支持工厂方法创建（`@Bean`）
- ✅ 支持生命周期方法配置
- ✅ 支持依赖关系声明

### 2.2 AnnotatedBeanDefinition

**位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/factory/config/AnnotatedBeanDefinition.java`

**核心属性**:

```java
public class AnnotatedBeanDefinition extends BeanDefinition {
    private AnnotationMetadata metadata;  // 注解元数据（ASM读取）
}
```

**功能**:

- ✅ 基于 ASM 读取注解元数据，不加载类
- ✅ 延迟类加载，提升性能
- ✅ 支持条件装配检查

### 2.3 InjectionPoint（依赖注入点）

**位置**: `DefaultListableBeanFactory.InjectionPoint` (内部类)

**核心属性**:

```java
private static class InjectionPoint {
    final FieldAccessor accessor;        // 字段访问器（ByteBuddy生成）
    final Class<?> type;                 // 字段类型
    final Type genericType;               // 泛型类型
    final Annotation[] annotations;      // 字段上的注解
    final boolean nullable;               // 是否可空
}
```

**功能**:

- ✅ 抽象依赖注入点
- ✅ 支持类型和泛型信息
- ✅ 支持注解元数据
- ✅ 高性能字段访问（ByteBuddy）

**缓存机制**:

```java
// 注入元数据缓存 (Class -> List<InjectionPoint>)
private final Map<Class<?>, List<InjectionPoint>> injectionMetadataCache = new ConcurrentHashMap<>();
```

### 2.4 AnnotationMetadata

**位置**: `net-framework/net-context/src/main/java/com/dtc/framework/context/type/AnnotationMetadata.java`

**功能**:

- ✅ 基于 ASM 读取注解信息
- ✅ 不加载类，只读取元数据
- ✅ 支持注解属性解析

---

## 三、容器执行层：注解扫描、解析和实现

### 3.1 注解扫描机制

#### 3.1.1 ClassPathScanningCandidateComponentProvider

**位置**: `net-framework/net-context/src/main/java/com/dtc/framework/context/annotation/ClassPathScanningCandidateComponentProvider.java`

**核心流程**:

```java
public Set<AnnotatedBeanDefinition> findCandidateComponents(String basePackage) {
    // 1. 优先读取索引文件（如果存在）
    ComponentIndexReader indexReader = new ComponentIndexReader();
    if (indexReader.hasIndexFile()) {
        // 从索引文件读取组件名称
        Set<String> indexedClasses = indexReader.readComponentNames(basePackage);
        // 创建BeanDefinition（不加载类）
        for (String className : indexedClasses) {
            AnnotatedBeanDefinition candidate = createBeanDefinitionFromClassName(className);
            if (isCandidateComponent(candidate)) {
                candidates.add(candidate);
            }
        }
    }

    // 2. Fallback to ASM scanning（不加载类）
    // 扫描类路径，使用ASM读取注解元数据
    scanDirectory(directory, basePackage, candidates);
    scanJar(resource, basePackage, candidates);

    return candidates;
}
```

**特点**:

- ✅ 完全基于 ASM，不加载类
- ✅ 支持索引文件加速扫描
- ✅ 延迟类加载，提升启动性能
- ✅ 支持包含/排除过滤器

#### 3.1.2 扫描的注解类型

**默认扫描的注解**:

- `@Component` 及其派生注解（`@Service`, `@Repository`, `@RestController`）
- `@Configuration`

**扫描器配置**:

```java
public ClassPathScanningCandidateComponentProvider(boolean useDefaultFilters) {
    if (useDefaultFilters) {
        addIncludeFilter(new AnnotationTypeFilter(Component.class));
        addIncludeFilter(new AnnotationTypeFilter(Configuration.class));
    }
}
```

### 3.2 注解解析机制

#### 3.2.1 BeanDefinition 创建

**位置**: `ClassPathScanningCandidateComponentProvider.createBeanDefinition()`

**流程**:

```java
private AnnotatedBeanDefinition createBeanDefinition(MetadataReader metadataReader) {
    AnnotatedBeanDefinition bd = new AnnotatedBeanDefinition();

    // 获取类名（通过ASM读取，不加载类）
    String className = metadataReader.getClassMetadata().getClassName();
    bd.setBeanClassName(className);

    // 设置元数据（通过ASM读取，不加载类）
    bd.setMetadata(metadataReader.getAnnotationMetadata());

    // 注意：不在这里加载类
    // 类将在真正需要时（如实例化时）才加载
    return bd;
}
```

#### 3.2.2 依赖注入点解析

**位置**: `DefaultListableBeanFactory.findInjectionPoints()`

**流程**:

```java
private List<InjectionPoint> findInjectionPoints(Class<?> clazz) {
    List<InjectionPoint> points = new ArrayList<>();
    Class<?> current = clazz;

    // 遍历类层次结构
    while (current != null && current != Object.class) {
        for (Field field : current.getDeclaredFields()) {
            // 检查是否有 @Inject 或 @Value 注解
            boolean isInjectionPoint = false;
            if (field.isAnnotationPresent(Inject.class)) {
                isInjectionPoint = true;
            } else if (field.isAnnotationPresent(Value.class)) {
                isInjectionPoint = true;
            }

            if (isInjectionPoint) {
                // 生成字段访问器（ByteBuddy）
                FieldAccessor accessor = accessorGenerator.getFieldAccessor(field);

                // 检查是否可空
                boolean isNullable = field.isAnnotationPresent(Nullable.class);

                // 创建注入点
                points.add(new InjectionPoint(accessor, field.getType(),
                    field.getGenericType(), field.getAnnotations(), isNullable));
            }
        }
        current = current.getSuperclass();
    }
    return points;
}
```

**支持的注入注解**:

- ✅ `@Inject` (JSR-330)
- ✅ `@Autowired` (自定义，等价于@Inject)
- ✅ `@Value` (配置值注入)

### 3.3 注解实现机制

#### 3.3.1 依赖注入实现

**位置**: `DefaultListableBeanFactory.populateBean()`

**流程**:

```java
private void populateBean(String beanName, BeanDefinition bd, Object instance) {
    Class<?> beanClass = instance.getClass();

    // 获取或计算注入点（缓存优化）
    List<InjectionPoint> injectionPoints =
        injectionMetadataCache.computeIfAbsent(beanClass, this::findInjectionPoints);

    // 执行注入
    for (InjectionPoint point : injectionPoints) {
        Object value = resolveDependency(point);
        if (value != null) {
            point.accessor.set(instance, value);  // 高性能字段设置
        }
    }
}
```

**依赖解析**:

```java
private Object resolveDependency(InjectionPoint point) {
    // 1. 检查 @Value 注解
    for (Annotation ann : point.annotations) {
        if (ann instanceof Value) {
            Value valueAnno = (Value) ann;
            String expression = valueAnno.value();

            // 解析配置值或表达式
            if (expression.startsWith("${")) {
                // 配置属性解析
                return resolvePropertyValue(expression);
            } else if (expression.startsWith("#{")) {
                // DSL表达式解析
                return resolveDslExpression(expression, point.type);
            }
        }
    }

    // 2. 类型匹配查找Bean
    return resolveSingleBean(point);
}
```

**特点**:

- ✅ **容器级 DI**：基于 BeanDefinition 和 InjectionPoint，不依赖反射语法
- ✅ 高性能字段访问（ByteBuddy 生成访问器）
- ✅ 支持配置值注入（`${...}`）
- ✅ 支持 DSL 表达式（`#{...}`）
- ✅ 注入元数据缓存

#### 3.3.1.1 DSL 表达式增强功能（2025.12.17 新增）

**配置属性访问支持**:

框架在 `net-framework/net-expression` 模块中新增了配置属性访问功能，允许在 DSL 表达式中直接访问配置属性。

**实现位置**:

- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/functions/BuiltinFunctions.GET_PROPERTY`
- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/support/SimpleEvaluationContext.java`

**支持的函数**:

1. **`GetProperty(key)`** - 获取配置属性值

   ```java
   @Value("#{GetProperty('app.name')}")
   private String appName;
   ```

2. **`GetProperty(key, defaultValue)`** - 获取配置属性值，如果不存在返回默认值
   ```java
   @Value("#{GetProperty('app.version', '1.0.0')}")
   private String appVersion;
   ```

**集成方式**:

`SimpleEvaluationContext` 现在支持 `StringValueResolver`，可以通过反射调用配置解析器：

```java
// 在 DefaultListableBeanFactory 中设置
SimpleEvaluationContext context = new SimpleEvaluationContext();
context.setStringValueResolver(stringValueResolver); // 注入配置解析器
```

**规则引擎函数**:

框架新增了完整的规则引擎函数库，支持复杂的条件判断和集合操作。

**实现位置**:

- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/functions/BuiltinFunctions.RuleEngine`

**支持的函数**:

1. **`All(rule1, rule2, ...)`** - 全部匹配

   ```java
   @Value("#{All(Ge(@user.age, 18), Eq(@user.status, 'active'))}")
   private Boolean isEligible;
   ```

2. **`Any(rule1, rule2, ...)`** - 任意匹配

   ```java
   @Value("#{Any(Eq(@user.role, 'admin'), Eq(@user.role, 'manager'))}")
   private Boolean hasPermission;
   ```

3. **`None(rule1, rule2, ...)`** - 全部不匹配

   ```java
   @Value("#{None(Eq(@user.status, 'banned'), Eq(@user.status, 'suspended'))}")
   private Boolean isActive;
   ```

4. **`Count(collection)`** / **`Size(collection)`** - 计数

   ```java
   @Value("#{Count(@user.orders)}")
   private Integer orderCount;
   ```

5. **`In(value, collection)`** - 包含判断

   ```java
   @Value("#{In(@user.role, ['admin', 'manager', 'user'])}")
   private Boolean isValidRole;
   ```

6. **`Between(value, min, max)`** - 范围判断

   ```java
   @Value("#{Between(@user.age, 18, 65)}")
   private Boolean isWorkingAge;
   ```

7. **`Match(str, pattern)`** - 正则匹配
   ```java
   @Value("#{Match(@user.email, '^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$')}")
   private Boolean isValidEmail;
   ```

**函数注册**:

所有新函数已注册到 `BuiltinFunctions.getAllFunctions()` 中：

```java
// 配置属性访问
functions.put("GetProperty", GET_PROPERTY);

// 规则引擎函数
functions.put("All", RuleEngine.ALL);
functions.put("Any", RuleEngine.ANY);
functions.put("None", RuleEngine.NONE);
functions.put("Count", RuleEngine.COUNT);
functions.put("Size", RuleEngine.SIZE);
functions.put("In", RuleEngine.IN);
functions.put("Between", RuleEngine.BETWEEN);
functions.put("Match", RuleEngine.MATCH);
```

**使用场景**:

1. **条件装配增强**: 在 `@ConditionalOnProperty` 等条件注解中使用更复杂的表达式
2. **配置验证**: 在 `@Value` 注解中使用规则引擎函数进行配置验证
3. **动态路由**: 在路由规则中使用规则引擎函数进行条件判断
4. **业务规则**: 在业务逻辑中使用规则引擎函数进行复杂条件判断

**DSL 表达式增强功能**（2025.12.17 新增）:

#### 3.3.1.1 DSL 表达式增强功能（2025.12.17 新增）

**配置属性访问支持**:

框架在 `net-framework/net-expression` 模块中新增了配置属性访问功能，允许在 DSL 表达式中直接访问配置属性。

**实现位置**:

- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/functions/BuiltinFunctions.GET_PROPERTY`
- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/support/SimpleEvaluationContext.java`

**支持的函数**:

1. **`GetProperty(key)`** - 获取配置属性值

   ```java
   @Value("#{GetProperty('app.name')}")
   private String appName;
   ```

2. **`GetProperty(key, defaultValue)`** - 获取配置属性值，如果不存在返回默认值
   ```java
   @Value("#{GetProperty('app.version', '1.0.0')}")
   private String appVersion;
   ```

**集成方式**:

`SimpleEvaluationContext` 现在支持 `StringValueResolver`，可以通过反射调用配置解析器：

```java
// 在 DefaultListableBeanFactory 中设置
SimpleEvaluationContext context = new SimpleEvaluationContext();
context.setStringValueResolver(stringValueResolver); // 注入配置解析器
```

**规则引擎函数**:

框架新增了完整的规则引擎函数库，支持复杂的条件判断和集合操作。

**实现位置**:

- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/functions/BuiltinFunctions.RuleEngine`

**支持的函数**:

1. **`All(rule1, rule2, ...)`** - 全部匹配

   ```java
   @Value("#{All(Ge(@user.age, 18), Eq(@user.status, 'active'))}")
   private Boolean isEligible;
   ```

2. **`Any(rule1, rule2, ...)`** - 任意匹配

   ```java
   @Value("#{Any(Eq(@user.role, 'admin'), Eq(@user.role, 'manager'))}")
   private Boolean hasPermission;
   ```

3. **`None(rule1, rule2, ...)`** - 全部不匹配

   ```java
   @Value("#{None(Eq(@user.status, 'banned'), Eq(@user.status, 'suspended'))}")
   private Boolean isActive;
   ```

4. **`Count(collection)`** / **`Size(collection)`** - 计数

   ```java
   @Value("#{Count(@user.orders)}")
   private Integer orderCount;
   ```

5. **`In(value, collection)`** - 包含判断

   ```java
   @Value("#{In(@user.role, ['admin', 'manager', 'user'])}")
   private Boolean isValidRole;
   ```

6. **`Between(value, min, max)`** - 范围判断

   ```java
   @Value("#{Between(@user.age, 18, 65)}")
   private Boolean isWorkingAge;
   ```

7. **`Match(str, pattern)`** - 正则匹配
   ```java
   @Value("#{Match(@user.email, '^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$')}")
   private Boolean isValidEmail;
   ```

**函数注册**:

所有新函数已注册到 `BuiltinFunctions.getAllFunctions()` 中：

```java
// 配置属性访问
functions.put("GetProperty", GET_PROPERTY);

// 规则引擎函数
functions.put("All", RuleEngine.ALL);
functions.put("Any", RuleEngine.ANY);
functions.put("None", RuleEngine.NONE);
functions.put("Count", RuleEngine.COUNT);
functions.put("Size", RuleEngine.SIZE);
functions.put("In", RuleEngine.IN);
functions.put("Between", RuleEngine.BETWEEN);
functions.put("Match", RuleEngine.MATCH);
```

**使用场景**:

1. **条件装配增强**: 在 `@ConditionalOnProperty` 等条件注解中使用更复杂的表达式
2. **配置验证**: 在 `@Value` 注解中使用规则引擎函数进行配置验证
3. **动态路由**: 在路由规则中使用规则引擎函数进行条件判断
4. **业务规则**: 在业务逻辑中使用规则引擎函数进行复杂条件判断

#### 3.3.2 Bean 生命周期实现

**位置**: `DefaultListableBeanFactory.initializeBean()`

**流程**:

```java
private Object initializeBean(String beanName, Object bean, BeanDefinition bd) {
    Object wrappedBean = bean;

    // 1. PostProcessBeforeInitialization
    for (BeanPostProcessor processor : beanPostProcessors) {
        wrappedBean = processor.postProcessBeforeInitialization(wrappedBean, beanName);
        if (wrappedBean == null) return null;
    }

    // 2. init-method（包括@PostConstruct）
    invokeInitMethods(beanName, wrappedBean, bd);

    // 3. PostProcessAfterInitialization（AOP代理通常在这里生成）
    for (BeanPostProcessor processor : beanPostProcessors) {
        wrappedBean = processor.postProcessAfterInitialization(wrappedBean, beanName);
        if (wrappedBean == null) return null;
    }

    return wrappedBean;
}
```

**@PostConstruct 实现**:

```java
private void invokeInitMethods(String unused, Object bean, BeanDefinition bd) throws Exception {
    // 1. 调用 @PostConstruct 方法
    Class<?> clazz = bean.getClass();
    while (clazz != null && clazz != Object.class) {
        for (Method method : clazz.getDeclaredMethods()) {
            if (method.isAnnotationPresent(PostConstruct.class)) {
                ReflectionUtils.invokeMethod(bean, method);
            }
        }
        clazz = clazz.getSuperclass();
    }

    // 2. 调用 init-method
    if (bd.getInitMethodName() != null && !bd.getInitMethodName().isEmpty()) {
        Method initMethod = bean.getClass().getMethod(bd.getInitMethodName());
        ReflectionUtils.invokeMethod(bean, initMethod);
    }
}
```

**@PreDestroy 实现**:

```java
public void invokeDestroyMethods(String beanName, Object bean, BeanDefinition bd) {
    // 1. 调用 @PreDestroy 方法
    Class<?> clazz = bean.getClass();
    while (clazz != null && clazz != Object.class) {
        for (Method method : clazz.getDeclaredMethods()) {
            if (method.isAnnotationPresent(PreDestroy.class)) {
                ReflectionUtils.invokeMethod(bean, method);
            }
        }
        clazz = clazz.getSuperclass();
    }

    // 2. 调用 destroy-method
    if (bd.getDestroyMethodName() != null && !bd.getDestroyMethodName().isEmpty()) {
        bean.getClass().getMethod(bd.getDestroyMethodName()).invoke(bean);
    }
}
```

**生命周期顺序**:

1. Bean 实例化
2. 依赖注入（`populateBean`）
3. `BeanPostProcessor.postProcessBeforeInitialization`
4. `@PostConstruct` 方法
5. `init-method`
6. `BeanPostProcessor.postProcessAfterInitialization`（AOP 代理）
7. Bean 就绪
8. 容器关闭时：`@PreDestroy` 方法 → `destroy-method`

#### 3.3.3 AOP 实现

**位置**: `net-framework/net-aop/src/main/java/com/dtc/framework/aop/aspectj/annotation/AspectJAnnotationProcessor.java`

**流程**:

```java
public void buildAspectJAdvisors() {
    // 1. 扫描所有Bean，查找@Aspect注解的类
    String[] beanNames = beanFactory.getBeanDefinitionNames();
    for (String beanName : beanNames) {
        BeanDefinition bd = beanFactory.getBeanDefinition(beanName);
        if (bd.getBeanClass() != null) {
            Class<?> clazz = bd.getBeanClass();
            if (AspectJAdvisorFactory.isAspect(clazz)) {
                // 2. 解析切面类，创建Advisor
                List<Advisor> advisors = aspectJAdvisorFactory.getAdvisors(clazz);
                // 3. 注册到InterceptorRegistry
                for (Advisor advisor : advisors) {
                    interceptorRegistry.registerAdvisor(advisor);
                }
            }
        }
    }
}
```

**支持的 AOP 注解**:

- ✅ `@Aspect` - 切面类
- ✅ `@Pointcut` - 切点定义
- ✅ `@Before` - 前置通知
- ✅ `@After` - 后置通知
- ✅ `@Around` - 环绕通知
- ✅ `@AfterReturning` - 返回后通知
- ✅ `@AfterThrowing` - 异常后通知

**AOP 代理生成**:

- 位置: `AopProxyPostProcessor.postProcessAfterInitialization()`
- 时机: Bean 初始化后，在`postProcessAfterInitialization`阶段
- 方式: JDK 动态代理或 CGLIB 代理

#### 3.3.4 条件装配实现

**位置**: `net-framework/net-context/src/main/java/com/dtc/framework/context/annotation/ConditionEvaluator.java`

**流程**:

```java
public boolean shouldSkip(AnnotatedElement element) {
    // 1. 检查直接 @Conditional 注解
    if (element.isAnnotationPresent(Conditional.class)) {
        Conditional conditional = element.getAnnotation(Conditional.class);
        if (!evaluateCondition(conditional, element)) {
            return true; // 条件不满足，跳过
        }
    }

    // 2. 检查元注解中的 @Conditional
    for (Annotation ann : element.getAnnotations()) {
        Conditional conditional = ann.annotationType().getAnnotation(Conditional.class);
        if (conditional != null) {
            if (!evaluateCondition(conditional, element)) {
                return true; // 条件不满足，跳过
            }
        }
    }

    return false; // 所有条件都满足，不跳过
}
```

**条件评估**:

```java
private boolean evaluateCondition(Conditional conditional, AnnotatedElement element) {
    for (Class<? extends Condition> conditionClass : conditional.value()) {
        Condition condition = conditionContext.getCondition(conditionClass);
        if (!condition.matches(conditionContext, element)) {
            return false; // 条件不满足
        }
    }
    return true; // 所有条件都满足
}
```

**支持的条件注解**:

- ✅ `@Conditional` - 通用条件
- ✅ `@ConditionalOnClass` - 类路径条件
- ✅ `@ConditionalOnMissingClass` - 类路径不存在条件
- ✅ `@ConditionalOnBean` - Bean 存在条件
- ✅ `@ConditionalOnMissingBean` - Bean 不存在条件
- ✅ `@ConditionalOnProperty` - 配置属性条件

#### 3.3.5 自动配置实现

**位置**: `core/src/main/java/com/dtc/core/bootstrap/autoconfigure/AutoConfigurationProcessor.java`

**流程**:

```java
public void processAutoConfigurations(ApplicationContext context) {
    // 1. 加载自动配置类列表
    List<String> autoConfigurationClasses =
        autoConfigurationLoader.loadAutoConfigurationClasses();

    // 2. 过滤排除的配置类
    List<String> filteredClasses = filterExcludedClasses(autoConfigurationClasses);

    // 3. 根据条件注解筛选
    List<String> selectedClasses =
        autoConfigurationSelector.selectAutoConfigurations(filteredClasses, context);

    // 4. 注册选中的配置类
    for (String className : selectedClasses) {
        Class<?> configClass = Class.forName(className);
        context.register(configClass);
    }
}
```

**自动配置类注册**:

- 文件: `META-INF/dtc/autoconfigure.imports`
- 格式: 每行一个配置类全限定名
- 兼容: Spring Boot 的`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`

#### 3.3.6 Profile 实现

**位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/context/ProfileCondition.java`

**流程**:

```java
public boolean matches(ConditionContext context, AnnotatedElement metadata) {
    if (!metadata.isAnnotationPresent(Profile.class)) {
        return true; // 没有@Profile注解，默认接受
    }

    Profile profile = metadata.getAnnotation(Profile.class);
    String[] profileNames = profile.value();

    if (profileNames == null || profileNames.length == 0) {
        return true; // 没有指定Profile，默认接受
    }

    // 检查环境是否接受指定的Profile
    return context.getEnvironment().acceptsProfiles(profileNames);
}
```

**Profile 激活**:

- 系统属性: `spring.profiles.active`
- 环境变量: `SPRING_PROFILES_ACTIVE`
- 配置文件: `application.properties` 中的 `spring.profiles.active`

**Profile 配置文件加载**:

- `application-{profile}.properties`
- `application-{profile}.yml`

#### 3.3.7 FactoryBean 实现

**位置**: `DefaultListableBeanFactory.createFactoryBean()`

**流程**:

```java
private Object createFactoryBean(BeanDefinition bd) throws Exception {
    Class<?> factoryBeanClass = bd.getBeanClass();
    Object factoryBean = ReflectionUtils.newInstance(factoryBeanClass);

    // 注入 FactoryBean 的依赖
    populateBean(bd.getBeanClassName(), bd, factoryBean);

    // 初始化 FactoryBean
    initializeBean(bd.getBeanClassName(), factoryBean, bd);

    // 获取 FactoryBean 创建的对象
    FactoryBean<Object> fb = (FactoryBean<Object>) factoryBean;
    Object object = fb.getObject();

    // 如果是单例，缓存 FactoryBean 本身
    if (bd.isSingleton() && fb.isSingleton()) {
        String factoryBeanName = bd.getBeanClassName() + ".factory";
        singletonObjects.put(factoryBeanName, factoryBean);
    }

    return object;
}
```

**FactoryBean 检测**:

```java
if (bd.getBeanClass() != null &&
    FactoryBean.class.isAssignableFrom(bd.getBeanClass())) {
    return createFactoryBean(bd);
}
```

#### 3.3.8 循环依赖处理

**位置**: `DefaultListableBeanFactory.doGetBean()`

**三级缓存机制**:

```java
// 一级缓存：单例池（已完成的Bean）
private final Map<String, Object> singletonObjects = new ConcurrentHashMap<>();

// 二级缓存：早期对象（未填充属性，用于解决循环依赖）
private final Map<String, Object> earlySingletonObjects = new ConcurrentHashMap<>();

// 三级缓存：单例工厂（用于AOP代理提前生成）
private final Map<String, ObjectFactory<?>> singletonFactories = new ConcurrentHashMap<>();
```

**循环依赖检测**:

```java
private final ThreadLocal<List<String>> creationPath = ThreadLocal.withInitial(ArrayList::new);
private static final int MAX_CIRCULAR_DEPENDENCY_DEPTH = 50;

private boolean checkCircularDependency(String beanName) {
    List<String> path = creationPath.get();

    // 如果已经在创建路径中，检测到循环依赖
    if (path.contains(beanName)) {
        path.add(beanName);
        String circularPath = String.join(" -> ", path);

        // 检查深度限制
        if (path.size() > MAX_CIRCULAR_DEPENDENCY_DEPTH) {
            log.error("Circular dependency depth exceeded maximum limit ({}): {}",
                MAX_CIRCULAR_DEPENDENCY_DEPTH, circularPath);
            return false;
        }

        // 记录循环依赖警告（但允许继续，因为三级缓存可以处理）
        log.warn("Circular dependency detected (will be resolved by three-level cache): {}",
            circularPath);
        return true; // 三级缓存可以处理，允许继续
    }

    // 添加到创建路径
    path.add(beanName);
    return true;
}
```

**循环依赖解决流程**:

1. Bean A 开始创建，放入`singletonsCurrentlyInCreation`
2. 创建 A 的实例（未填充属性），放入三级缓存（`singletonFactories`）
3. 填充 A 的属性时，发现需要 Bean B
4. Bean B 开始创建，发现需要 Bean A
5. 从三级缓存获取 A 的早期对象（可能是代理），注入到 B
6. B 创建完成，注入到 A
7. A 创建完成，从三级缓存移除，放入一级缓存

**限制**:

- ❌ 构造器注入的循环依赖无法解决（必须使用字段注入或 Setter 注入）
- ✅ 字段注入的循环依赖可以解决
- ✅ Setter 注入的循环依赖可以解决

#### 3.3.9 事件系统实现

**位置**: `net-framework/net-context/src/main/java/com/dtc/framework/context/event/`

**核心组件**:

- `ApplicationEvent` - 事件基类
- `ApplicationListener` - 监听器接口
- `SimpleEventMulticaster` - 事件广播器

**事件发布**:

```java
public void publishEvent(ApplicationEvent event) {
    eventMulticaster.multicastEvent(event);
}
```

**事件监听器注册**:

```java
private void registerEventListeners() {
    String[] beanNames = beanFactory.getBeanDefinitionNames();
    for (String beanName : beanNames) {
        BeanDefinition bd = beanFactory.getBeanDefinition(beanName);
        if (bd.getBeanClass() != null) {
            Class<?> clazz = bd.getBeanClass();
            if (ApplicationListener.class.isAssignableFrom(clazz)) {
                ApplicationListener<?> listener =
                    (ApplicationListener<?>) beanFactory.getBean(beanName);
                eventMulticaster.addListener(listener);
            }
        }
    }
}
```

**内置事件**:

- `ContextRefreshedEvent` - 上下文刷新完成事件
- `ContextClosedEvent` - 上下文关闭事件

---

## 四、核心功能实现状态

### 4.1 Bean 生命周期 ✅

**实现状态**: ✅ 完全实现

**支持的功能**:

- ✅ Bean 实例化
- ✅ 依赖注入（字段注入）
- ✅ `BeanPostProcessor.postProcessBeforeInitialization`
- ✅ `@PostConstruct` 方法
- ✅ `init-method`
- ✅ `BeanPostProcessor.postProcessAfterInitialization`（AOP 代理）
- ✅ `@PreDestroy` 方法
- ✅ `destroy-method`

**实现位置**:

- `DefaultListableBeanFactory.createBean()`
- `DefaultListableBeanFactory.initializeBean()`
- `DefaultListableBeanFactory.invokeInitMethods()`
- `DefaultListableBeanFactory.invokeDestroyMethods()`

### 4.2 AOP ✅

**实现状态**: ✅ 完全实现

**支持的功能**:

- ✅ `@Aspect` 切面类
- ✅ `@Pointcut` 切点定义
- ✅ `@Before` 前置通知
- ✅ `@After` 后置通知
- ✅ `@Around` 环绕通知
- ✅ `@AfterReturning` 返回后通知
- ✅ `@AfterThrowing` 异常后通知
- ✅ AspectJ 切点表达式
- ✅ JDK 动态代理和 CGLIB 代理

**实现位置**:

- `AspectJAnnotationProcessor.buildAspectJAdvisors()`
- `AspectJAdvisorFactory.getAdvisors()`
- `AopProxyPostProcessor.postProcessAfterInitialization()`

### 4.3 条件装配 ✅

**实现状态**: ✅ 完全实现

**支持的功能**:

- ✅ `@Conditional` 通用条件
- ✅ `@ConditionalOnClass` 类路径条件
- ✅ `@ConditionalOnMissingClass` 类路径不存在条件
- ✅ `@ConditionalOnBean` Bean 存在条件
- ✅ `@ConditionalOnMissingBean` Bean 不存在条件
- ✅ `@ConditionalOnProperty` 配置属性条件
- ✅ 条件评估缓存

**实现位置**:

- `ConditionEvaluator.shouldSkip()`
- `OnClassCondition.matches()`
- `OnBeanCondition.matches()`
- `OnPropertyCondition.matches()`

### 4.4 自动配置 ✅

**实现状态**: ✅ 完全实现

**支持的功能**:

- ✅ `@AutoConfiguration` 自动配置类
- ✅ `@EnableAutoConfiguration` 启用自动配置
- ✅ 自动配置类发现（`META-INF/dtc/autoconfigure.imports`）
- ✅ 条件筛选
- ✅ 排除配置类
- ✅ 配置类排序（`before`/`after`）

**实现位置**:

- `AutoConfigurationProcessor.processAutoConfigurations()`
- `AutoConfigurationLoader.loadAutoConfigurationClasses()`
- `AutoConfigurationSelector.selectAutoConfigurations()`

### 4.5 Profile ✅

**实现状态**: ✅ 完全实现

**支持的功能**:

- ✅ `@Profile` 注解
- ✅ Profile 激活（系统属性/环境变量/配置文件）
- ✅ Profile 特定配置文件加载
- ✅ 多 Profile 支持（逗号分隔）
- ✅ Profile 条件评估

**实现位置**:

- `ProfileCondition.matches()`
- `StandardEnvironment.customizePropertySources()`
- `AbstractEnvironment.acceptsProfiles()`

### 4.6 FactoryBean ✅

**实现状态**: ✅ 完全实现

**支持的功能**:

- ✅ `FactoryBean` 接口
- ✅ `getObject()` 方法调用
- ✅ `getObjectType()` 类型获取
- ✅ `isSingleton()` 单例控制
- ✅ FactoryBean 依赖注入
- ✅ FactoryBean 生命周期管理

**实现位置**:

- `DefaultListableBeanFactory.createFactoryBean()`
- `DefaultListableBeanFactory.createBeanInstance()`

### 4.7 循环依赖 ✅

**实现状态**: ✅ 完全实现（字段注入）

**支持的功能**:

- ✅ 三级缓存机制
- ✅ 循环依赖检测和警告
- ✅ 循环依赖深度限制（50 层）
- ✅ 字段注入的循环依赖解决
- ❌ 构造器注入的循环依赖（不支持，必须使用字段注入）

**实现位置**:

- `DefaultListableBeanFactory.doGetBean()`
- `DefaultListableBeanFactory.checkCircularDependency()`
- `DefaultListableBeanFactory.getSingleton()`

### 4.8 事件系统 ✅

**实现状态**: ✅ 完全实现

**支持的功能**:

- ✅ `ApplicationEvent` 事件基类
- ✅ `ApplicationListener` 监听器接口
- ✅ `SimpleEventMulticaster` 事件广播
- ✅ 事件监听器自动注册
- ✅ `ContextRefreshedEvent` 上下文刷新事件
- ✅ `ContextClosedEvent` 上下文关闭事件

**实现位置**:

- `SimpleEventMulticaster.multicastEvent()`
- `AnnotationConfigApplicationContext.registerEventListeners()`
- `AnnotationConfigApplicationContext.publishEvent()`

### 4.9 容器级 DI ✅

**实现状态**: ✅ 已实现容器级 DI

**关键证据**:

1. **基于 BeanDefinition 的元数据抽象**:

   ```java
   // BeanDefinition存储完整的Bean元数据
   BeanDefinition bd = new BeanDefinition();
   bd.setBeanClass(UserService.class);
   bd.setScope("singleton");
   ```

2. **基于 InjectionPoint 的依赖抽象**:

   ```java
   // InjectionPoint抽象依赖注入点，不依赖反射语法
   private static class InjectionPoint {
       final FieldAccessor accessor;  // ByteBuddy生成的访问器
       final Class<?> type;
       final Type genericType;
       final Annotation[] annotations;
   }
   ```

3. **依赖解析不依赖反射语法**:

   ```java
   // 依赖解析基于类型和注解元数据，不是语法级DI
   private Object resolveDependency(InjectionPoint point) {
       // 基于类型查找Bean
       return resolveSingleBean(point);
   }
   ```

4. **注入元数据缓存**:

   ```java
   // 注入点元数据缓存，提升性能
   private final Map<Class<?>, List<InjectionPoint>> injectionMetadataCache =
       new ConcurrentHashMap<>();
   ```

5. **ASM 元数据读取**:
   ```java
   // 基于ASM读取注解元数据，不加载类
   AnnotatedBeanDefinition bd = new AnnotatedBeanDefinition();
   bd.setMetadata(metadataReader.getAnnotationMetadata());
   ```

**与语法 DI 的区别**:

- ❌ **语法 DI**: 直接使用反射 API（如`Field.get()`, `Method.invoke()`）进行依赖注入
- ✅ **容器级 DI**: 基于 BeanDefinition 和 InjectionPoint 抽象，使用 ByteBuddy 生成的高性能访问器

**性能优化**:

- ✅ ByteBuddy 生成字段访问器，避免反射开销
- ✅ 注入元数据缓存，避免重复解析
- ✅ ASM 读取注解元数据，不加载类
- ✅ 索引文件加速组件扫描
- ✅ 三级缓存优化循环依赖处理

---

## 五、三层模型实现总结

### 5.1 API 层实现

**职责**: 定义注解接口，提供声明式编程模型

**特点**:

- ✅ 支持 JSR-330 标准注解（`@Inject`, `@Named`, `@Singleton`）
- ✅ 支持自定义注解（`@Component`, `@Autowired`, `@Value` 等）
- ✅ 注解元数据完整（`@Target`, `@Retention`, `@Documented`）
- ✅ 支持元注解（`@Service` 继承 `@Component`）

**注解数量**: 50+ 个注解

### 5.2 抽象模型层实现

**职责**: 将注解转换为容器可理解的元数据模型

**核心组件**:

1. **BeanDefinition**: Bean 的完整元数据抽象

   - 存储类名、作用域、生命周期方法等
   - 支持工厂方法创建
   - 支持依赖关系声明

2. **AnnotatedBeanDefinition**: 基于注解的 Bean 定义

   - 使用 ASM 读取注解元数据
   - 延迟类加载，提升性能
   - 支持条件装配检查

3. **InjectionPoint**: 依赖注入点抽象
   - 封装字段类型、泛型、注解信息
   - 使用 ByteBuddy 生成高性能访问器
   - 支持缓存优化

**特点**:

- ✅ 完全基于元数据，不依赖反射语法
- ✅ 支持延迟加载和缓存优化
- ✅ 支持条件装配和 Profile

### 5.3 容器执行层实现

**职责**: 根据元数据执行 Bean 的创建、注入、生命周期管理

**核心流程**:

1. **注解扫描** (`ClassPathScanningCandidateComponentProvider`)

   - 基于 ASM 扫描类路径
   - 支持索引文件加速
   - 创建 `AnnotatedBeanDefinition`

2. **注解解析** (`DefaultListableBeanFactory`)

   - 解析 `BeanDefinition` 创建 `InjectionPoint`
   - 缓存注入元数据
   - 支持条件装配评估

3. **注解实现** (`DefaultListableBeanFactory`)
   - 实例化 Bean
   - 依赖注入（基于 `InjectionPoint`）
   - 生命周期管理（`@PostConstruct`, `@PreDestroy`）
   - AOP 代理生成

**特点**:

- ✅ 容器级 DI，不依赖反射语法
- ✅ 三级缓存解决循环依赖
- ✅ 完整的生命周期管理
- ✅ 高性能（ByteBuddy + ASM + 缓存）

---

## 六、与 Spring Framework 对比

### 6.1 架构对比

| 特性                     | Spring Framework | 本框架            | 说明                                  |
| ------------------------ | ---------------- | ----------------- | ------------------------------------- |
| **三层模型**             | ✅ 支持          | ✅ 支持           | 都采用 API 层、抽象模型层、容器执行层 |
| **BeanDefinition**       | ✅ 完整          | ✅ 完整           | 都使用 BeanDefinition 存储元数据      |
| **DependencyDescriptor** | ✅ 支持          | ✅ InjectionPoint | 本框架使用 InjectionPoint 抽象        |
| **ASM 元数据读取**       | ✅ 支持          | ✅ 支持           | 都支持基于 ASM 的元数据读取           |
| **容器级 DI**            | ✅ 支持          | ✅ 支持           | 都实现了容器级 DI，不是语法 DI        |

### 6.2 注解支持对比

| 注解类别        | Spring Framework | 本框架  | 说明                                     |
| --------------- | ---------------- | ------- | ---------------------------------------- |
| **IoC 注解**    | ✅ 完整          | ✅ 完整 | 都支持 @Component, @Autowired, @Value 等 |
| **AOP 注解**    | ✅ 完整          | ✅ 完整 | 都支持 @Aspect, @Before, @Around 等      |
| **条件注解**    | ✅ 完整          | ✅ 完整 | 都支持 @Conditional 系列注解             |
| **自动配置**    | ✅ 完整          | ✅ 完整 | 都支持 @AutoConfiguration                |
| **Profile**     | ✅ 完整          | ✅ 完整 | 都支持 @Profile                          |
| **FactoryBean** | ✅ 支持          | ✅ 支持 | 都支持 FactoryBean 接口                  |
| **事件系统**    | ✅ 完整          | ✅ 基础 | 本框架支持基础事件系统                   |

### 6.3 性能优化对比

| 优化项               | Spring Framework | 本框架       | 说明                            |
| -------------------- | ---------------- | ------------ | ------------------------------- |
| **ASM 元数据读取**   | ✅ 支持          | ✅ 支持      | 都支持不加载类的元数据读取      |
| **索引文件**         | ✅ 支持          | ✅ 支持      | 都支持组件索引加速扫描          |
| **注入元数据缓存**   | ✅ 支持          | ✅ 支持      | 都缓存注入点元数据              |
| **字段访问优化**     | ✅ CGLIB         | ✅ ByteBuddy | 本框架使用 ByteBuddy 生成访问器 |
| **循环依赖三级缓存** | ✅ 支持          | ✅ 支持      | 都使用三级缓存解决循环依赖      |

---

## 七、最佳实践建议

### 7.1 注解使用建议

1. **优先使用 JSR-330 标准注解**

   ```java
   // 推荐：使用 @Inject
   @Inject
   private UserService userService;

   // 不推荐：使用 @Autowired（除非需要 required=false）
   @Autowired
   private UserService userService;
   ```

2. **合理使用 @Value 注解**

   ```java
   // 推荐：配置值注入
   @Value("${app.name}")
   private String appName;

   // 推荐：DSL 表达式（Bean 引用）
   @Value("#{@userService}")
   private UserService userService;

   // 注意：方法调用已禁止，如果需要调用方法，应该在代码中直接调用
   // 或者添加对应的函数到 BuiltinFunctions
   ```

3. **使用 @PostConstruct 进行初始化**
   ```java
   @Component
   public class MyService {
       @PostConstruct
       public void init() {
           // 初始化逻辑
       }
   }
   ```

### 7.2 性能优化建议

1. **使用索引文件加速扫描**

   - 在编译时生成 `META-INF/dtc/component.index` 文件
   - 可以显著提升大型应用的启动速度

2. **避免过度使用 @Component 扫描**

   - 使用 `@ComponentScan` 精确指定扫描包
   - 避免扫描整个类路径

3. **合理使用懒加载**
   ```java
   @Component
   @Lazy
   public class HeavyService {
       // 只在需要时才创建
   }
   ```

### 7.3 循环依赖处理建议

1. **避免构造器注入的循环依赖**

   ```java
   // ❌ 不推荐：构造器注入循环依赖
   public class ServiceA {
       public ServiceA(ServiceB b) { }
   }
   public class ServiceB {
       public ServiceB(ServiceA a) { }
   }

   // ✅ 推荐：使用字段注入
   public class ServiceA {
       @Inject
       private ServiceB b;
   }
   public class ServiceB {
       @Inject
       private ServiceA a;
   }
   ```

2. **使用 @Lazy 延迟注入**
   ```java
   @Component
   public class ServiceA {
       @Inject
       @Lazy
       private ServiceB b;  // 延迟注入，打破循环
   }
   ```

---

## 八、改进建议

### 8.1 短期改进（P0）

> **注意**: 以下改进项需要立即完成，以提升框架的完整性和易用性。

1. **完善构造器注入支持** ⚠️ 部分实现

   **当前状态**:

   - ✅ 已支持 `@Inject` 构造器注入（`getCachedConstructor` + `createInstanceWithConstructor`）
   - ✅ 已支持单个构造器的自动注入（fallback 机制）
   - ⚠️ 构造器注入的循环依赖检测不完善
   - ❌ 不支持 `@Autowired` 构造器注入（只支持 `@Inject`）

   **需要改进**:

   - 支持 `@Autowired` 构造器注入（与 `@Inject` 统一处理）
   - 完善构造器注入的循环依赖检测和错误提示
   - 支持构造器参数上的 `@Qualifier` 和 `@Named` 注解
   - 支持构造器参数上的 `@Value` 注解
   - 优化构造器参数解析逻辑（支持泛型、集合类型等）

   **实现位置**:

   - `DefaultListableBeanFactory.getCachedConstructor()` - 需要扩展支持 `@Autowired`
   - `DefaultListableBeanFactory.createInstanceWithConstructor()` - 需要完善参数解析
   - `DefaultListableBeanFactory.checkCircularDependency()` - 需要支持构造器注入的循环依赖检测

2. **实现 Setter 注入支持** ❌ 未实现

   **当前状态**:

   - ❌ 完全不支持 Setter 注入
   - ❌ `findInjectionPoints` 只处理字段，不处理方法

   **需要实现**:

   - 在 `findInjectionPoints` 中扫描方法，查找 `@Inject` 或 `@Autowired` 标注的 Setter 方法
   - 支持 Setter 方法的参数解析（类型、泛型、注解）
   - 支持 Setter 注入的依赖解析和注入
   - 支持 Setter 注入的循环依赖处理

   **实现位置**:

   - `DefaultListableBeanFactory.findInjectionPoints()` - 需要扩展处理方法
   - `DefaultListableBeanFactory.populateBean()` - 需要支持方法注入

3. **实现方法注入支持** ❌ 未实现

   **当前状态**:

   - ✅ `@Inject` 注解定义支持 `ElementType.METHOD`
   - ❌ 实际实现中 `findInjectionPoints` 只处理字段，不处理方法

   **需要实现**:

   - 支持方法级别的 `@Inject` 注入（任意方法，不仅仅是 Setter）
   - 支持方法级别的 `@Value` 注入
   - 支持方法参数的依赖解析（类型、泛型、注解）
   - 支持方法注入的调用时机（在 `populateBean` 阶段）

   **实现位置**:

   - `DefaultListableBeanFactory.findInjectionPoints()` - 需要扩展处理方法
   - `DefaultListableBeanFactory.populateBean()` - 需要支持方法调用

4. **完善事件系统** ⚠️ 基础实现

   **当前状态**:

   - ✅ 已实现 `ApplicationEvent` 基类
   - ✅ 已实现 `ApplicationListener` 接口
   - ✅ 已实现 `SimpleEventMulticaster` 事件广播
   - ✅ 已实现事件监听器自动注册
   - ❌ 不支持 `@EventListener` 注解
   - ❌ 不支持异步事件
   - ❌ 不支持事件条件过滤（SpEL 表达式）

   **需要实现**:

   - 实现 `@EventListener` 注解定义
   - 实现 `EventListenerMethodProcessor` 后置处理器，扫描 `@EventListener` 方法
   - 支持方法参数类型自动匹配事件类型
   - 支持 `@EventListener` 的 `classes` 属性指定多个事件类型
   - 支持 `@EventListener` 的 `condition` 属性（SpEL 表达式条件过滤）
   - 支持异步事件处理（结合 `@Async` 或配置异步执行器）
   - 支持事件监听器排序（`@Order` 注解）

   **实现位置**:

   - `net-framework/net-annotations/src/main/java/com/dtc/annotations/context/EventListener.java` - 新建注解
   - `net-framework/net-context/src/main/java/com/dtc/framework/context/event/EventListenerMethodProcessor.java` - 新建处理器
   - `net-framework/net-context/src/main/java/com/dtc/framework/context/event/SimpleEventMulticaster.java` - 扩展支持异步

### 8.2 中期改进（P1）

1. **支持 @Qualifier 注解** ⚠️ 部分实现

   **当前状态**:

   - ✅ 已支持 `@Named` 指定 Bean 名称
   - ⚠️ 部分代码中使用了 `@Qualifier`，但可能不完整
   - ❌ 没有统一的 `@Qualifier` 注解定义

   **需要实现**:

   - 定义 `@Qualifier` 注解（`net-framework/net-annotations`）
   - 在 `resolveDependency` 中支持 `@Qualifier` 注解解析
   - 支持 `@Qualifier` 与 `@Named` 的兼容性
   - 支持自定义 `@Qualifier` 元注解
   - 支持 `@Qualifier` 在构造器参数、方法参数、字段上的使用

   **实现位置**:

   - `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Qualifier.java` - 新建注解
   - `DefaultListableBeanFactory.resolveDependency()` - 扩展支持 `@Qualifier`
   - `DefaultListableBeanFactory.resolveSingleBean()` - 扩展支持 `@Qualifier` 过滤

2. **扩展 @Scope 注解支持** ⚠️ 部分实现

   **当前状态**:

   - ✅ 已支持 singleton 和 prototype 作用域
   - ✅ 已支持 `@Scope` 注解定义
   - ⚠️ 已支持 `@RequestScope` 和 `@SessionScope` 注解定义
   - ❌ 但 request 和 session 作用域的实现可能不完整（需要 Web 环境）

   **需要实现**:

   - 完善 request 作用域实现（需要 `RequestScope` 实现类）
   - 完善 session 作用域实现（需要 `SessionScope` 实现类）
   - 支持作用域代理（Scoped Proxy）模式
   - 支持作用域注册和查找机制
   - 支持自定义作用域（通过 `registerScope` 方法）

   **实现位置**:

   - `net-framework/net-beans/src/main/java/com/dtc/framework/beans/scope/RequestScope.java` - 完善实现
   - `net-framework/net-beans/src/main/java/com/dtc/framework/beans/scope/SessionScope.java` - 完善实现
   - `DefaultListableBeanFactory.registerScope()` - 已存在，需要确保正确使用

3. **完善 AOP 功能** ⚠️ 基础实现

   **当前状态**:

   - ✅ 已支持 `@Aspect`、`@Before`、`@After`、`@Around` 等基础注解
   - ✅ 已支持 AspectJ 切点表达式（主要原语）
   - ⚠️ 参数绑定支持不完整
   - ❌ 不支持 `JoinPointMatch` 高级功能

   **需要改进**:

   - 完善切点表达式支持（更多原语：`@annotation`, `@args`, `@target` 等）
   - 完善参数绑定（`args()`, `@args()`, `target()`, `@target()` 等）
   - 支持 `JoinPointMatch` 接口和实现
   - 支持切点表达式编译优化（AspectJ 编译器）
   - 支持切面优先级和排序（`@Order`）
   - 支持切面继承和组合

   **实现位置**:

   - `net-framework/net-aop/src/main/java/com/dtc/framework/aop/aspectj/AspectJExpressionPointcut.java` - 扩展表达式解析
   - `net-framework/net-aop/src/main/java/com/dtc/framework/aop/aspectj/JoinPointMatch.java` - 新建接口和实现
   - `net-framework/net-aop/src/main/java/com/dtc/framework/aop/aspectj/AspectJAdvisorFactory.java` - 扩展参数绑定

### 8.3 长期改进（P2）

1. **支持 @ConfigurationProperties** ❌ 未实现

   **功能描述**:

   - 支持将配置属性自动绑定到 Java Bean
   - 支持嵌套属性绑定
   - 支持配置验证（JSR-303 Bean Validation）
   - 支持配置属性变更监听

   **需要实现**:

   - 定义 `@ConfigurationProperties` 注解
   - 实现 `ConfigurationPropertiesBindingPostProcessor` 后置处理器
   - 支持属性路径解析（如 `app.database.url`）
   - 支持类型转换（String -> Integer, List, Map 等）
   - 支持配置验证（`@Valid`, `@NotNull`, `@Min`, `@Max` 等）
   - 支持配置属性变更事件

   **实现位置**:

   - `net-framework/net-annotations/src/main/java/com/dtc/annotations/configuration/ConfigurationProperties.java` - 新建注解
   - `core/src/main/java/com/dtc/core/bootstrap/configuration/ConfigurationPropertiesBindingPostProcessor.java` - 新建处理器

2. **支持 @Scheduled** ❌ 未实现

   **功能描述**:

   - 支持定时任务调度
   - 支持 Cron 表达式
   - 支持固定延迟和固定速率
   - 支持任务执行器配置

   **需要实现**:

   - 定义 `@Scheduled` 注解
   - 实现 `ScheduledAnnotationBeanPostProcessor` 后置处理器
   - 集成任务调度器（如 `ScheduledExecutorService` 或 Quartz）
   - 支持 Cron 表达式解析
   - 支持任务执行器线程池配置
   - 支持任务执行监控和统计

   **实现位置**:

   - `net-framework/net-annotations/src/main/java/com/dtc/annotations/scheduling/Scheduled.java` - 新建注解
   - `core/src/main/java/com/dtc/core/scheduling/ScheduledAnnotationBeanPostProcessor.java` - 新建处理器
   - `core/src/main/java/com/dtc/core/scheduling/TaskScheduler.java` - 新建调度器接口

3. **支持 @Async** ❌ 未实现

   **功能描述**:

   - 支持异步方法执行
   - 支持异步返回值处理（`CompletableFuture`, `ListenableFuture`）
   - 支持异步异常处理
   - 支持异步执行器配置

   **需要实现**:

   - 定义 `@Async` 注解
   - 实现 `AsyncAnnotationBeanPostProcessor` 后置处理器
   - 支持方法代理（AOP）实现异步执行
   - 支持异步执行器线程池配置
   - 支持异步异常处理（`AsyncUncaughtExceptionHandler`）
   - 支持异步返回值类型检测和转换

   **实现位置**:

   - `net-framework/net-annotations/src/main/java/com/dtc/annotations/async/Async.java` - 新建注解
   - `core/src/main/java/com/dtc/core/async/AsyncAnnotationBeanPostProcessor.java` - 新建处理器
   - `core/src/main/java/com/dtc/core/async/AsyncExecutionAspectSupport.java` - 新建异步执行支持类

4. **支持 @TransactionalEventListener** ❌ 未实现

   **功能描述**:

   - 支持事务绑定的事件监听
   - 支持事务阶段选择（BEFORE_COMMIT, AFTER_COMMIT, AFTER_ROLLBACK）
   - 支持事务回退时的处理

   **需要实现**:

   - 定义 `@TransactionalEventListener` 注解
   - 实现事务事件监听器注册机制
   - 集成事务管理器（`PlatformTransactionManager`）
   - 支持事务阶段选择
   - 支持无事务时的回退执行

   **实现位置**:

   - `net-framework/net-annotations/src/main/java/com/dtc/annotations/transaction/TransactionalEventListener.java` - 新建注解
   - `core/src/main/java/com/dtc/core/persistence/transaction/TransactionalEventListenerProcessor.java` - 新建处理器

5. **支持 @Lazy 注解** ⚠️ 部分实现

   **当前状态**:

   - ✅ 已支持 `@Lazy` 注解定义
   - ⚠️ 可能已支持类级别的 `@Lazy`
   - ❌ 可能不支持字段/方法级别的 `@Lazy`

   **需要完善**:

   - 确保类级别的 `@Lazy` 完全支持
   - 支持字段级别的 `@Lazy`（延迟注入）
   - 支持方法参数级别的 `@Lazy`（延迟解析）
   - 支持 `@Lazy` 与循环依赖的配合使用

   **实现位置**:

   - `DefaultListableBeanFactory.resolveDependency()` - 需要检查 `@Lazy` 处理
   - `DefaultListableBeanFactory.createBean()` - 需要检查懒加载逻辑

---

### 8.4 改进优先级和依赖关系

#### 优先级说明

**P0（短期，1-2 个月）**:

- 核心功能完善，影响框架的完整性和易用性
- 构造器注入、Setter 注入、方法注入是 DI 的核心功能
- 事件系统是应用解耦的重要机制

**P1（中期，3-6 个月）**:

- 增强功能，提升框架的灵活性和功能完整性
- `@Qualifier`、`@Scope` 扩展是高级 DI 功能
- AOP 功能增强提升框架的切面编程能力

**P2（长期，6-12 个月）**:

- 高级功能，满足特定场景需求
- `@ConfigurationProperties`、`@Scheduled`、`@Async` 是 Spring Boot 风格的高级功能
- 需要更多的基础设施支持

#### 依赖关系

```
构造器注入完善 (P0)
    ↓
Setter 注入 (P0) ──→ 方法注入 (P0)
    ↓
@Qualifier 支持 (P1)
    ↓
@Scope 扩展 (P1)

事件系统基础 (P0)
    ↓
@EventListener (P0) ──→ @TransactionalEventListener (P2)
    ↓
异步事件 (P0)

AOP 基础 (已实现)
    ↓
AOP 功能增强 (P1)
    ↓
@Async (P2) ──→ 需要 AOP 支持

配置系统 (已实现)
    ↓
@ConfigurationProperties (P2)
    ↓
配置验证 (P2)

任务调度 (未实现)
    ↓
@Scheduled (P2)
```

#### 实施建议

1. **第一阶段（P0）**: 完善核心 DI 功能和事件系统

   - 构造器注入完善（1 周）
   - Setter 注入实现（1 周）
   - 方法注入实现（1 周）
   - `@EventListener` 实现（1 周）
   - 异步事件支持（1 周）

2. **第二阶段（P1）**: 增强 DI 和 AOP 功能

   - `@Qualifier` 支持（1 周）
   - `@Scope` 扩展（1 周）
   - AOP 功能增强（2 周）

3. **第三阶段（P2）**: 高级功能实现
   - `@ConfigurationProperties`（2 周）
   - `@Scheduled`（2 周）
   - `@Async`（2 周）
   - `@TransactionalEventListener`（1 周）

---

## 九、总结

### 9.1 实现亮点

1. **✅ 完整的三层模型实现**

   - API 层：50+ 注解定义
   - 抽象模型层：BeanDefinition + InjectionPoint
   - 容器执行层：完整的 Bean 生命周期管理

2. **✅ 容器级 DI 实现**

   - 基于 BeanDefinition 和 InjectionPoint 抽象
   - 不依赖反射语法
   - 使用 ByteBuddy 生成高性能访问器

3. **✅ 完整的核心功能**

   - Bean 生命周期：✅ 完全实现
   - AOP：✅ 完全实现
   - 条件装配：✅ 完全实现
   - 自动配置：✅ 完全实现
   - Profile：✅ 完全实现
   - FactoryBean：✅ 完全实现
   - 循环依赖：✅ 字段注入支持
   - 事件系统：✅ 基础实现

4. **✅ 性能优化**
   - ASM 元数据读取
   - 索引文件加速扫描
   - 注入元数据缓存
   - ByteBuddy 字段访问器
   - 三级缓存循环依赖处理

### 9.2 待改进项

**短期改进（P0）**:

1. **构造器注入完善**（⚠️ 部分实现，需完善 `@Autowired` 支持和循环依赖检测）
2. **Setter 注入实现**（❌ 未实现）
3. **方法注入实现**（❌ 未实现）
4. **事件系统完善**（⚠️ 基础实现，需 `@EventListener` 和异步事件）

**中期改进（P1）**: 5. **@Qualifier 支持**（⚠️ 部分实现，需统一注解定义） 6. **@Scope 扩展**（⚠️ 部分实现，需完善 request/session 作用域） 7. **AOP 功能增强**（⚠️ 基础实现，需完善参数绑定和 JoinPointMatch）

**长期改进（P2）**: 8. **@ConfigurationProperties**（❌ 未实现） 9. **@Scheduled**（❌ 未实现） 10. **@Async**（❌ 未实现） 11. **@TransactionalEventListener**（❌ 未实现） 12. **@Lazy 完善**（⚠️ 部分实现）

**✅ 已完成功能**:

- ✅ **DSL 表达式配置属性访问**（2025.12.17）
- ✅ **DSL 表达式规则引擎函数**（2025.12.17）

### 9.3 最新功能更新（2025.12.17）

**DSL 表达式模块增强** ✅:

1. **配置属性访问支持**

   - ✅ `GetProperty(key)` - 获取配置属性值
   - ✅ `GetProperty(key, defaultValue)` - 带默认值的配置属性获取
   - ✅ 集成 `StringValueResolver` 到 `SimpleEvaluationContext`
   - ✅ 支持在 `@Value` 注解的 DSL 表达式中使用

2. **规则引擎函数**
   - ✅ `All(rule1, rule2, ...)` - 全部匹配
   - ✅ `Any(rule1, rule2, ...)` - 任意匹配
   - ✅ `None(rule1, rule2, ...)` - 全部不匹配
   - ✅ `Count(collection)` / `Size(collection)` - 计数
   - ✅ `In(value, collection)` - 包含判断
   - ✅ `Between(value, min, max)` - 范围判断
   - ✅ `Match(str, pattern)` - 正则匹配

**实现位置**:

- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/functions/BuiltinFunctions.java`
- `net-framework/net-expression/src/main/java/com/dtc/framework/expression/dsl/support/SimpleEvaluationContext.java`

**使用示例**:

```java
// 配置属性访问
@Value("#{GetProperty('app.name', 'default')}")
private String appName;

// 规则引擎
@Value("#{All(Ge(@user.age, 18), Eq(@user.status, 'active'))}")
private Boolean isEligible;
```

### 9.4 架构优势

1. **清晰的三层分离**

   - API 层、抽象模型层、容器执行层职责明确
   - 便于扩展和维护

2. **容器级 DI**

   - 不依赖反射语法
   - 性能优化空间大
   - 易于实现 AOT 编译

3. **完整的元数据抽象**

   - BeanDefinition 存储完整元数据
   - InjectionPoint 抽象依赖注入点
   - 支持延迟加载和缓存

4. **强大的 DSL 表达式支持**
   - 编译期验证，运行时高效
   - 丰富的内置函数库
   - 支持配置属性访问和规则引擎
   - 类型安全的表达式评估

---

## 十、实施路线图

### 10.1 立即执行（本周）

**目标**: 完成短期改进（P0）的核心功能

1. **构造器注入完善**（2 天）

   - [ ] 扩展 `getCachedConstructor` 支持 `@Autowired`
   - [ ] 完善构造器参数解析（支持 `@Qualifier`, `@Named`, `@Value`）
   - [ ] 完善构造器注入的循环依赖检测

2. **Setter 注入实现**（2 天）

   - [ ] 扩展 `findInjectionPoints` 扫描 Setter 方法
   - [ ] 实现 Setter 方法的依赖解析和注入
   - [ ] 添加单元测试

3. **方法注入实现**（2 天）

   - [ ] 扩展 `findInjectionPoints` 扫描任意方法
   - [ ] 实现方法注入的调用逻辑
   - [ ] 添加单元测试

4. **@EventListener 实现**（2 天）
   - [ ] 定义 `@EventListener` 注解
   - [ ] 实现 `EventListenerMethodProcessor` 后置处理器
   - [ ] 支持方法参数类型自动匹配
   - [ ] 添加单元测试

### 10.2 近期执行（本月）

**目标**: 完成中期改进（P1）的核心功能

1. **@Qualifier 支持**（3 天）
2. **@Scope 扩展**（3 天）
3. **AOP 功能增强**（5 天）

### 10.3 长期规划（下季度）

**目标**: 完成长期改进（P2）的高级功能

1. **@ConfigurationProperties**（1 周）
2. **@Scheduled**（1 周）
3. **@Async**（1 周）
4. **@TransactionalEventListener**（3 天）

---

**文档版本**: 1.1.0  
**最后更新**: 2025.12.17  
**维护者**: Network Service Template Team
