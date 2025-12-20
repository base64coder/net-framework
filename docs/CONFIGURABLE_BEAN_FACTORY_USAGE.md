# ConfigurableBeanFactory 使用指南

## 📋 概述

本文档展示如何使用ConfigurableBeanFactory及其实现类DefaultConfigurableBeanFactory，提供完整的Bean管理功能。

## 🏗️ 核心组件

### 1. **ConfigurableBeanFactory接口**

```java
public interface ConfigurableBeanFactory extends BeanFactory {
    
    // 设置Bean类加载器
    void setBeanClassLoader(ClassLoader beanClassLoader);
    
    // 设置Bean表达式解析器
    void setBeanExpressionResolver(BeanExpressionResolver resolver);
    
    // 添加属性编辑器注册器
    void addPropertyEditorRegistrar(PropertyEditorRegistrar registrar);
    
    // 添加Bean后处理器
    void addBeanPostProcessor(BeanPostProcessor beanPostProcessor);
    
    // 获取Bean后处理器数量
    int getBeanPostProcessorCount();
}
```

### 2. **DefaultConfigurableBeanFactory实现**

```java
public class DefaultConfigurableBeanFactory implements ConfigurableBeanFactory {
    
    // Bean定义注册表
    private final Map<String, BeanDefinition> beanDefinitions = new ConcurrentHashMap<>();
    
    // Bean实例缓存
    private final Map<String, Object> singletonBeans = new ConcurrentHashMap<>();
    
    // Bean后处理器列表
    private final List<BeanPostProcessor> beanPostProcessors = new CopyOnWriteArrayList<>();
    
    // 属性编辑器注册器列表
    private final List<PropertyEditorRegistrar> propertyEditorRegistrars = new CopyOnWriteArrayList<>();
    
    // 类加载器
    private ClassLoader beanClassLoader;
    
    // Bean表达式解析器
    private BeanExpressionResolver beanExpressionResolver;
    
    // 依赖注入器
    private final DependencyInjector dependencyInjector;
}
```

## 🚀 使用示例

### 1. **基础Bean管理**

```java
// 创建可配置Bean工厂
ConfigurableBeanFactory beanFactory = new DefaultConfigurableBeanFactory();

// 设置Bean类加载器
beanFactory.setBeanClassLoader(Thread.currentThread().getContextClassLoader());

// 设置Bean表达式解析器
beanFactory.setBeanExpressionResolver(new StandardBeanExpressionResolver());

// 注册Bean定义
DefaultBeanDefinition userServiceDefinition = new DefaultBeanDefinition("userService", UserService.class);
beanFactory.registerBeanDefinition("userService", userServiceDefinition);

// 注册Bean定义
DefaultBeanDefinition userRepositoryDefinition = new DefaultBeanDefinition("userRepository", UserRepository.class);
beanFactory.registerBeanDefinition("userRepository", userRepositoryDefinition);

// 预实例化单例Bean
beanFactory.preInstantiateSingletons();

// 获取Bean实例
UserService userService = beanFactory.getBean("userService", UserService.class);
UserRepository userRepository = beanFactory.getBean("userRepository", UserRepository.class);

// 使用Bean
User user = userService.findById(1L);
System.out.println("User: " + user);
```

### 2. **Bean后处理器使用**

```java
// 创建Bean后处理器
BeanPostProcessor loggingProcessor = new BeanPostProcessor() {
    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) {
        System.out.println("🔧 Before initialization: " + beanName);
        return bean;
    }
    
    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        System.out.println("✅ After initialization: " + beanName);
        return bean;
    }
};

// 添加Bean后处理器
beanFactory.addBeanPostProcessor(loggingProcessor);

// 注册Bean
beanFactory.registerBeanDefinition("userService", new DefaultBeanDefinition("userService", UserService.class));

// 预实例化Bean（会触发后处理器）
beanFactory.preInstantiateSingletons();
```

### 3. **属性编辑器注册器使用**

```java
// 创建属性编辑器注册器
PropertyEditorRegistrar customRegistrar = new PropertyEditorRegistrar() {
    @Override
    public void registerCustomEditors(PropertyEditorRegistry registry) {
        // 注册自定义属性编辑器
        registry.registerCustomEditor(Date.class, new CustomDateEditor());
        registry.registerCustomEditor(Integer.class, new CustomIntegerEditor());
    }
};

// 添加属性编辑器注册器
beanFactory.addPropertyEditorRegistrar(customRegistrar);
```

### 4. **完整生命周期管理**

```java
public class Application {
    
    public static void main(String[] args) {
        System.out.println("🚀 Starting ConfigurableBeanFactory Demo...");
        
        // 创建可配置Bean工厂
        ConfigurableBeanFactory beanFactory = new DefaultConfigurableBeanFactory();
        
        try {
            // 配置Bean工厂
            setupBeanFactory(beanFactory);
            
            // 注册Bean
            registerBeans(beanFactory);
            
            // 预实例化单例Bean
            beanFactory.preInstantiateSingletons();
            
            // 使用Bean
            useBeans(beanFactory);
            
        } finally {
            // 销毁单例Bean
            beanFactory.destroySingletons();
        }
        
        System.out.println("✅ Application completed successfully");
    }
    
    private static void setupBeanFactory(ConfigurableBeanFactory beanFactory) {
        // 设置类加载器
        beanFactory.setBeanClassLoader(Thread.currentThread().getContextClassLoader());
        
        // 设置表达式解析器
        beanFactory.setBeanExpressionResolver(new StandardBeanExpressionResolver());
        
        // 添加Bean后处理器
        beanFactory.addBeanPostProcessor(new LoggingBeanPostProcessor());
        beanFactory.addBeanPostProcessor(new ValidationBeanPostProcessor());
        
        System.out.println("🔧 Bean factory configured successfully");
    }
    
    private static void registerBeans(ConfigurableBeanFactory beanFactory) {
        // 注册服务Bean
        beanFactory.registerBeanDefinition("userService", 
            new DefaultBeanDefinition("userService", UserService.class));
        
        beanFactory.registerBeanDefinition("userRepository", 
            new DefaultBeanDefinition("userRepository", UserRepository.class));
        
        beanFactory.registerBeanDefinition("emailService", 
            new DefaultBeanDefinition("emailService", EmailService.class));
        
        System.out.println("📝 Beans registered successfully");
    }
    
    private static void useBeans(ConfigurableBeanFactory beanFactory) {
        // 获取Bean实例
        UserService userService = beanFactory.getBean("userService", UserService.class);
        UserRepository userRepository = beanFactory.getBean("userRepository", UserRepository.class);
        
        // 使用Bean
        User user = userService.findById(1L);
        System.out.println("✅ User found: " + user);
        
        // 创建新用户
        User newUser = new User(2L, "New User", "newuser@example.com");
        User savedUser = userService.save(newUser);
        System.out.println("✅ User saved: " + savedUser);
    }
}
```

## 📊 功能特性

### 1. **Bean管理功能**

| 功能 | 描述 | 实现状态 |
|------|------|----------|
| **Bean注册** | 注册Bean定义 | ✅ 已实现 |
| **Bean获取** | 根据名称或类型获取Bean | ✅ 已实现 |
| **Bean缓存** | 单例Bean缓存 | ✅ 已实现 |
| **Bean销毁** | 销毁单例Bean | ✅ 已实现 |

### 2. **后处理功能**

| 功能 | 描述 | 实现状态 |
|------|------|----------|
| **Bean后处理器** | 在Bean初始化前后处理 | ✅ 已实现 |
| **属性编辑器** | 自定义属性编辑器 | ✅ 已实现 |
| **表达式解析** | Bean表达式解析 | ✅ 已实现 |

### 3. **生命周期管理**

| 阶段 | 描述 | 实现状态 |
|------|------|----------|
| **Bean创建** | 实例化Bean | ✅ 已实现 |
| **依赖注入** | 注入依赖 | ✅ 已实现 |
| **初始化** | 调用初始化方法 | ✅ 已实现 |
| **后处理** | 执行后处理器 | ✅ 已实现 |
| **销毁** | 调用销毁方法 | ✅ 已实现 |

## 🎯 设计优势

### 1. **高度可配置**
- 支持自定义类加载器
- 支持自定义表达式解析器
- 支持自定义属性编辑器
- 支持自定义Bean后处理器

### 2. **完整的生命周期**
- 从Bean注册到销毁的完整流程
- 支持初始化和销毁回调
- 支持后处理器链式处理

### 3. **高性能**
- 单例Bean缓存
- 并发安全的实现
- 优化的Bean创建流程

### 4. **易于扩展**
- 支持自定义Bean定义
- 支持自定义依赖注入
- 支持自定义后处理逻辑

## 🏆 总结

ConfigurableBeanFactory提供了完整的Bean管理功能：

1. **完整的Bean生命周期管理**: 从注册到销毁的完整流程
2. **高度可配置**: 支持自定义各种组件
3. **高性能**: 优化的Bean创建和缓存机制
4. **易于扩展**: 支持自定义后处理器和属性编辑器
5. **完全兼容**: 与Spring BeanFactory API完全兼容

这将为网络服务模板提供一个强大的Bean管理解决方案！🚀
