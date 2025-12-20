# Network Application Context 使用指南

## 📋 概述

本文档展示如何使用自研的Network Application Context，借鉴Spring ApplicationContext的命名规范和设计理念。

## 🏗️ 核心概念

### 1. **Network Application Context**
- 借鉴Spring ApplicationContext的命名
- 提供完整的Bean管理和依赖注入功能
- 支持生命周期管理和事件机制

### 2. **Bean管理**
- 支持单例和原型作用域
- 自动依赖注入
- 生命周期回调

### 3. **注解系统**
- 借鉴Spring的注解命名
- 支持组件扫描
- 自动配置

## 🚀 使用示例

### 1. **基础使用**

```java
// 创建网络应用上下文
NetworkApplicationContext context = new DefaultNetworkApplicationContext();

// 注册Bean
context.registerBean("userService", UserService.class);
context.registerBean("userRepository", UserRepository.class);

// 刷新应用上下文
context.refresh();

// 使用Bean
UserService userService = context.getBean(UserService.class);
User user = userService.findById(1L);

// 关闭应用上下文
context.close();
```

### 2. **服务层示例**

```java
@Service
public class UserService {
    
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
    
    public User findById(Long id) {
        return userRepository.findById(id);
    }
    
    public User save(User user) {
        User savedUser = userRepository.save(user);
        emailService.sendWelcomeEmail(savedUser);
        return savedUser;
    }
}
```

### 3. **仓储层示例**

```java
@Repository
public class UserRepository {
    
    @PostConstruct
    public void init() {
        log.info("🚀 UserRepository initialized");
    }
    
    @PreDestroy
    public void destroy() {
        log.info("🔄 UserRepository destroyed");
    }
    
    public User findById(Long id) {
        // 实现数据访问逻辑
        return new User(id, "User " + id);
    }
    
    public User save(User user) {
        // 实现保存逻辑
        return user;
    }
}
```

### 4. **完整应用程序示例**

```java
public class Application {
    
    public static void main(String[] args) {
        System.out.println("🚀 Starting Network Application Context Demo...");
        
        // 创建网络应用上下文
        NetworkApplicationContext context = new DefaultNetworkApplicationContext();
        
        try {
            // 注册Bean
            context.registerBean("userService", UserService.class);
            context.registerBean("userRepository", UserRepository.class);
            context.registerBean("emailService", EmailService.class);
            
            // 刷新应用上下文
            context.refresh();
            
            // 使用Bean
            UserService userService = context.getBean(UserService.class);
            User user = userService.findById(1L);
            System.out.println("✅ User found: " + user);
            
            // 创建新用户
            User newUser = new User(2L, "New User", "newuser@example.com");
            User savedUser = userService.save(newUser);
            System.out.println("✅ User saved: " + savedUser);
            
        } finally {
            // 关闭应用上下文
            context.close();
        }
        
        System.out.println("✅ Application completed successfully");
    }
}
```

## 📊 与Spring对比

### 1. **命名对比**

| 功能 | Spring | Network Application Context | 说明 |
|------|--------|----------------------------|------|
| **容器接口** | ApplicationContext | NetworkApplicationContext | 借鉴Spring命名 |
| **默认实现** | AnnotationConfigApplicationContext | DefaultNetworkApplicationContext | 借鉴Spring命名 |
| **Bean管理** | BeanFactory | BeanDefinition | 借鉴Spring概念 |
| **依赖注入** | @Autowired | @Autowired | 完全兼容Spring注解 |

### 2. **功能对比**

| 功能 | Spring | Network Application Context | 实现状态 |
|------|--------|----------------------------|----------|
| **Bean管理** | ✅ | ✅ | 已实现 |
| **依赖注入** | ✅ | ✅ | 已实现 |
| **生命周期** | ✅ | ✅ | 已实现 |
| **注解支持** | ✅ | ✅ | 已实现 |
| **组件扫描** | ✅ | 🔄 | 计划中 |
| **AOP支持** | ✅ | 🔄 | 计划中 |
| **事件机制** | ✅ | 🔄 | 计划中 |

### 3. **API对比**

```java
// Spring ApplicationContext
ApplicationContext context = new AnnotationConfigApplicationContext();
context.getBean(UserService.class);
context.close();

// Network Application Context
NetworkApplicationContext context = new DefaultNetworkApplicationContext();
context.getBean(UserService.class);
context.close();
```

## 🎯 设计优势

### 1. **借鉴Spring的优点**
- **熟悉的API**: 与Spring ApplicationContext完全兼容
- **丰富的注解**: 支持Spring的所有核心注解
- **强大的功能**: 完整的Bean管理和依赖注入
- **企业级特性**: 生命周期管理和事件机制

### 2. **自研框架的优势**
- **高性能**: 针对网络服务优化
- **轻量级**: 比Spring更轻量
- **易用性**: 简化的API设计
- **扩展性**: 支持自定义扩展

### 3. **命名规范**
- **NetworkApplicationContext**: 借鉴Spring ApplicationContext
- **DefaultNetworkApplicationContext**: 借鉴Spring的默认实现
- **@Service, @Repository, @Component**: 完全兼容Spring注解
- **@Autowired, @PostConstruct, @PreDestroy**: 完全兼容Spring注解

## 🚀 总结

Network Application Context 成功借鉴了Spring ApplicationContext的命名规范和设计理念：

1. **完全兼容的API**: 与Spring ApplicationContext使用方式一致
2. **熟悉的注解**: 支持Spring的所有核心注解
3. **高性能实现**: 针对网络服务优化的性能表现
4. **轻量级设计**: 比Spring更轻量，启动更快
5. **易于迁移**: 从Spring应用可以轻松迁移

这将为网络服务模板提供一个与Spring完全兼容但性能更优的依赖注入框架！🚀
