# 使用 Network Service Template 开发 Web 应用指南

## 📋 目录

1. [快速开始](#快速开始)
2. [项目结构](#项目结构)
3. [创建 REST 控制器](#创建-rest-控制器)
4. [依赖注入](#依赖注入)
5. [数据持久化](#数据持久化)
6. [完整示例](#完整示例)
7. [启动应用](#启动应用)
8. [常见问题](#常见问题)

---

## 🚀 快速开始

### 1. 环境要求

- **JDK**: 17+ (推荐 21)
- **Maven**: 3.8+
- **数据库**: MySQL/PostgreSQL/H2 (可选，用于持久化)

### 2. 创建项目结构

在 `extensions` 目录下创建你的扩展模块，或直接在 `core` 模块中添加业务代码：

```
your-project/
├── src/main/java/com/yourcompany/
│   ├── controller/          # REST 控制器
│   ├── service/            # 业务服务层
│   ├── repository/         # 数据访问层
│   ├── model/              # 数据模型
│   └── config/             # 配置类
└── pom.xml
```

---

## 📁 项目结构

### 推荐的项目结构

```
com.yourcompany
├── controller/
│   ├── UserController.java
│   └── ProductController.java
├── service/
│   ├── UserService.java
│   └── ProductService.java
├── repository/
│   ├── UserRepository.java
│   └── ProductRepository.java
├── model/
│   ├── User.java
│   └── Product.java
└── config/
    └── AppConfig.java
```

---

## 🎯 创建 REST 控制器

### 1. 基本控制器

```java
package com.yourcompany.controller;

import com.dtc.annotations.web.*;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/users")
@Singleton
public class UserController {

    private static final Logger log = LoggerFactory.getLogger(UserController.class);

    @Inject
    private UserService userService;

    /**
     * GET /api/users/{id}
     * 根据ID获取用户
     */
    @GetMapping("/{id}")
    public UserResponse getUser(@PathVariable Long id) {
        log.info("Getting user with id: {}", id);
        User user = userService.findById(id);
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }

    /**
     * GET /api/users?page=0&size=10
     * 分页获取用户列表
     */
    @GetMapping
    public UserListResponse getUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        log.info("Getting users: page={}, size={}", page, size);
        List<User> users = userService.findAll(page, size);
        return new UserListResponse(users);
    }

    /**
     * POST /api/users
     * 创建新用户
     */
    @PostMapping
    public UserResponse createUser(@RequestBody UserRequest request) {
        log.info("Creating user: {}", request);
        User user = userService.create(request.getName(), request.getEmail());
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }

    /**
     * PUT /api/users/{id}
     * 更新用户
     */
    @PutMapping("/{id}")
    public UserResponse updateUser(
            @PathVariable Long id,
            @RequestBody UserRequest request) {
        log.info("Updating user {}: {}", id, request);
        User user = userService.update(id, request.getName(), request.getEmail());
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }

    /**
     * DELETE /api/users/{id}
     * 删除用户
     */
    @DeleteMapping("/{id}")
    public void deleteUser(@PathVariable Long id) {
        log.info("Deleting user with id: {}", id);
        userService.delete(id);
    }
}
```

### 2. 支持的注解

#### 控制器注解

- `@RestController` - 标识 REST 控制器类
- `@RequestMapping(value = "/path")` - 类级别的路径映射

#### HTTP 方法注解

- `@GetMapping(value = "/path")` - GET 请求
- `@PostMapping(value = "/path")` - POST 请求
- `@PutMapping(value = "/path")` - PUT 请求
- `@DeleteMapping(value = "/path")` - DELETE 请求

#### 参数注解

- `@PathVariable` - 路径变量，如 `/users/{id}` 中的 `id`
- `@RequestParam` - 查询参数，如 `?page=1&size=10`
- `@RequestBody` - 请求体（JSON 格式）

### 3. 导入语句

```java
import com.dtc.annotations.web.RestController;
import com.dtc.annotations.web.RequestMapping;
import com.dtc.annotations.web.GetMapping;
import com.dtc.annotations.web.PostMapping;
import com.dtc.annotations.web.PutMapping;
import com.dtc.annotations.web.DeleteMapping;
import com.dtc.annotations.web.PathVariable;
import com.dtc.annotations.web.RequestParam;
import com.dtc.annotations.web.RequestBody;
```

---

## 💉 依赖注入

### 1. 使用 @Inject 注解

```java
@Singleton
public class UserService {

    private final UserRepository userRepository;

    @Inject
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // 或者使用字段注入
    @Inject
    private UserRepository userRepository;
}
```

### 2. 使用 @Singleton 注解

```java
@Singleton  // 单例模式
public class UserService {
    // ...
}
```

### 3. 依赖注入的注解

- `@Inject` - 依赖注入（来自 `jakarta.inject.Inject`）
- `@Singleton` - 单例模式（来自 `jakarta.inject.Singleton`）

---

## 💾 数据持久化

### 1. 定义实体类

```java
package com.yourcompany.model;

import com.dtc.core.persistence.annotations.Id;
import com.dtc.core.persistence.annotations.Table;
import com.dtc.core.persistence.annotations.KeyType;

@Table(name = "users")
public class User {

    @Id(keyType = KeyType.AUTO)
    private Long id;

    private String name;
    private String email;

    // 构造函数
    public User() {}

    public User(String name, String email) {
        this.name = name;
        this.email = email;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}
```

### 2. 创建 Repository

```java
package com.yourcompany.repository;

import com.dtc.core.persistence.JdbcRepository;
import com.dtc.core.persistence.DataSourceProvider;
import com.dtc.annotations.ioc.Repository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import com.yourcompany.model.User;

@Repository
@Singleton
public class UserRepository extends JdbcRepository<User, Long> {

    @Inject
    public UserRepository(DataSourceProvider provider) {
        super(provider);
    }

    // 可以添加自定义查询方法
    public User findByEmail(String email) {
        return query("SELECT * FROM users WHERE email = ?", email);
    }
}
```

### 3. 使用事务

```java
package com.yourcompany.service;

import com.dtc.core.persistence.transaction.Transactional;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

@Singleton
public class UserService {

    @Inject
    private UserRepository userRepository;

    /**
     * 只读事务（自动路由到从库）
     */
    @Transactional(readOnly = true)
    public User findById(Long id) {
        return userRepository.findById(id);
    }

    /**
     * 写事务（自动路由到主库，异常时回滚）
     */
    @Transactional(readOnly = false)
    public User create(String name, String email) {
        User user = new User(name, email);
        return userRepository.save(user);
    }

    /**
     * 分布式事务（跨服务事务）
     */
    @DistributedTransactional
    public void createWithDistributedTransaction(User user) {
        // 跨多个服务的操作
        userRepository.save(user);
        // 调用其他服务...
    }
}
```

---

## 📝 完整示例

### 1. 请求/响应模型

```java
package com.yourcompany.model;

// 请求模型
public class UserRequest {
    private String name;
    private String email;

    // Getters and Setters
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}

// 响应模型
public class UserResponse {
    private Long id;
    private String name;
    private String email;

    public UserResponse(Long id, String name, String email) {
        this.id = id;
        this.name = name;
        this.email = email;
    }

    // Getters
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
}

// 列表响应模型
public class UserListResponse {
    private List<UserResponse> users;
    private int total;

    public UserListResponse(List<UserResponse> users, int total) {
        this.users = users;
        this.total = total;
    }

    // Getters
    public List<UserResponse> getUsers() { return users; }
    public int getTotal() { return total; }
}
```

### 2. Service 层

```java
package com.yourcompany.service;

import com.dtc.core.persistence.transaction.Transactional;
import com.yourcompany.model.User;
import com.yourcompany.repository.UserRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;

@Singleton
public class UserService {

    private final UserRepository userRepository;

    @Inject
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public User findById(Long id) {
        return userRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<User> findAll(int page, int size) {
        int offset = page * size;
        return userRepository.query("SELECT * FROM users LIMIT ? OFFSET ?", size, offset);
    }

    @Transactional(readOnly = false)
    public User create(String name, String email) {
        User user = new User(name, email);
        return userRepository.save(user);
    }

    @Transactional(readOnly = false)
    public User update(Long id, String name, String email) {
        User user = userRepository.findById(id);
        if (user == null) {
            throw new RuntimeException("User not found: " + id);
        }
        user.setName(name);
        user.setEmail(email);
        return userRepository.update(user);
    }

    @Transactional(readOnly = false)
    public void delete(Long id) {
        userRepository.deleteById(id);
    }
}
```

### 3. Controller 层

```java
package com.yourcompany.controller;

import com.dtc.annotations.web.*;
import com.yourcompany.model.*;
import com.yourcompany.service.UserService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/users")
@Singleton
public class UserController {

    private static final Logger log = LoggerFactory.getLogger(UserController.class);

    private final UserService userService;

    @Inject
    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/{id}")
    public UserResponse getUser(@PathVariable Long id) {
        log.info("Getting user with id: {}", id);
        User user = userService.findById(id);
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }

    @GetMapping
    public UserListResponse getUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        log.info("Getting users: page={}, size={}", page, size);
        List<User> users = userService.findAll(page, size);
        List<UserResponse> userResponses = users.stream()
            .map(u -> new UserResponse(u.getId(), u.getName(), u.getEmail()))
            .collect(Collectors.toList());
        return new UserListResponse(userResponses, userResponses.size());
    }

    @PostMapping
    public UserResponse createUser(@RequestBody UserRequest request) {
        log.info("Creating user: {}", request);
        User user = userService.create(request.getName(), request.getEmail());
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }

    @PutMapping("/{id}")
    public UserResponse updateUser(
            @PathVariable Long id,
            @RequestBody UserRequest request) {
        log.info("Updating user {}: {}", id, request);
        User user = userService.update(id, request.getName(), request.getEmail());
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }

    @DeleteMapping("/{id}")
    public void deleteUser(@PathVariable Long id) {
        log.info("Deleting user with id: {}", id);
        userService.delete(id);
    }
}
```

---

## 🚀 启动应用

### 1. 运行主类

```bash
# 编译项目
mvn clean install

# 运行主类
java -cp target/classes com.dtc.core.NetworkService
```

### 2. 控制器自动扫描

框架会在启动时自动扫描 `com` 包下的所有 `@RestController` 注解的类，并注册路由。

扫描配置在 `HttpExtension` 中：

```java
// 在 HttpExtension.extensionStart() 方法中
scanner.scanAndRegister("com");  // 扫描 com 包及其子包
```

### 3. 验证应用

启动后，访问以下端点验证：

```bash
# 获取用户列表
curl http://localhost:8080/api/users

# 获取单个用户
curl http://localhost:8080/api/users/1

# 创建用户
curl -X POST http://localhost:8080/api/users \
  -H "Content-Type: application/json" \
  -d '{"name":"John Doe","email":"john@example.com"}'

# 更新用户
curl -X PUT http://localhost:8080/api/users/1 \
  -H "Content-Type: application/json" \
  -d '{"name":"Jane Doe","email":"jane@example.com"}'

# 删除用户
curl -X DELETE http://localhost:8080/api/users/1
```

---

## ❓ 常见问题

### 1. 控制器没有被扫描到

**问题**: 控制器方法没有被注册，访问 404

**解决方案**:

- 确保控制器类在 `com` 包或其子包下
- 确保控制器类有 `@RestController` 注解
- 确保控制器类被注册为 Bean（使用 `@Singleton` 或通过 IoC 容器注册）
- 检查启动日志，确认扫描过程

### 2. 依赖注入失败

**问题**: `NullPointerException` 或 `No bean found`

**解决方案**:

- 确保被注入的类有 `@Singleton` 注解
- 确保构造函数或字段有 `@Inject` 注解
- 检查类是否在 IoC 容器的扫描范围内

### 3. 事务不生效

**问题**: 数据库操作没有回滚

**解决方案**:

- 确保方法有 `@Transactional` 注解
- 确保异常被抛出（不会被捕获）
- 检查数据源配置是否正确

### 4. JSON 序列化问题

**问题**: 返回的对象没有被序列化为 JSON

**解决方案**:

- 确保返回的对象有 getter 方法
- 检查响应头 `Content-Type` 是否为 `application/json`
- 确保 Jackson 或类似的 JSON 库在 classpath 中

### 5. 路径变量解析失败

**问题**: `@PathVariable` 参数为 null

**解决方案**:

- 确保路径模板与方法参数名匹配：`@GetMapping("/{id}")` 对应 `@PathVariable Long id`
- 检查 URL 路径是否正确
- 确保路径变量类型可以正确转换（Long, String 等）

---

## 📚 更多资源

- [Web 框架使用示例](WEB_FRAMEWORK_USAGE_EXAMPLE.md)
- [持久化框架文档](PERSISTENCE_FRAMEWORK.md)
- [IoC 容器使用指南](IOC_FRAMEWORK_USAGE_EXAMPLE.md)
- [项目 README](../README.md)

---

## 🎯 最佳实践

1. **分层架构**: 遵循 Controller -> Service -> Repository 的分层结构
2. **依赖注入**: 优先使用构造函数注入，避免字段注入
3. **事务管理**: 在 Service 层使用 `@Transactional`，而不是 Controller 层
4. **异常处理**: 在 Service 层抛出业务异常，在 Controller 层处理
5. **日志记录**: 使用 SLF4J 记录关键操作和错误
6. **代码组织**: 将相关功能组织在同一个包下

---

_祝你开发愉快！如有问题，请查看项目文档或提交 Issue。_
