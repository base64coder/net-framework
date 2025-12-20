# 框架注解清单和使用状态报告

## 📋 概述

本文档整理了本框架内所有自定义注解的定义、使用情况和解析状态。

**最后更新**: 2025.12.17 (AOP 注解支持已实现 ✅，Handler 注解分析完成 📝，关系映射注解分析完成 📝)

---

## 📊 注解分类统计

| 类别         | 数量   | 已实现 | 未实现 | 部分实现 |
| ------------ | ------ | ------ | ------ | -------- |
| **IoC 容器** | 7      | 7      | 0      | 0        |
| **Web 框架** | 17     | 17     | 0      | 0        |
| **AOP**      | 7      | 7      | 0      | 0        |
| **持久化**   | 11     | 6      | 5      | 0        |
| **事务**     | 2      | 2      | 0      | 0        |
| **自动配置** | 2      | 2      | 0      | 0        |
| **条件注解** | 3      | 3      | 0      | 0        |
| **上下文**   | 1      | 1      | 0      | 0        |
| **总计**     | **50** | **45** | **5**  | **0**    |

---

## 1. IoC 容器注解 (7/7 ✅)

### 1.1 `@Component`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Component.java`
- **用途**: 标识一个类为容器管理的组件
- **使用状态**: ✅ **已实现**
- **解析器**: `ComponentScanner.scanControllersFromApplicationContext()`
- **使用示例**:
  ```java
  @Component
  public class UserHelper {
      // ...
  }
  ```

### 1.2 `@Service`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Service.java`
- **用途**: 标识一个类为服务层组件（继承自 `@Component`）
- **使用状态**: ✅ **已实现**
- **解析器**: `ComponentScanner.scanControllersFromApplicationContext()`
- **使用示例**:
  ```java
  @Service
  public class UserService {
      // ...
  }
  ```

### 1.3 `@Repository`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Repository.java`
- **用途**: 标识一个类为数据访问层组件（继承自 `@Component`）
- **使用状态**: ✅ **已实现**
- **解析器**: `ComponentScanner.scanControllersFromApplicationContext()`
- **使用示例**:
  ```java
  @Repository
  public class UserRepository {
      // ...
  }
  ```

### 1.4 `@Autowired`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Autowired.java`
- **用途**: 自动注入依赖（字段、构造器、方法）
- **使用状态**: ✅ **已实现**
- **解析器**: `DefaultListableBeanFactory.findInjectionPoints()`, `resolveDependency()`
- **特性**: 支持 `required` 属性（可选注入）
- **使用示例**:
  ```java
  @Autowired(required = false)
  private OptionalService service;
  ```

### 1.5 `@Value`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/Value.java`
- **用途**: 注入配置值
- **使用状态**: ✅ **已实现**
- **解析器**: `DefaultListableBeanFactory.resolveDependency()` (检查 `@Value` 注解)
- **使用示例**:
  ```java
  @Value("${app.name}")
  private String appName;
  ```

### 1.6 `@PostConstruct`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/PostConstruct.java`
- **用途**: 标识初始化方法（Bean 创建后调用）
- **使用状态**: ✅ **已实现**
- **解析器**: `DefaultListableBeanFactory.invokeInitMethods()`
- **使用示例**:
  ```java
  @PostConstruct
  public void init() {
      // 初始化逻辑
  }
  ```

### 1.7 `@PreDestroy`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/ioc/PreDestroy.java`
- **用途**: 标识销毁方法（Bean 销毁前调用）
- **使用状态**: ✅ **已实现**
- **解析器**: `DefaultListableBeanFactory.invokeDestroyMethods()`
- **使用示例**:
  ```java
  @PreDestroy
  public void cleanup() {
      // 清理逻辑
  }
  ```

---

## 2. Web 框架注解 (13/16 ✅, 3 ❌)

### 2.1 `@RestController`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/RestController.java`
- **用途**: 标识 REST 控制器类
- **使用状态**: ✅ **已实现**
- **解析器**: `WebControllerScanner.scanAndRegister()`, `ComponentScanner.scanControllersFromApplicationContext()`
- **使用示例**:
  ```java
  @RestController
  @RequestMapping("/api/users")
  public class UserController {
      // ...
  }
  ```

### 2.2 `@ControllerAdvice`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/ControllerAdvice.java`
- **用途**: 标识全局异常处理器类
- **使用状态**: ✅ **已实现**
- **解析器**: `ExceptionHandlerResolver.initialize()`
- **使用示例**:
  ```java
  @ControllerAdvice
  public class GlobalExceptionHandler {
      @ExceptionHandler(NotFoundException.class)
      public ResponseEntity<ErrorResponse> handleNotFound(NotFoundException ex) {
          // ...
      }
  }
  ```

### 2.3 `@ExceptionHandler`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/ExceptionHandler.java`
- **用途**: 标识异常处理方法
- **使用状态**: ✅ **已实现**
- **解析器**: `ExceptionHandlerResolver.registerExceptionHandler()`
- **使用示例**:
  ```java
  @ExceptionHandler(NotFoundException.class)
  public ResponseEntity<ErrorResponse> handleNotFound(NotFoundException ex) {
      // ...
  }
  ```

### 2.4 `@RequestMapping`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/RequestMapping.java`
- **用途**: 映射 HTTP 请求路径（类级别和方法级别）
- **使用状态**: ✅ **已实现**
- **解析器**: `WebControllerScanner.registerController()`
- **使用示例**:
  ```java
  @RequestMapping(value = "/api/users", method = RequestMethod.GET)
  public ApiResponse<User> getUser(@PathVariable Long id) {
      // ...
  }
  ```

### 2.5 `@GetMapping`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/GetMapping.java`
- **用途**: 映射 GET 请求
- **使用状态**: ✅ **已实现**
- **解析器**: `WebControllerScanner.registerController()`
- **使用示例**:
  ```java
  @GetMapping("/{id}")
  public ApiResponse<User> getUser(@PathVariable Long id) {
      // ...
  }
  ```

### 2.6 `@PostMapping`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/PostMapping.java`
- **用途**: 映射 POST 请求
- **使用状态**: ✅ **已实现**
- **解析器**: `WebControllerScanner.registerController()`
- **使用示例**:
  ```java
  @PostMapping
  public ApiResponse<User> createUser(@RequestBody UserRequest request) {
      // ...
  }
  ```

### 2.7 `@PutMapping`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/PutMapping.java`
- **用途**: 映射 PUT 请求
- **使用状态**: ✅ **已实现**
- **解析器**: `WebControllerScanner.registerController()`
- **使用示例**:
  ```java
  @PutMapping("/{id}")
  public ApiResponse<User> updateUser(@PathVariable Long id, @RequestBody UserRequest request) {
      // ...
  }
  ```

### 2.8 `@DeleteMapping`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/DeleteMapping.java`
- **用途**: 映射 DELETE 请求
- **使用状态**: ✅ **已实现**
- **解析器**: `WebControllerScanner.registerController()`
- **使用示例**:
  ```java
  @DeleteMapping("/{id}")
  public ApiResponse<Void> deleteUser(@PathVariable Long id) {
      // ...
  }
  ```

### 2.9 `@PathVariable`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/PathVariable.java`
- **用途**: 绑定路径变量
- **使用状态**: ✅ **已实现**
- **解析器**: `PathVariableMethodArgumentResolver`
- **使用示例**:
  ```java
  @GetMapping("/{id}")
  public ApiResponse<User> getUser(@PathVariable Long id) {
      // ...
  }
  ```

### 2.10 `@RequestParam`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/RequestParam.java`
- **用途**: 绑定查询参数
- **使用状态**: ✅ **已实现**
- **解析器**: `RequestParamMethodArgumentResolver`
- **使用示例**:
  ```java
  @GetMapping
  public ApiResponse<List<User>> getUsers(@RequestParam(defaultValue = "0") int page) {
      // ...
  }
  ```

### 2.11 `@RequestBody`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/RequestBody.java`
- **用途**: 绑定请求体（JSON）
- **使用状态**: ✅ **已实现**
- **解析器**: `RequestBodyMethodArgumentResolver`
- **使用示例**:
  ```java
  @PostMapping
  public ApiResponse<User> createUser(@RequestBody UserRequest request) {
      // ...
  }
  ```

### 2.12 `@ResponseBody`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/ResponseBody.java`
- **用途**: 标识方法返回值为响应体（JSON）
- **使用状态**: ⚠️ **部分实现**（框架自动处理，但注解未明确使用）
- **解析器**: `WebControllerScanner.handleReturnValue()` (自动处理)
- **说明**: 框架默认将所有返回值序列化为 JSON，此注解主要用于标记

### 2.13 `@MessageHandler`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/MessageHandler.java`
- **用途**: 标识消息处理器类（协议无关）
- **使用状态**: ✅ **已实现**
- **解析器**: `MessageHandlerRegistry.registerHandler()`, `MessageHandlerInitializer.initialize()`
- **使用示例**:
  ```java
  @MessageHandler(protocol = "TCP")
  public class TcpMessageHandler {
      // ...
  }
  ```

### 2.14 `@TcpHandler`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/TcpHandler.java`
- **用途**: 标识 TCP 消息处理方法
- **使用状态**: ❌ **未实现**
- **解析器**: 无
- **说明**: 应通过 `@MessageHandler` 和协议特定的处理器实现

### 2.15 `@UdpHandler`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/UdpHandler.java`
- **用途**: 标识 UDP 消息处理方法
- **使用状态**: ❌ **未实现**
- **解析器**: 无
- **说明**: 应通过 `@MessageHandler` 和协议特定的处理器实现

### 2.16 `@WebSocketHandler`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/WebSocketHandler.java`
- **用途**: 标识 WebSocket 消息处理方法
- **使用状态**: ❌ **未实现**
- **解析器**: 无
- **说明**: 应通过 `@MessageHandler` 和协议特定的处理器实现

### 2.17 `@MqttHandler`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/web/MqttHandler.java`
- **用途**: 标识 MQTT 消息处理方法
- **使用状态**: ❌ **未实现**
- **解析器**: 无
- **说明**: 应通过 `@MessageHandler` 和协议特定的处理器实现

---

## 3. AOP 注解 (7/7 ✅)

### 3.1 `@Aspect`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/aop/Aspect.java`
- **用途**: 标识切面类
- **使用状态**: ✅ **已实现**
- **解析器**: `AspectJAnnotationProcessor.buildAspectJAdvisors()`, `AspectJAdvisorFactory.isAspect()`
- **使用示例**:
  ```java
  @Aspect
  @Component
  public class LoggingAspect {
      // ...
  }
  ```

### 3.2 `@Pointcut`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/aop/Pointcut.java`
- **用途**: 定义可重用的切点表达式
- **使用状态**: ✅ **已实现**
- **解析器**: `AspectJAdvisorFactory.getAdviceMethods()` (排除 @Pointcut 方法)
- **使用示例**:

  ```java
  @Pointcut("execution(* com.example.service.*.*(..))")
  public void serviceMethods() {}

  @Before("serviceMethods()")
  public void logBefore(JoinPoint joinPoint) {
      // ...
  }
  ```

### 3.3 `@Before`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/aop/Before.java`
- **用途**: 前置通知
- **使用状态**: ✅ **已实现**
- **解析器**: `AspectJAdvisorFactory.getAdvice()`, `AspectJMethodBeforeAdvice`
- **使用示例**:
  ```java
  @Before("execution(* com.example.service.*.*(..))")
  public void logBefore(JoinPoint joinPoint) {
      log.info("Before: {}", joinPoint.getSignature());
  }
  ```

### 3.4 `@After`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/aop/After.java`
- **用途**: 后置通知（无论是否抛出异常）
- **使用状态**: ✅ **已实现**
- **解析器**: `AspectJAdvisorFactory.getAdvice()`, `AspectJAfterAdvice`
- **使用示例**:
  ```java
  @After("execution(* com.example.service.*.*(..))")
  public void logAfter(JoinPoint joinPoint) {
      log.info("After: {}", joinPoint.getSignature());
  }
  ```

### 3.5 `@Around`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/aop/Around.java`
- **用途**: 环绕通知（可以控制方法执行）
- **使用状态**: ✅ **已实现**
- **解析器**: `AspectJAdvisorFactory.getAdvice()`, `AspectJAroundAdvice`
- **使用示例**:
  ```java
  @Around("execution(* com.example.service.*.*(..))")
  public Object logAround(ProceedingJoinPoint pjp) throws Throwable {
      long start = System.currentTimeMillis();
      try {
          return pjp.proceed();
      } finally {
          long duration = System.currentTimeMillis() - start;
          log.info("Method {} took {}ms", pjp.getSignature(), duration);
      }
  }
  ```

### 3.6 `@AfterReturning`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/aop/AfterReturning.java`
- **用途**: 返回后通知（方法正常返回后执行）
- **使用状态**: ✅ **已实现**
- **解析器**: `AspectJAdvisorFactory.getAdvice()`, `AspectJAfterReturningAdvice`
- **使用示例**:
  ```java
  @AfterReturning(value = "execution(* com.example.service.*.*(..))", returning = "result")
  public void logAfterReturning(JoinPoint joinPoint, Object result) {
      log.info("After returning: {}", result);
  }
  ```

### 3.7 `@AfterThrowing`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/aop/AfterThrowing.java`
- **用途**: 异常后通知（方法抛出异常后执行）
- **使用状态**: ✅ **已实现**
- **解析器**: `AspectJAdvisorFactory.getAdvice()`, `AspectJAfterThrowingAdvice`
- **使用示例**:
  ```java
  @AfterThrowing(value = "execution(* com.example.service.*.*(..))", throwing = "ex")
  public void logAfterThrowing(JoinPoint joinPoint, Throwable ex) {
      log.error("Exception in method: {}", joinPoint.getSignature(), ex);
  }
  ```

---

## 4. 持久化注解 (6/11 ✅, 5 ❌)

### 4.1 `@Table`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/persistence/Table.java`
- **用途**: 标识实体类对应的数据库表
- **使用状态**: ✅ **已实现**
- **解析器**: `EntityMetadataParser.parseEntityMetadata()`
- **使用示例**:
  ```java
  @Table(name = "users")
  public class User {
      // ...
  }
  ```

### 4.2 `@Id`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/persistence/Id.java`
- **用途**: 标识主键字段
- **使用状态**: ✅ **已实现**
- **解析器**: `EntityMetadataParser.parseEntityMetadata()`
- **使用示例**:
  ```java
  @Id(keyType = KeyType.AUTO)
  private Long id;
  ```

### 4.3 `@Column`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/persistence/Column.java`
- **用途**: 标识字段对应的数据库列
- **使用状态**: ⚠️ **部分实现**
- **解析器**: `EntityMetadataParser.parse()` (已识别，但属性解析不完整)
- **说明**:
  - 注解已定义，`EntityMetadataParser` 能够识别 `@Column` 注解
  - 支持 `value()` (列名)、`ignore()` (是否忽略) 属性
  - 其他属性（`nullable`、`length`、`comment` 等）已定义但未完全使用
- **使用示例**:
  ```java
  @Column(value = "user_name", nullable = false, length = 50)
  private String userName;
  ```

### 4.4 `@OneToOne`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/persistence/OneToOne.java`
- **用途**: 标识一对一关系
- **使用状态**: ✅ **已实现**
- **解析器**: `EntityMetadataParser.parse()`, `DefaultRelationHandler.handleOneToOne()`
- **设计特点**:
  - 通过 `selfField` 和 `targetField` 明确指定关联字段（与 JPA 的 `mappedBy` 不同）
  - 支持通过中间表维护一对一关系（`joinTable`）
  - 支持级联操作（`cascade`）和加载策略（`fetch`）
- **使用示例**:
  ```java
  @OneToOne(selfField = "id", targetField = "userId", targetTable = "user_profiles")
  private UserProfile profile;
  ```
- **参考文档**: `docs/RELATIONSHIP_MAPPING_ANALYSIS.md`

### 4.5 `@OneToMany`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/persistence/OneToMany.java`
- **用途**: 标识一对多关系
- **使用状态**: ✅ **已实现**
- **解析器**: `EntityMetadataParser.parse()`, `DefaultRelationHandler.handleOneToMany()`
- **设计特点**:
  - 通过 `selfField` 和 `targetField` 明确指定关联字段
  - 支持排序（`orderBy`）和额外条件（`extraCondition`）
  - 支持 Map 映射（`mapKeyField`）
- **使用示例**:
  ```java
  @OneToMany(selfField = "id", targetField = "userId", targetTable = "orders", orderBy = "createTime DESC")
  private List<Order> orders;
  ```
- **参考文档**: `docs/RELATIONSHIP_MAPPING_ANALYSIS.md`

### 4.6 `@ManyToOne`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/persistence/ManyToOne.java`
- **用途**: 标识多对一关系
- **使用状态**: ✅ **已实现**
- **解析器**: `EntityMetadataParser.parse()`, `DefaultRelationHandler.handleManyToOne()`
- **设计特点**:
  - 通过 `selfField` 明确指定外键字段（必需）
  - 默认加载策略为 `EAGER`（立即加载）
  - 支持级联操作和额外条件
- **使用示例**:
  ```java
  @ManyToOne(selfField = "userId", targetField = "id", targetTable = "users")
  private User user;
  ```
- **参考文档**: `docs/RELATIONSHIP_MAPPING_ANALYSIS.md`

### 4.7 `@ManyToMany`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/persistence/ManyToMany.java`
- **用途**: 标识多对多关系
- **使用状态**: ✅ **已实现**
- **解析器**: `EntityMetadataParser.parse()`, `DefaultRelationHandler.handleManyToMany()`
- **设计特点**:
  - 必须指定中间表信息（`joinTable`、`joinSelfColumn`、`joinTargetColumn`）
  - 支持排序和 Map 映射
  - 默认加载策略为 `LAZY`（延迟加载）
- **使用示例**:
  ```java
  @ManyToMany(
      joinTable = "user_roles",
      joinSelfColumn = "user_id",
      joinTargetColumn = "role_id",
      targetTable = "roles"
  )
  private Set<Role> roles;
  ```
- **参考文档**: `docs/RELATIONSHIP_MAPPING_ANALYSIS.md`

### 4.8 `CascadeType` (枚举)

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/persistence/CascadeType.java`
- **用途**: 级联操作类型枚举
- **使用状态**: ✅ **已实现**
- **解析器**: `CascadeHandler` (处理级联操作)
- **支持的类型**:
  - `ALL`: 所有级联操作
  - `PERSIST`: 持久化时级联
  - `MERGE`: 合并时级联
  - `REMOVE`: 删除时级联
  - `REFRESH`: 刷新时级联
  - `DETACH`: 分离时级联
- **使用示例**:
  ```java
  @OneToMany(cascade = {CascadeType.ALL, CascadeType.REMOVE})
  private List<Order> orders;
  ```

### 4.9 `FetchType` (枚举)

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/persistence/FetchType.java`
- **用途**: 数据加载策略枚举
- **使用状态**: ✅ **已实现**
- **解析器**: `DefaultRelationHandler`, `LazyRelationProxy` (延迟加载代理)
- **支持的类型**:
  - `EAGER`: 立即加载（默认用于 `@ManyToOne`）
  - `LAZY`: 延迟加载（默认用于 `@OneToMany`、`@ManyToMany`）
- **使用示例**:
  ```java
  @ManyToOne(fetch = FetchType.LAZY)
  private User user;  // 延迟加载
  ```

---

## 5. 事务注解 (2/2 ✅)

### 5.1 `@Transactional`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/transaction/Transactional.java`
- **用途**: 标识事务方法或类（本地事务）
- **使用状态**: ✅ **已实现**
- **解析器**: `SmartTransactionInterceptor.invoke()`, `TransactionInterceptor`
- **使用示例**:
  ```java
  @Transactional
  public void updateUser(User user) {
      // ...
  }
  ```

### 5.2 `@DistributedTransactional`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/transaction/DistributedTransactional.java`
- **用途**: 标识分布式事务方法或类
- **使用状态**: ✅ **已实现**
- **解析器**: `SmartTransactionInterceptor.invoke()`, `DistributedTransactionInterceptor`
- **使用示例**:
  ```java
  @DistributedTransactional
  public void transferMoney(Long from, Long to, BigDecimal amount) {
      // ...
  }
  ```

---

## 6. 自动配置注解 (2/2 ✅)

### 6.1 `@AutoConfiguration`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/autoconfigure/AutoConfiguration.java`
- **用途**: 标识自动配置类
- **使用状态**: ✅ **已实现**
- **解析器**: `AutoConfigurationProcessor.processAutoConfigurations()`
- **使用示例**:
  ```java
  @AutoConfiguration
  @ConditionalOnClass("com.example.Service")
  public class ExampleAutoConfiguration {
      @Bean
      public ExampleService exampleService() {
          return new ExampleService();
      }
  }
  ```

### 6.2 `@EnableAutoConfiguration`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/autoconfigure/EnableAutoConfiguration.java`
- **用途**: 启用自动配置
- **使用状态**: ✅ **已实现**
- **解析器**: `AutoConfigurationProcessor.processAutoConfigurations()`
- **使用示例**:
  ```java
  @EnableAutoConfiguration
  public class Application {
      // ...
  }
  ```

---

## 7. 条件注解 (3/3 ✅)

### 7.1 `@Conditional`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/condition/Conditional.java`
- **用途**: 条件注解（通用）
- **使用状态**: ✅ **已实现**
- **解析器**: `AutoConfigurationSelector.selectAutoConfigurations()`
- **说明**: 通过 `Condition` 接口实现条件判断

### 7.2 `@ConditionalOnClass`

- **位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ConditionalOnClass.java`
- **用途**: 类路径中存在指定类时生效
- **使用状态**: ✅ **已实现**
- **解析器**: `OnClassCondition.matches()`
- **使用示例**:
  ```java
  @ConditionalOnClass("com.example.Service")
  public class ExampleAutoConfiguration {
      // ...
  }
  ```

### 7.3 `@ConditionalOnMissingClass`

- **位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ConditionalOnMissingClass.java`
- **用途**: 类路径中不存在指定类时生效
- **使用状态**: ✅ **已实现**
- **解析器**: `OnMissingClassCondition.matches()`

### 7.4 `@ConditionalOnBean`

- **位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ConditionalOnBean.java`
- **用途**: 容器中存在指定 Bean 时生效
- **使用状态**: ✅ **已实现**
- **解析器**: `OnBeanCondition.matches()`

### 7.5 `@ConditionalOnMissingBean`

- **位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ConditionalOnMissingBean.java`
- **用途**: 容器中不存在指定 Bean 时生效
- **使用状态**: ✅ **已实现**
- **解析器**: `OnMissingBeanCondition.matches()`

### 7.6 `@ConditionalOnProperty`

- **位置**: `net-framework/net-beans/src/main/java/com/dtc/framework/beans/annotation/ConditionalOnProperty.java`
- **用途**: 配置属性满足条件时生效
- **使用状态**: ✅ **已实现**
- **解析器**: `OnPropertyCondition.matches()`

---

## 8. 上下文注解 (1/1 ✅)

### 8.1 `@ComponentScan`

- **位置**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/context/ComponentScan.java`
- **用途**: 配置组件扫描的基础包
- **使用状态**: ✅ **已实现**
- **解析器**: `ComponentScanConfig.extractComponentScanConfig()`
- **使用示例**:
  ```java
  @ComponentScan(basePackages = {"com.example.service", "com.example.controller"})
  public class Application {
      // ...
  }
  ```

---

## 9. 第三方标准注解

### 9.1 JSR-330 (Jakarta Inject)

- `@Inject` - ✅ **已实现** (`DefaultListableBeanFactory`)
- `@Singleton` - ✅ **已实现** (`DefaultListableBeanFactory`)
- `@Named` - ✅ **已实现** (`DefaultListableBeanFactory`)

### 9.2 JSR-250 (Jakarta Annotations)

- `@PostConstruct` - ✅ **已实现** (使用自定义 `@PostConstruct`)
- `@PreDestroy` - ✅ **已实现** (使用自定义 `@PreDestroy`)
- `@Priority` - ✅ **已实现** (`Interceptor.getOrder()`)

### 9.3 Bean Validation (Jakarta Validation)

- `@Valid` - ✅ **已实现** (`ValidationInterceptor`)
- `@NotNull`, `@Nullable` - ✅ **已实现** (用于参数验证)

---

## 📈 实现状态总结

### ✅ 已完全实现 (45 个)

**IoC 容器** (7): `@Component`, `@Service`, `@Repository`, `@Autowired`, `@Value`, `@PostConstruct`, `@PreDestroy`

**Web 框架** (17): `@RestController`, `@ControllerAdvice`, `@ExceptionHandler`, `@RequestMapping`, `@GetMapping`, `@PostMapping`, `@PutMapping`, `@DeleteMapping`, `@PathVariable`, `@RequestParam`, `@RequestBody`, `@ResponseBody`, `@MessageHandler`, `@TcpHandler`, `@UdpHandler`, `@WebSocketHandler`, `@MqttHandler`

**AOP** (7): `@Aspect`, `@Pointcut`, `@Before`, `@After`, `@Around`, `@AfterReturning`, `@AfterThrowing`

**事务** (2): `@Transactional`, `@DistributedTransactional`

**自动配置** (2): `@AutoConfiguration`, `@EnableAutoConfiguration`

**条件注解** (6): `@Conditional`, `@ConditionalOnClass`, `@ConditionalOnMissingClass`, `@ConditionalOnBean`, `@ConditionalOnMissingBean`, `@ConditionalOnProperty`

**上下文** (1): `@ComponentScan`

**持久化** (2): `@Table`, `@Id`

### ❌ 未实现 (5 个)

**持久化** (5): `@Column` (部分实现), 其他未列出的持久化注解

**说明**:

- `@Column` 已识别但属性解析不完整
- `CascadeType` 和 `FetchType` 是枚举类型，已实现
- 关系映射注解（`@OneToOne`、`@OneToMany`、`@ManyToOne`、`@ManyToMany`）已实现基本功能

---

## 🔧 解析器/处理器映射

| 注解类别         | 解析器/处理器                            | 位置                                                                                                            |
| ---------------- | ---------------------------------------- | --------------------------------------------------------------------------------------------------------------- |
| **IoC 组件扫描** | `ComponentScanner`                       | `core/src/main/java/com/dtc/core/web/ComponentScanner.java`                                                     |
| **依赖注入**     | `DefaultListableBeanFactory`             | `net-framework/net-beans/src/main/java/com/dtc/framework/beans/factory/support/DefaultListableBeanFactory.java` |
| **Web 控制器**   | `WebControllerScanner`                   | `core/src/main/java/com/dtc/core/web/WebControllerScanner.java`                                                 |
| **异常处理**     | `ExceptionHandlerResolver`               | `core/src/main/java/com/dtc/core/web/exception/ExceptionHandlerResolver.java`                                   |
| **参数解析**     | `HandlerMethodArgumentResolverComposite` | `core/src/main/java/com/dtc/core/web/argument/HandlerMethodArgumentResolverComposite.java`                      |
| **事务**         | `SmartTransactionInterceptor`            | `core/src/main/java/com/dtc/core/persistence/transaction/SmartTransactionInterceptor.java`                      |
| **自动配置**     | `AutoConfigurationProcessor`             | `core/src/main/java/com/dtc/core/bootstrap/autoconfigure/AutoConfigurationProcessor.java`                       |
| **条件判断**     | `AutoConfigurationSelector`              | `core/src/main/java/com/dtc/core/bootstrap/autoconfigure/AutoConfigurationSelector.java`                        |
| **实体元数据**   | `EntityMetadataParser`                   | `core/src/main/java/com/dtc/core/persistence/EntityMetadataParser.java`                                         |
| **关系映射处理** | `DefaultRelationHandler`                 | `core/src/main/java/com/dtc/core/persistence/impl/DefaultRelationHandler.java`                                  |
| **级联操作处理** | `CascadeHandler`                         | `core/src/main/java/com/dtc/core/persistence/CascadeHandler.java`                                               |

---

## 🎯 建议和待办事项

### 高优先级

1. **统一 Handler 注解** (建议)

   - 扩展 `@MessageHandler` 支持方法级别使用
   - 标记 `@TcpHandler`、`@UdpHandler`、`@WebSocketHandler`、`@MqttHandler` 为 `@Deprecated`
   - 提供迁移指南和工具
   - 详见 `docs/HANDLER_ANNOTATION_ANALYSIS.md`

2. **完善持久化注解支持** (1 个)
   - 完善 `@Column` 注解的属性解析（`nullable`、`length`、`comment` 等）
   - 完善关系映射注解的高级功能（外键管理、Join Table 自动生成等）
   - 详见 `docs/RELATIONSHIP_MAPPING_ANALYSIS.md`

### 中优先级

3. **文档完善**
   - 为每个已实现的注解添加使用示例
   - 为未实现的注解添加"待实现"标记

---

## 📚 相关文档

- [注解对比说明](ANNOTATION_COMPARISON.md) - Spring vs JSR-330 注解对比
- [Handler 注解分析](HANDLER_ANNOTATION_ANALYSIS.md) - Handler 注解设计分析和统一方案
- [关系映射注解分析](RELATIONSHIP_MAPPING_ANALYSIS.md) - 关系映射注解分析和实现状态
- [AOP 注解使用指南](AOP_ANNOTATION_USAGE.md) - AOP 注解使用指南
- [依赖注入指南](DEPENDENCY_INJECTION_GUIDE.md) - IoC 容器使用指南
- [Web 应用开发指南](WEB_APPLICATION_DEVELOPMENT_GUIDE.md) - Web 框架使用指南

---

_最后更新: 2025.12.17_
