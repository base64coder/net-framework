# Network Container 使用示例

## 📋 概述

本文提供Network Container的完整使用示例，展示如何在实际项目中使用Network Container进行依赖注入和Bean管理。

## 🏗️ 项目结构

```
examples/
├── src/main/java/com/example/
│   ├── Application.java                 # 应用程序启动类
│   ├── model/
│   │   └── User.java                   # 用户模型
│   ├── service/
│   │   ├── UserService.java            # 用户服务
│   │   └── EmailService.java           # 邮件服务
│   ├── repository/
│   │   └── UserRepository.java         # 用户仓储
│   └── controller/
│       └── UserController.java        # 用户控制器
└── pom.xml                            # Maven配置
```

## 🔧 具体实现

### 1. **用户模型**

```java
// 文件: examples/src/main/java/com/example/model/User.java
package com.example.model;

import java.time.LocalDateTime;

/**
 * 用户模型
 */
public class User {
    
    private Long id;
    private String name;
    private String email;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    // 构造函数
    public User() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }
    
    public User(Long id, String name, String email) {
        this();
        this.id = id;
        this.name = name;
        this.email = email;
    }
    
    // Getter和Setter方法
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getName() {
        return name;
    }
    
    public void setName(String name) {
        this.name = name;
    }
    
    public String getEmail() {
        return email;
    }
    
    public void setEmail(String email) {
        this.email = email;
    }
    
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
    
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
    
    @Override
    public String toString() {
        return "User{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", email='" + email + '\'' +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
```

### 2. **用户仓储**

```java
// 文件: examples/src/main/java/com/example/repository/UserRepository.java
package com.example.repository;

import com.dtc.core.container.annotations.Repository;
import com.dtc.core.container.annotations.PostConstruct;
import com.dtc.core.container.annotations.PreDestroy;
import com.example.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 用户仓储实现
 * 模拟数据库操作
 */
@Repository
public class UserRepository {
    
    private static final Logger log = LoggerFactory.getLogger(UserRepository.class);
    
    // 模拟数据库存储
    private final Map<Long, User> userDatabase = new ConcurrentHashMap<>();
    private final AtomicLong idGenerator = new AtomicLong(1);
    
    @PostConstruct
    public void init() {
        log.info("🚀 UserRepository initialized");
        
        // 初始化一些测试数据
        User user1 = new User(idGenerator.getAndIncrement(), "张三", "zhangsan@example.com");
        User user2 = new User(idGenerator.getAndIncrement(), "李四", "lisi@example.com");
        User user3 = new User(idGenerator.getAndIncrement(), "王五", "wangwu@example.com");
        
        userDatabase.put(user1.getId(), user1);
        userDatabase.put(user2.getId(), user2);
        userDatabase.put(user3.getId(), user3);
        
        log.info("📊 Initialized with {} users", userDatabase.size());
    }
    
    @PreDestroy
    public void destroy() {
        log.info("🔄 UserRepository destroyed");
        userDatabase.clear();
    }
    
    /**
     * 根据ID查找用户
     */
    public User findById(Long id) {
        log.debug("Finding user by id: {}", id);
        return userDatabase.get(id);
    }
    
    /**
     * 保存用户
     */
    public User save(User user) {
        log.debug("Saving user: {}", user);
        
        if (user.getId() == null) {
            user.setId(idGenerator.getAndIncrement());
        }
        
        user.setUpdatedAt(java.time.LocalDateTime.now());
        userDatabase.put(user.getId(), user);
        
        return user;
    }
    
    /**
     * 删除用户
     */
    public boolean deleteById(Long id) {
        log.debug("Deleting user by id: {}", id);
        return userDatabase.remove(id) != null;
    }
    
    /**
     * 查找所有用户
     */
    public List<User> findAll() {
        log.debug("Finding all users");
        return new ArrayList<>(userDatabase.values());
    }
    
    /**
     * 根据名称查找用户
     */
    public List<User> findByName(String name) {
        log.debug("Finding users by name: {}", name);
        return userDatabase.values().stream()
                .filter(user -> user.getName().contains(name))
                .collect(java.util.stream.Collectors.toList());
    }
    
    /**
     * 获取用户总数
     */
    public long count() {
        return userDatabase.size();
    }
}
```

### 3. **邮件服务**

```java
// 文件: examples/src/main/java/com/example/service/EmailService.java
package com.example.service;

import com.dtc.core.container.annotations.Service;
import com.dtc.core.container.annotations.PostConstruct;
import com.dtc.core.container.annotations.PreDestroy;
import com.example.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 邮件服务
 * 负责发送邮件通知
 */
@Service
public class EmailService {
    
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    
    @PostConstruct
    public void init() {
        log.info("🚀 EmailService initialized");
    }
    
    @PreDestroy
    public void destroy() {
        log.info("🔄 EmailService destroyed");
    }
    
    /**
     * 发送欢迎邮件
     */
    public void sendWelcomeEmail(User user) {
        log.info("📧 Sending welcome email to: {}", user.getEmail());
        
        // 模拟发送邮件
        try {
            Thread.sleep(100); // 模拟网络延迟
            log.info("✅ Welcome email sent successfully to: {}", user.getEmail());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("❌ Failed to send welcome email", e);
        }
    }
    
    /**
     * 发送更新通知邮件
     */
    public void sendUpdateNotification(User user) {
        log.info("📧 Sending update notification to: {}", user.getEmail());
        
        // 模拟发送邮件
        try {
            Thread.sleep(100); // 模拟网络延迟
            log.info("✅ Update notification sent successfully to: {}", user.getEmail());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("❌ Failed to send update notification", e);
        }
    }
    
    /**
     * 发送删除确认邮件
     */
    public void sendDeletionConfirmation(User user) {
        log.info("📧 Sending deletion confirmation to: {}", user.getEmail());
        
        // 模拟发送邮件
        try {
            Thread.sleep(100); // 模拟网络延迟
            log.info("✅ Deletion confirmation sent successfully to: {}", user.getEmail());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("❌ Failed to send deletion confirmation", e);
        }
    }
}
```

### 4. **用户服务**

```java
// 文件: examples/src/main/java/com/example/service/UserService.java
package com.example.service;

import com.dtc.core.container.annotations.Service;
import com.dtc.core.container.annotations.Autowired;
import com.dtc.core.container.annotations.PostConstruct;
import com.dtc.core.container.annotations.PreDestroy;
import com.example.repository.UserRepository;
import com.example.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * 用户服务
 * 业务逻辑层
 */
@Service
public class UserService {
    
    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private EmailService emailService;
    
    @PostConstruct
    public void init() {
        log.info("🚀 UserService initialized");
    }
    
    @PreDestroy
    public void destroy() {
        log.info("🔄 UserService destroyed");
    }
    
    /**
     * 根据ID查找用户
     */
    public User findById(Long id) {
        log.debug("Finding user by id: {}", id);
        User user = userRepository.findById(id);
        
        if (user == null) {
            log.warn("User not found with id: {}", id);
        }
        
        return user;
    }
    
    /**
     * 创建新用户
     */
    public User createUser(String name, String email) {
        log.info("Creating new user: {} ({})", name, email);
        
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        
        User savedUser = userRepository.save(user);
        
        // 发送欢迎邮件
        emailService.sendWelcomeEmail(savedUser);
        
        log.info("✅ User created successfully: {}", savedUser);
        return savedUser;
    }
    
    /**
     * 更新用户信息
     */
    public User updateUser(Long id, String name, String email) {
        log.info("Updating user: {} -> {} ({})", id, name, email);
        
        User user = userRepository.findById(id);
        if (user == null) {
            log.warn("User not found with id: {}", id);
            return null;
        }
        
        user.setName(name);
        user.setEmail(email);
        
        User updatedUser = userRepository.save(user);
        
        // 发送更新通知邮件
        emailService.sendUpdateNotification(updatedUser);
        
        log.info("✅ User updated successfully: {}", updatedUser);
        return updatedUser;
    }
    
    /**
     * 删除用户
     */
    public boolean deleteUser(Long id) {
        log.info("Deleting user: {}", id);
        
        User user = userRepository.findById(id);
        if (user == null) {
            log.warn("User not found with id: {}", id);
            return false;
        }
        
        // 发送删除确认邮件
        emailService.sendDeletionConfirmation(user);
        
        boolean deleted = userRepository.deleteById(id);
        
        if (deleted) {
            log.info("✅ User deleted successfully: {}", id);
        } else {
            log.warn("❌ Failed to delete user: {}", id);
        }
        
        return deleted;
    }
    
    /**
     * 获取所有用户
     */
    public List<User> getAllUsers() {
        log.debug("Getting all users");
        return userRepository.findAll();
    }
    
    /**
     * 根据名称搜索用户
     */
    public List<User> searchUsersByName(String name) {
        log.debug("Searching users by name: {}", name);
        return userRepository.findByName(name);
    }
    
    /**
     * 获取用户总数
     */
    public long getUserCount() {
        return userRepository.count();
    }
}
```

### 5. **用户控制器**

```java
// 文件: examples/src/main/java/com/example/controller/UserController.java
package com.example.controller;

import com.dtc.core.container.annotations.Component;
import com.dtc.core.container.annotations.Autowired;
import com.dtc.core.container.annotations.PostConstruct;
import com.dtc.core.container.annotations.PreDestroy;
import com.example.service.UserService;
import com.example.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * 用户控制器
 * 处理用户相关的HTTP请求
 */
@Component
public class UserController {
    
    private static final Logger log = LoggerFactory.getLogger(UserController.class);
    
    @Autowired
    private UserService userService;
    
    @PostConstruct
    public void init() {
        log.info("🚀 UserController initialized");
    }
    
    @PreDestroy
    public void destroy() {
        log.info("🔄 UserController destroyed");
    }
    
    /**
     * 获取用户信息
     */
    public User getUser(Long id) {
        log.info("📥 GET /users/{}", id);
        return userService.findById(id);
    }
    
    /**
     * 创建用户
     */
    public User createUser(String name, String email) {
        log.info("📥 POST /users - name: {}, email: {}", name, email);
        return userService.createUser(name, email);
    }
    
    /**
     * 更新用户
     */
    public User updateUser(Long id, String name, String email) {
        log.info("📥 PUT /users/{} - name: {}, email: {}", id, name, email);
        return userService.updateUser(id, name, email);
    }
    
    /**
     * 删除用户
     */
    public boolean deleteUser(Long id) {
        log.info("📥 DELETE /users/{}", id);
        return userService.deleteUser(id);
    }
    
    /**
     * 获取所有用户
     */
    public List<User> getAllUsers() {
        log.info("📥 GET /users");
        return userService.getAllUsers();
    }
    
    /**
     * 搜索用户
     */
    public List<User> searchUsers(String name) {
        log.info("📥 GET /users/search?name={}", name);
        return userService.searchUsersByName(name);
    }
    
    /**
     * 获取用户统计信息
     */
    public UserStats getUserStats() {
        log.info("📥 GET /users/stats");
        
        long totalUsers = userService.getUserCount();
        List<User> allUsers = userService.getAllUsers();
        
        return new UserStats(totalUsers, allUsers.size());
    }
    
    /**
     * 用户统计信息内部类
     */
    public static class UserStats {
        private final long totalUsers;
        private final int activeUsers;
        
        public UserStats(long totalUsers, int activeUsers) {
            this.totalUsers = totalUsers;
            this.activeUsers = activeUsers;
        }
        
        public long getTotalUsers() {
            return totalUsers;
        }
        
        public int getActiveUsers() {
            return activeUsers;
        }
        
        @Override
        public String toString() {
            return "UserStats{" +
                    "totalUsers=" + totalUsers +
                    ", activeUsers=" + activeUsers +
                    '}';
        }
    }
}
```

### 6. **应用程序启动类**

```java
// 文件: examples/src/main/java/com/example/Application.java
package com.example;

import com.dtc.core.container.NetworkApplicationContext;
import com.dtc.core.config.ServerConfiguration;
import com.example.service.UserService;
import com.example.controller.UserController;
import com.example.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 应用程序启动类
 * 演示Network Container的使用
 */
public class Application {
    
    private static final Logger log = LoggerFactory.getLogger(Application.class);
    
    public static void main(String[] args) {
        log.info("🚀 Starting Network Container Application...");
        
        // 创建配置
        ServerConfiguration config = ServerConfiguration.builder()
                .serverName("Network Container Demo")
                .serverVersion("1.0.0")
                .dataFolder("data")
                .configFolder("conf")
                .extensionsFolder("extensions")
                .build();
        
        // 创建应用上下文
        NetworkApplicationContext context = new NetworkApplicationContext(config);
        
        try {
            // 刷新容器
            log.info("🔄 Refreshing Network Application Context...");
            context.refresh();
            
            // 获取服务
            UserService userService = context.getBean(UserService.class);
            UserController userController = context.getBean(UserController.class);
            
            if (userService == null || userController == null) {
                log.error("❌ Failed to get required beans");
                return;
            }
            
            log.info("✅ Network Container initialized successfully");
            
            // 演示业务逻辑
            demonstrateBusinessLogic(userService, userController);
            
        } catch (Exception e) {
            log.error("❌ Application failed", e);
        } finally {
            // 关闭容器
            log.info("🔄 Closing Network Application Context...");
            context.close();
            log.info("✅ Application completed successfully");
        }
    }
    
    /**
     * 演示业务逻辑
     */
    private static void demonstrateBusinessLogic(UserService userService, UserController userController) {
        log.info("🎯 Demonstrating business logic...");
        
        // 1. 获取所有用户
        log.info("📋 Getting all users:");
        userService.getAllUsers().forEach(user -> log.info("  - {}", user));
        
        // 2. 创建新用户
        log.info("➕ Creating new user:");
        User newUser = userService.createUser("赵六", "zhaoliu@example.com");
        log.info("  - Created: {}", newUser);
        
        // 3. 更新用户
        log.info("✏️ Updating user:");
        User updatedUser = userService.updateUser(newUser.getId(), "赵六六", "zhaoliuliu@example.com");
        log.info("  - Updated: {}", updatedUser);
        
        // 4. 搜索用户
        log.info("🔍 Searching users by name '赵':");
        userService.searchUsersByName("赵").forEach(user -> log.info("  - {}", user));
        
        // 5. 获取用户统计
        log.info("📊 User statistics:");
        UserController.UserStats stats = userController.getUserStats();
        log.info("  - {}", stats);
        
        // 6. 删除用户
        log.info("🗑️ Deleting user:");
        boolean deleted = userService.deleteUser(updatedUser.getId());
        log.info("  - Deleted: {}", deleted);
        
        // 7. 最终统计
        log.info("📊 Final user count: {}", userService.getUserCount());
    }
}
```

### 7. **Maven配置**

```xml
<!-- 文件: examples/pom.xml -->
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 
         http://maven.apache.org/xsd/maven-4.0.0.xsd">
    
    <modelVersion>4.0.0</modelVersion>
    
    <groupId>com.example</groupId>
    <artifactId>network-container-demo</artifactId>
    <version>1.0.0</version>
    <packaging>jar</packaging>
    
    <name>Network Container Demo</name>
    <description>Network Container使用示例</description>
    
    <properties>
        <maven.compiler.source>11</maven.compiler.source>
        <maven.compiler.target>11</maven.compiler.target>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    </properties>
    
    <dependencies>
        <!-- Network Service Template Core -->
        <dependency>
            <groupId>com.dtc</groupId>
            <artifactId>core</artifactId>
            <version>1.0-SNAPSHOT</version>
        </dependency>
        
        <!-- Logging -->
        <dependency>
            <groupId>org.slf4j</groupId>
            <artifactId>slf4j-api</artifactId>
            <version>1.7.36</version>
        </dependency>
        
        <dependency>
            <groupId>ch.qos.logback</groupId>
            <artifactId>logback-classic</artifactId>
            <version>1.2.12</version>
        </dependency>
    </dependencies>
    
    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <version>3.11.0</version>
                <configuration>
                    <source>11</source>
                    <target>11</target>
                </configuration>
            </plugin>
            
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-exec-plugin</artifactId>
                <version>3.1.0</version>
                <configuration>
                    <mainClass>com.example.Application</mainClass>
                </configuration>
            </plugin>
        </plugins>
    </build>
</project>
```

## 🚀 运行示例

### 1. **编译项目**

```bash
cd examples
mvn clean compile
```

### 2. **运行应用程序**

```bash
mvn exec:java -Dexec.mainClass="com.example.Application"
```

### 3. **预期输出**

```
🚀 Starting Network Container Application...
🔄 Refreshing Network Application Context...
🔍 Scanning components in package: com.example
📝 Registered component: userRepository -> com.example.repository.UserRepository
📝 Registered component: emailService -> com.example.service.EmailService
📝 Registered component: userService -> com.example.service.UserService
📝 Registered component: userController -> com.example.controller.UserController
✅ Found 4 components
🔧 Creating Guice injector...
✅ Guice injector created successfully
🏗️ Initializing singleton beans...
🚀 UserRepository initialized
📊 Initialized with 3 users
🚀 EmailService initialized
🚀 UserService initialized
🚀 UserController initialized
✅ Network Application Context refreshed successfully
✅ Network Container initialized successfully
🎯 Demonstrating business logic...
📋 Getting all users:
  - User{id=1, name='张三', email='zhangsan@example.com', createdAt=2024-01-01T10:00:00, updatedAt=2024-01-01T10:00:00}
  - User{id=2, name='李四', email='lisi@example.com', createdAt=2024-01-01T10:00:00, updatedAt=2024-01-01T10:00:00}
  - User{id=3, name='王五', email='wangwu@example.com', createdAt=2024-01-01T10:00:00, updatedAt=2024-01-01T10:00:00}
➕ Creating new user:
📧 Sending welcome email to: zhaoliu@example.com
✅ Welcome email sent successfully to: zhaoliu@example.com
  - Created: User{id=4, name='赵六', email='zhaoliu@example.com', createdAt=2024-01-01T10:00:00, updatedAt=2024-01-01T10:00:00}
✏️ Updating user:
📧 Sending update notification to: zhaoliuliu@example.com
✅ Update notification sent successfully to: zhaoliuliu@example.com
  - Updated: User{id=4, name='赵六六', email='zhaoliuliu@example.com', createdAt=2024-01-01T10:00:00, updatedAt=2024-01-01T10:00:00}
🔍 Searching users by name '赵':
  - User{id=4, name='赵六六', email='zhaoliuliu@example.com', createdAt=2024-01-01T10:00:00, updatedAt=2024-01-01T10:00:00}
📊 User statistics:
  - UserStats{totalUsers=4, activeUsers=4}
🗑️ Deleting user:
📧 Sending deletion confirmation to: zhaoliuliu@example.com
✅ Deletion confirmation sent successfully to: zhaoliuliu@example.com
  - Deleted: true
📊 Final user count: 3
🔄 Closing Network Application Context...
🔄 UserController destroyed
🔄 UserService destroyed
🔄 EmailService destroyed
🔄 UserRepository destroyed
✅ Network Application Context closed successfully
✅ Application completed successfully
```

## 📊 功能特性演示

| 功能 | 演示内容 | 实现方式 |
|------|----------|----------|
| **Bean管理** | 自动创建和管理Bean实例 | 基于注解的组件扫描 |
| **依赖注入** | 自动注入UserRepository和EmailService | @Autowired注解 |
| **生命周期** | 初始化和销毁回调 | @PostConstruct和@PreDestroy |
| **作用域管理** | 单例Bean共享 | 默认单例作用域 |
| **业务逻辑** | 完整的CRUD操作 | 服务层和仓储层分离 |

## 🎯 总结

Network Container使用示例展示了：

1. **完整的Bean管理**: 自动扫描、注册和创建Bean
2. **自动依赖注入**: 基于注解的依赖注入
3. **生命周期管理**: 初始化和销毁回调
4. **业务逻辑演示**: 完整的用户管理功能
5. **与现有架构集成**: 基于Guice容器，保持高性能

这个示例展示了Network Container如何为网络服务模板提供与Spring框架相当的IoC和DI功能！🚀
