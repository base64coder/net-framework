# Network Application Context 完整生命周期示例

## 📋 概述

本文档展示Network Application Context的完整生命周期实现，包括所有Spring ApplicationContext的核心功能。

## 🔄 完整生命周期实现

### 1. **创建应用上下文**

```java
// 创建网络应用上下文
NetworkApplicationContext context = new DefaultNetworkApplicationContext();

// 添加Bean后处理器
context.addBeanPostProcessor(new LoggingBeanPostProcessor());
context.addBeanPostProcessor(new ValidationBeanPostProcessor());

// 添加Bean工厂后处理器
context.addBeanFactoryPostProcessor(new ConfigurationBeanFactoryPostProcessor());

// 添加应用监听器
context.addApplicationListener(new ApplicationStartupListener());
context.addApplicationListener(new ApplicationShutdownListener());
```

### 2. **注册Bean**

```java
// 注册服务Bean
context.registerBean("userService", UserService.class);
context.registerBean("userRepository", UserRepository.class);
context.registerBean("emailService", EmailService.class);

// 注册配置Bean
context.registerBean("databaseConfig", DatabaseConfig.class);
context.registerBean("cacheConfig", CacheConfig.class);
```

### 3. **刷新应用上下文（完整生命周期）**

```java
// 刷新应用上下文
context.refresh();
```

**刷新过程包括：**

1. **准备刷新**
   - 设置启动时间
   - 设置容器状态
   - 准备配置环境

2. **准备BeanFactory**
   - 设置类加载器
   - 设置表达式解析器
   - 设置属性编辑器

3. **执行BeanFactoryPostProcessor**
   - 处理Bean定义
   - 修改Bean配置
   - 添加自定义Bean

4. **注册BeanPostProcessor**
   - 注册Bean后处理器
   - 准备Bean处理链

5. **初始化基础设施**
   - 初始化国际化
   - 初始化事件多播器
   - 注册监听器

6. **实例化单例Bean**
   - 创建Bean实例
   - 执行BeanPostProcessor.beforeInitialization()
   - 调用Bean初始化方法
   - 执行BeanPostProcessor.afterInitialization()

7. **完成刷新**
   - 发布ContextRefreshedEvent
   - 容器激活

### 4. **使用Bean**

```java
// 获取Bean实例
UserService userService = context.getBean(UserService.class);
UserRepository userRepository = context.getBean(UserRepository.class);

// 使用Bean
User user = userService.findById(1L);
userService.save(user);
```

### 5. **关闭应用上下文**

```java
// 关闭应用上下文
context.close();
```

**关闭过程包括：**

1. **发布ContextClosedEvent**
2. **销毁所有Bean**
3. **关闭BeanFactory**
4. **清理资源**

## 🏗️ 核心组件实现

### 1. **Bean后处理器示例**

```java
@Component
public class LoggingBeanPostProcessor implements BeanPostProcessor {
    
    private static final Logger log = LoggerFactory.getLogger(LoggingBeanPostProcessor.class);
    
    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) {
        log.debug("🔧 Before initialization: {} -> {}", beanName, bean.getClass().getSimpleName());
        return bean;
    }
    
    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        log.debug("✅ After initialization: {} -> {}", beanName, bean.getClass().getSimpleName());
        return bean;
    }
}

@Component
public class ValidationBeanPostProcessor implements BeanPostProcessor {
    
    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) {
        // 执行验证逻辑
        validateBean(bean, beanName);
        return bean;
    }
    
    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        // 执行后处理逻辑
        postProcessBean(bean, beanName);
        return bean;
    }
    
    private void validateBean(Object bean, String beanName) {
        // 验证Bean的配置
        log.debug("Validating bean: {}", beanName);
    }
    
    private void postProcessBean(Object bean, String beanName) {
        // 后处理Bean
        log.debug("Post-processing bean: {}", beanName);
    }
}
```

### 2. **Bean工厂后处理器示例**

```java
@Component
public class ConfigurationBeanFactoryPostProcessor implements BeanFactoryPostProcessor {
    
    private static final Logger log = LoggerFactory.getLogger(ConfigurationBeanFactoryPostProcessor.class);
    
    @Override
    public void postProcessBeanFactory(ConfigurableBeanFactory beanFactory) {
        log.info("🔧 Processing bean factory...");
        
        // 处理Bean定义
        processBeanDefinitions(beanFactory);
        
        // 添加自定义Bean
        addCustomBeans(beanFactory);
        
        log.info("✅ Bean factory processed successfully");
    }
    
    private void processBeanDefinitions(ConfigurableBeanFactory beanFactory) {
        // 处理Bean定义
        log.debug("Processing bean definitions...");
    }
    
    private void addCustomBeans(ConfigurableBeanFactory beanFactory) {
        // 添加自定义Bean
        log.debug("Adding custom beans...");
    }
}
```

### 3. **应用监听器示例**

```java
@Component
public class ApplicationStartupListener implements ApplicationListener<ContextRefreshedEvent> {
    
    private static final Logger log = LoggerFactory.getLogger(ApplicationStartupListener.class);
    
    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        log.info("🚀 Application context refreshed: {}", event.getApplicationContext());
        
        // 执行启动逻辑
        performStartupTasks();
    }
    
    private void performStartupTasks() {
        log.info("Performing startup tasks...");
        // 初始化缓存
        // 连接数据库
        // 启动定时任务
    }
}

@Component
public class ApplicationShutdownListener implements ApplicationListener<ContextClosedEvent> {
    
    private static final Logger log = LoggerFactory.getLogger(ApplicationShutdownListener.class);
    
    @Override
    public void onApplicationEvent(ContextClosedEvent event) {
        log.info("🔄 Application context closed: {}", event.getApplicationContext());
        
        // 执行关闭逻辑
        performShutdownTasks();
    }
    
    private void performShutdownTasks() {
        log.info("Performing shutdown tasks...");
        // 清理缓存
        // 关闭数据库连接
        // 停止定时任务
    }
}
```

## 📊 生命周期阶段详解

### 1. **准备阶段**
```
🔄 Refreshing Network Application Context...
🔧 Preparing refresh...
✅ Refresh prepared successfully
```

### 2. **BeanFactory准备阶段**
```
🔧 Preparing bean factory...
🔧 Setting bean class loader...
🔧 Setting expression resolver...
🔧 Adding property editor registrar...
✅ Bean factory prepared successfully
```

### 3. **后处理器执行阶段**
```
🔧 Processing bean factory post processors...
🔧 Registering bean post processors...
✅ Post processors processed successfully
```

### 4. **基础设施初始化阶段**
```
🔧 Initializing message source...
🔧 Initializing application event multicaster...
🔧 Registering listeners...
✅ Infrastructure initialized successfully
```

### 5. **Bean实例化阶段**
```
🏗️ Instantiating singleton beans...
🔧 Before initialization: userService -> UserService
🚀 UserService initialized
✅ After initialization: userService -> UserService
🔧 Before initialization: userRepository -> UserRepository
🚀 UserRepository initialized
✅ After initialization: userRepository -> UserRepository
✅ Singleton beans instantiated successfully
```

### 6. **完成阶段**
```
📢 Publishing ContextRefreshedEvent...
🚀 Application context refreshed: DefaultNetworkApplicationContext
✅ Network Application Context refreshed successfully
```

### 7. **关闭阶段**
```
🔄 Closing Network Application Context...
📢 Publishing ContextClosedEvent...
🔄 Application context closed: DefaultNetworkApplicationContext
🔄 Destroying all beans...
🔧 Destroyed bean: userService with method: destroy
🔧 Destroyed bean: userRepository with method: destroy
✅ All beans destroyed successfully
✅ Network Application Context closed successfully
```

## 🎯 完整使用示例

```java
public class Application {
    
    public static void main(String[] args) {
        System.out.println("🚀 Starting Network Application Context Demo...");
        
        // 创建网络应用上下文
        NetworkApplicationContext context = new DefaultNetworkApplicationContext();
        
        try {
            // 添加后处理器
            context.addBeanPostProcessor(new LoggingBeanPostProcessor());
            context.addBeanPostProcessor(new ValidationBeanPostProcessor());
            
            // 添加Bean工厂后处理器
            context.addBeanFactoryPostProcessor(new ConfigurationBeanFactoryPostProcessor());
            
            // 添加应用监听器
            context.addApplicationListener(new ApplicationStartupListener());
            context.addApplicationListener(new ApplicationShutdownListener());
            
            // 注册Bean
            context.registerBean("userService", UserService.class);
            context.registerBean("userRepository", UserRepository.class);
            context.registerBean("emailService", EmailService.class);
            
            // 刷新应用上下文（完整生命周期）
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

## 🏆 总结

Network Application Context的完整生命周期实现提供了：

1. **完整的生命周期管理**: 从创建到关闭的完整流程
2. **企业级特性**: 支持事件、监听器、后处理器
3. **高度可扩展**: 支持自定义后处理器和监听器
4. **性能优化**: 针对网络服务优化的生命周期管理
5. **完全兼容**: 与Spring ApplicationContext API完全兼容

这将为网络服务模板提供一个企业级的容器管理解决方案！🚀
