# 分层架构设计文档

## 📋 概述

参考 Spring Framework 的设计，我们实现了标准的分层架构，让开发者可以像使用 Spring Boot 那样编写业务代码。

## 🏗️ 架构层次

### 1. Controller 层（控制器层）
- **职责**：处理 HTTP 请求和响应
- **注解**：`@RestController`, `@RequestMapping`, `@GetMapping`, `@PostMapping` 等
- **特点**：
  - 注入 Service 层处理业务逻辑
  - 返回业务对象，框架自动转换为 JSON 响应
  - 不需要直接操作 `HttpResponseHandler`

### 2. Service 层（服务层）
- **职责**：处理业务逻辑
- **注解**：`@Service`
- **特点**：
  - 注入 Repository 层进行数据访问
  - 封装业务规则和流程
  - 可被多个 Controller 复用

### 3. Repository 层（数据访问层）
- **职责**：数据持久化操作
- **注解**：`@Repository`
- **特点**：
  - 封装数据访问逻辑
  - 可替换不同的数据源（数据库、缓存等）
  - 提供统一的数据访问接口

### 4. Model 层（模型层）
- **职责**：定义业务实体
- **特点**：
  - 纯 POJO 类
  - 包含业务实体的属性和方法

## 📝 使用示例

### Controller 示例

```java
@RestController
@RequestMapping("/api/users")
@Singleton
public class UserController {

    private final UserService userService;

    @Inject
    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public Map<String, List<User>> getUsers() {
        List<User> users = userService.getAllUsers();
        return Map.of("users", users);
    }

    @PostMapping
    public Map<String, Object> createUser(@RequestBody User user) {
        User created = userService.createUser(user);
        return Map.of(
                "message", "User created successfully",
                "id", created.getId());
    }

    @GetMapping("/{id}")
    public User getUser(@PathVariable("id") String id) {
        return userService.getUserById(id);
    }
}
```

### Service 示例

```java
@Service
@Singleton
public class UserService {

    private final UserRepository userRepository;

    @Inject
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User getUserById(String id) {
        return userRepository.findById(id);
    }

    public User createUser(User user) {
        return userRepository.save(user);
    }
}
```

### Repository 示例

```java
@Repository
@Singleton
public class UserRepository {

    private final Map<String, User> users = new ConcurrentHashMap<>();

    public List<User> findAll() {
        return new ArrayList<>(users.values());
    }

    public User findById(String id) {
        return users.get(id);
    }

    public User save(User user) {
        if (user.getId() == null) {
            user.setId(String.valueOf(System.currentTimeMillis()));
        }
        users.put(user.getId(), user);
        return user;
    }
}
```

## ✨ 核心特性

### 1. 自动响应转换
- Controller 方法可以返回业务对象（`User`, `List<User>`, `Map` 等）
- 框架自动将返回值转换为 JSON 响应
- 如果返回 `HttpResponseEx`，则直接使用

### 2. 依赖注入
- 使用 `@Inject` 进行依赖注入
- 支持构造函数注入
- 所有 `@Service`、`@Repository`、`@RestController` 都会被自动扫描和注册

### 3. 注解驱动
- `@Service`：标识服务层组件
- `@Repository`：标识数据访问层组件
- `@RestController`：标识 REST 控制器
- 所有注解都基于 `@Component`，支持自动扫描

## 🔄 与 Spring 的对比

| 特性 | Spring Framework | 本框架 |
|------|-----------------|--------|
| Controller | `@RestController` | `@RestController` |
| Service | `@Service` | `@Service` |
| Repository | `@Repository` | `@Repository` |
| 依赖注入 | `@Autowired` | `@Inject` |
| 响应转换 | `@ResponseBody` | 自动转换 |
| 参数绑定 | `@PathVariable`, `@RequestParam`, `@RequestBody` | 相同 |

## 📦 已实现的组件

### 注解
- ✅ `@Service` - 服务层注解
- ✅ `@Repository` - 数据访问层注解
- ✅ `@ResponseBody` - 响应体注解（可选，已自动支持）

### 示例实现
- ✅ `UserController` - 用户控制器
- ✅ `UserService` - 用户服务
- ✅ `UserRepository` - 用户数据访问
- ✅ `User` - 用户实体
- ✅ `OrderController`, `OrderService`, `OrderRepository`, `Order`
- ✅ `ProductController`, `ProductService`, `ProductRepository`, `Product`

## 🚀 优势

1. **清晰的职责分离**：Controller 只处理 HTTP，Service 处理业务，Repository 处理数据
2. **易于测试**：各层可独立测试
3. **易于维护**：业务逻辑集中在 Service 层
4. **符合 Spring 习惯**：开发者可以无缝迁移
5. **自动转换**：无需手动创建 JSON 响应

## 📚 下一步

- [ ] 实现异常处理机制（`@ControllerAdvice`, `@ExceptionHandler`）
- [ ] 实现参数验证（`@Valid`, `@NotNull` 等）
- [ ] 实现事务管理（`@Transactional`）
- [ ] 实现 AOP 支持（方法拦截、日志等）

