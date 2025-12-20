# Network Application Context 生命周期设计

## 📋 概述

本文档设计Network Application Context的完整生命周期，借鉴Spring ApplicationContext的生命周期设计，为网络服务模板提供企业级的容器管理功能。

## 🔄 完整生命周期流程

```
创建 NetworkApplicationContext
     ↓
准备 Environment（配置环境）
     ↓
准备 BeanFactory（Bean工厂）
     ↓
BeanFactoryPostProcessor 执行
     ↓
注册 BeanPostProcessor
     ↓
国际化、事件、多播器初始化
     ↓
注册监听器（ApplicationListener）
     ↓
实例化单例 Bean
     ↓
BeanPostProcessor.beforeInitialization()
     ↓
Bean 初始化方法调用（@PostConstruct, InitializingBean）
     ↓
BeanPostProcessor.afterInitialization()
     ↓
发布 ContextRefreshedEvent
     ↓
应用正常运行中（容器激活）
     ↓
关闭容器（destroy）
```

## 🏗️ 生命周期组件设计

### 1. **Environment（环境配置）**

```java
/**
 * 环境配置接口
 * 管理应用配置信息
 */
public interface Environment {
    
    /**
     * 获取配置属性
     */
    String getProperty(String key);
    
    /**
     * 获取配置属性（带默认值）
     */
    String getProperty(String key, String defaultValue);
    
    /**
     * 获取配置属性（指定类型）
     */
    <T> T getProperty(String key, Class<T> targetType);
    
    /**
     * 获取配置属性（指定类型，带默认值）
     */
    <T> T getProperty(String key, Class<T> targetType, T defaultValue);
    
    /**
     * 检查配置属性是否存在
     */
    boolean containsProperty(String key);
    
    /**
     * 获取所有配置属性
     */
    Map<String, Object> getAllProperties();
}
```

### 2. **BeanFactory（Bean工厂）**

```java
/**
 * Bean工厂接口
 * 管理Bean的创建和配置
 */
public interface BeanFactory {
    
    /**
     * 获取Bean实例
     */
    Object getBean(String name);
    
    /**
     * 获取Bean实例（指定类型）
     */
    <T> T getBean(String name, Class<T> requiredType);
    
    /**
     * 获取Bean实例（指定类型）
     */
    <T> T getBean(Class<T> requiredType);
    
    /**
     * 检查Bean是否存在
     */
    boolean containsBean(String name);
    
    /**
     * 检查Bean是否为单例
     */
    boolean isSingleton(String name);
    
    /**
     * 获取Bean类型
     */
    Class<?> getType(String name);
    
    /**
     * 获取Bean别名
     */
    String[] getAliases(String name);
}
```

### 3. **BeanPostProcessor（Bean后处理器）**

```java
/**
 * Bean后处理器接口
 * 在Bean初始化前后进行处理
 */
public interface BeanPostProcessor {
    
    /**
     * Bean初始化前处理
     */
    Object postProcessBeforeInitialization(Object bean, String beanName);
    
    /**
     * Bean初始化后处理
     */
    Object postProcessAfterInitialization(Object bean, String beanName);
}
```

### 4. **BeanFactoryPostProcessor（Bean工厂后处理器）**

```java
/**
 * Bean工厂后处理器接口
 * 在Bean工厂初始化后进行处理
 */
public interface BeanFactoryPostProcessor {
    
    /**
     * 处理Bean工厂
     */
    void postProcessBeanFactory(ConfigurableBeanFactory beanFactory);
}
```

### 5. **ApplicationListener（应用监听器）**

```java
/**
 * 应用监听器接口
 * 监听应用事件
 */
public interface ApplicationListener<E extends ApplicationEvent> extends EventListener {
    
    /**
     * 处理应用事件
     */
    void onApplicationEvent(E event);
}
```

### 6. **ApplicationEvent（应用事件）**

```java
/**
 * 应用事件基类
 */
public abstract class ApplicationEvent extends EventObject {
    
    private final long timestamp;
    
    public ApplicationEvent(Object source) {
        super(source);
        this.timestamp = System.currentTimeMillis();
    }
    
    public final long getTimestamp() {
        return this.timestamp;
    }
}

/**
 * 上下文刷新事件
 */
public class ContextRefreshedEvent extends ApplicationEvent {
    
    public ContextRefreshedEvent(ApplicationContext source) {
        super(source);
    }
}

/**
 * 上下文关闭事件
 */
public class ContextClosedEvent extends ApplicationEvent {
    
    public ContextClosedEvent(ApplicationContext source) {
        super(source);
    }
}
```

## 🔧 完整生命周期实现

### 1. **NetworkApplicationContext 完整实现**

```java
public class DefaultNetworkApplicationContext implements NetworkApplicationContext {
    
    private final Environment environment;
    private final BeanFactory beanFactory;
    private final List<BeanPostProcessor> beanPostProcessors = new ArrayList<>();
    private final List<BeanFactoryPostProcessor> beanFactoryPostProcessors = new ArrayList<>();
    private final List<ApplicationListener<?>> applicationListeners = new ArrayList<>();
    private final ApplicationEventMulticaster eventMulticaster;
    
    private volatile boolean active = false;
    private volatile boolean closed = false;
    
    public DefaultNetworkApplicationContext() {
        this.environment = new DefaultEnvironment();
        this.beanFactory = new DefaultBeanFactory();
        this.eventMulticaster = new SimpleApplicationEventMulticaster();
    }
    
    @Override
    public void refresh() {
        synchronized (this.startupShutdownMonitor) {
            // 1. 准备刷新
            prepareRefresh();
            
            // 2. 准备BeanFactory
            prepareBeanFactory(beanFactory);
            
            // 3. 执行BeanFactoryPostProcessor
            invokeBeanFactoryPostProcessors(beanFactory);
            
            // 4. 注册BeanPostProcessor
            registerBeanPostProcessors(beanFactory);
            
            // 5. 初始化国际化、事件、多播器
            initMessageSource();
            initApplicationEventMulticaster();
            
            // 6. 注册监听器
            registerListeners();
            
            // 7. 实例化单例Bean
            finishBeanFactoryInitialization(beanFactory);
            
            // 8. 完成刷新
            finishRefresh();
        }
    }
    
    /**
     * 准备刷新
     */
    private void prepareRefresh() {
        this.startupDate = System.currentTimeMillis();
        this.closed.set(false);
        this.active.set(true);
        
        log.info("🔄 Refreshing Network Application Context...");
    }
    
    /**
     * 准备BeanFactory
     */
    private void prepareBeanFactory(BeanFactory beanFactory) {
        // 设置类加载器
        beanFactory.setBeanClassLoader(getClassLoader());
        
        // 设置表达式解析器
        beanFactory.setBeanExpressionResolver(new StandardBeanExpressionResolver());
        
        // 设置属性编辑器
        beanFactory.addPropertyEditorRegistrar(new ResourceEditorRegistrar());
    }
    
    /**
     * 执行BeanFactoryPostProcessor
     */
    private void invokeBeanFactoryPostProcessors(BeanFactory beanFactory) {
        for (BeanFactoryPostProcessor processor : beanFactoryPostProcessors) {
            processor.postProcessBeanFactory(beanFactory);
        }
    }
    
    /**
     * 注册BeanPostProcessor
     */
    private void registerBeanPostProcessors(BeanFactory beanFactory) {
        for (BeanPostProcessor processor : beanPostProcessors) {
            beanFactory.addBeanPostProcessor(processor);
        }
    }
    
    /**
     * 初始化国际化
     */
    private void initMessageSource() {
        // 初始化消息源
        log.debug("Initializing message source...");
    }
    
    /**
     * 初始化应用事件多播器
     */
    private void initApplicationEventMulticaster() {
        // 初始化事件多播器
        log.debug("Initializing application event multicaster...");
    }
    
    /**
     * 注册监听器
     */
    private void registerListeners() {
        for (ApplicationListener<?> listener : applicationListeners) {
            eventMulticaster.addApplicationListener(listener);
        }
    }
    
    /**
     * 完成BeanFactory初始化
     */
    private void finishBeanFactoryInitialization(BeanFactory beanFactory) {
        // 实例化所有单例Bean
        beanFactory.preInstantiateSingletons();
    }
    
    /**
     * 完成刷新
     */
    private void finishRefresh() {
        // 发布ContextRefreshedEvent
        publishEvent(new ContextRefreshedEvent(this));
        
        log.info("✅ Network Application Context refreshed successfully");
    }
    
    /**
     * 发布事件
     */
    public void publishEvent(ApplicationEvent event) {
        eventMulticaster.multicastEvent(event);
    }
    
    @Override
    public void close() {
        synchronized (this.startupShutdownMonitor) {
            if (this.closed.get()) {
                return;
            }
            
            // 发布ContextClosedEvent
            publishEvent(new ContextClosedEvent(this));
            
            // 销毁所有Bean
            destroyBeans();
            
            // 关闭BeanFactory
            beanFactory.destroySingletons();
            
            this.closed.set(true);
            this.active.set(false);
            
            log.info("✅ Network Application Context closed successfully");
        }
    }
}
```

## 📊 生命周期阶段详解

### 1. **准备阶段**
- 设置启动时间
- 设置容器状态
- 准备配置环境

### 2. **BeanFactory准备阶段**
- 设置类加载器
- 设置表达式解析器
- 设置属性编辑器

### 3. **后处理器执行阶段**
- 执行BeanFactoryPostProcessor
- 注册BeanPostProcessor
- 处理Bean定义

### 4. **基础设施初始化阶段**
- 初始化国际化
- 初始化事件多播器
- 注册监听器

### 5. **Bean实例化阶段**
- 实例化单例Bean
- 执行BeanPostProcessor.beforeInitialization()
- 调用Bean初始化方法
- 执行BeanPostProcessor.afterInitialization()

### 6. **完成阶段**
- 发布ContextRefreshedEvent
- 容器激活
- 应用正常运行

### 7. **关闭阶段**
- 发布ContextClosedEvent
- 销毁所有Bean
- 关闭BeanFactory
- 容器关闭

## 🎯 使用示例

### 1. **基础使用**

```java
// 创建网络应用上下文
NetworkApplicationContext context = new DefaultNetworkApplicationContext();

// 注册Bean
context.registerBean("userService", UserService.class);

// 刷新应用上下文（完整生命周期）
context.refresh();

// 使用Bean
UserService userService = context.getBean(UserService.class);

// 关闭应用上下文
context.close();
```

### 2. **事件监听**

```java
@Component
public class ApplicationStartupListener implements ApplicationListener<ContextRefreshedEvent> {
    
    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        log.info("🚀 Application context refreshed: {}", event.getSource());
    }
}
```

### 3. **Bean后处理**

```java
@Component
public class LoggingBeanPostProcessor implements BeanPostProcessor {
    
    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) {
        log.debug("🔧 Before initialization: {}", beanName);
        return bean;
    }
    
    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        log.debug("✅ After initialization: {}", beanName);
        return bean;
    }
}
```

## 🏆 总结

Network Application Context的完整生命周期设计借鉴了Spring ApplicationContext的成熟设计：

1. **完整的生命周期**: 从创建到关闭的完整流程
2. **企业级特性**: 支持事件、监听器、后处理器
3. **高度可扩展**: 支持自定义后处理器和监听器
4. **性能优化**: 针对网络服务优化的生命周期管理
5. **完全兼容**: 与Spring ApplicationContext API完全兼容

这将为网络服务模板提供一个企业级的容器管理解决方案！🚀
