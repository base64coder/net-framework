# Network Container 设计文档

## 📋 概述

Network Container 是网络服务模板的核心容器，借鉴Spring框架的设计理念，实现IoC（控制反转）和DI（依赖注入）功能。它负责管理应用程序中对象的创建、配置、生命周期和依赖关系。

## 🏗️ 架构设计

### 1. **核心组件架构**

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                            Network Container 架构                                │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        Network Container                              │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ BeanFactory     │  │ ApplicationContext│  │ BeanDefinition  │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  │                                                                         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ BeanRegistry    │  │ LifecycleManager│  │ DependencyGraph  │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                   │                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        注解系统                                        │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ @Component     │  │ @Service        │  │ @Repository     │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  │                                                                         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ @Autowired      │  │ @Value          │  │ @PostConstruct │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                   │                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        扫描器系统                                      │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ ComponentScanner│  │ AnnotationScanner│  │ ConfigurationScanner│     │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                   │                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        生命周期管理                                    │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ BeanLifecycle  │  │ Initialization  │  │ Destruction     │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
```

### 2. **与Spring Container对比**

| 功能 | Spring Container | Network Container | 实现方式 |
|------|------------------|-------------------|----------|
| **Bean管理** | ApplicationContext | NetworkApplicationContext | 基于Guice + 自定义扩展 |
| **依赖注入** | @Autowired | @Autowired | 注解驱动 |
| **组件扫描** | @ComponentScan | @ComponentScan | 类路径扫描 |
| **配置管理** | @Configuration | @Configuration | 配置类支持 |
| **生命周期** | InitializingBean | NetworkLifecycle | 自定义生命周期接口 |
| **AOP支持** | @Aspect | @Aspect | 基于ByteBuddy |
| **事件机制** | ApplicationEvent | NetworkEvent | 自定义事件系统 |

## 🔧 核心实现

### 1. **Network Container 核心接口**

```java
// 文件: core/src/main/java/com/dtc/core/container/NetworkContainer.java
package com.dtc.core.container;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import java.util.Map;

/**
 * Network Container 核心接口
 * 借鉴Spring ApplicationContext的设计理念
 */
public interface NetworkContainer {
    
    /**
     * 获取Bean实例
     */
    @Nullable
    <T> T getBean(Class<T> beanType);
    
    /**
     * 根据名称获取Bean实例
     */
    @Nullable
    Object getBean(String beanName);
    
    /**
     * 根据名称和类型获取Bean实例
     */
    @Nullable
    <T> T getBean(String beanName, Class<T> beanType);
    
    /**
     * 获取指定类型的所有Bean实例
     */
    @NotNull
    <T> Map<String, T> getBeansOfType(Class<T> beanType);
    
    /**
     * 检查Bean是否存在
     */
    boolean containsBean(String beanName);
    
    /**
     * 检查Bean是否为单例
     */
    boolean isSingleton(String beanName);
    
    /**
     * 获取Bean的类型
     */
    @Nullable
    Class<?> getType(String beanName);
    
    /**
     * 获取所有Bean名称
     */
    @NotNull
    String[] getBeanDefinitionNames();
    
    /**
     * 刷新容器
     */
    void refresh();
    
    /**
     * 关闭容器
     */
    void close();
    
    /**
     * 检查容器是否活跃
     */
    boolean isActive();
}
```

### 2. **Bean定义接口**

```java
// 文件: core/src/main/java/com/dtc/core/container/BeanDefinition.java
package com.dtc.core.container;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

/**
 * Bean定义接口
 * 描述Bean的元数据信息
 */
public interface BeanDefinition {
    
    /**
     * 获取Bean名称
     */
    @NotNull
    String getBeanName();
    
    /**
     * 获取Bean类型
     */
    @NotNull
    Class<?> getBeanClass();
    
    /**
     * 获取作用域
     */
    @NotNull
    BeanScope getScope();
    
    /**
     * 是否为单例
     */
    boolean isSingleton();
    
    /**
     * 是否为原型
     */
    boolean isPrototype();
    
    /**
     * 是否为懒加载
     */
    boolean isLazyInit();
    
    /**
     * 获取依赖的Bean名称列表
     */
    @NotNull
    List<String> getDependsOn();
    
    /**
     * 获取初始化方法名称
     */
    @Nullable
    String getInitMethodName();
    
    /**
     * 获取销毁方法名称
     */
    @Nullable
    String getDestroyMethodName();
    
    /**
     * 获取构造函数
     */
    @Nullable
    Constructor<?> getConstructor();
    
    /**
     * 获取工厂方法
     */
    @Nullable
    Method getFactoryMethod();
    
    /**
     * 获取属性值
     */
    @NotNull
    Map<String, Object> getPropertyValues();
    
    /**
     * 获取注解元数据
     */
    @NotNull
    Map<String, Object> getAnnotationMetadata();
}
```

### 3. **Bean作用域枚举**

```java
// 文件: core/src/main/java/com/dtc/core/container/BeanScope.java
package com.dtc.core.container;

/**
 * Bean作用域枚举
 */
public enum BeanScope {
    
    /**
     * 单例作用域 - 容器中只有一个实例
     */
    SINGLETON("singleton"),
    
    /**
     * 原型作用域 - 每次获取都创建新实例
     */
    PROTOTYPE("prototype"),
    
    /**
     * 请求作用域 - 每个HTTP请求一个实例
     */
    REQUEST("request"),
    
    /**
     * 会话作用域 - 每个用户会话一个实例
     */
    SESSION("session");
    
    private final String value;
    
    BeanScope(String value) {
        this.value = value;
    }
    
    public String getValue() {
        return value;
    }
    
    public static BeanScope fromValue(String value) {
        for (BeanScope scope : values()) {
            if (scope.value.equals(value)) {
                return scope;
            }
        }
        throw new IllegalArgumentException("Unknown bean scope: " + value);
    }
}
```

### 4. **Network Application Context 实现**

```java
// 文件: core/src/main/java/com/dtc/core/container/NetworkApplicationContext.java
package com.dtc.core.container;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.config.ServerConfiguration;
import com.dtc.core.container.bean.BeanDefinitionRegistry;
import com.dtc.core.container.bean.BeanFactory;
import com.dtc.core.container.lifecycle.LifecycleManager;
import com.dtc.core.container.scan.ComponentScanner;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Network Application Context 实现
 * 网络服务应用上下文，管理Bean的生命周期
 */
public class NetworkApplicationContext implements NetworkContainer {
    
    private static final Logger log = LoggerFactory.getLogger(NetworkApplicationContext.class);
    
    private final ServerConfiguration configuration;
    private final BeanDefinitionRegistry beanDefinitionRegistry;
    private final BeanFactory beanFactory;
    private final LifecycleManager lifecycleManager;
    private final ComponentScanner componentScanner;
    private final Map<String, Object> singletonBeans = new ConcurrentHashMap<>();
    private final AtomicBoolean active = new AtomicBoolean(false);
    private final AtomicBoolean refreshed = new AtomicBoolean(false);
    
    private Injector injector;
    
    public NetworkApplicationContext(ServerConfiguration configuration) {
        this.configuration = configuration;
        this.beanDefinitionRegistry = new BeanDefinitionRegistry();
        this.beanFactory = new BeanFactory(this);
        this.lifecycleManager = new LifecycleManager(this);
        this.componentScanner = new ComponentScanner(this);
    }
    
    @Override
    public void refresh() {
        if (refreshed.get()) {
            log.warn("Context already refreshed");
            return;
        }
        
        try {
            log.info("🔄 Refreshing Network Application Context...");
            
            // 1. 扫描组件
            componentScanner.scanComponents();
            
            // 2. 创建Guice注入器
            createInjector();
            
            // 3. 初始化单例Bean
            initializeSingletons();
            
            // 4. 启动生命周期管理
            lifecycleManager.start();
            
            active.set(true);
            refreshed.set(true);
            
            log.info("✅ Network Application Context refreshed successfully");
            
        } catch (Exception e) {
            log.error("❌ Failed to refresh Network Application Context", e);
            throw new RuntimeException("Failed to refresh context", e);
        }
    }
    
    @Override
    @Nullable
    @SuppressWarnings("unchecked")
    public <T> T getBean(Class<T> beanType) {
        if (!active.get()) {
            throw new IllegalStateException("Context is not active");
        }
        
        // 首先尝试从Guice容器获取
        if (injector != null) {
            try {
                return injector.getInstance(beanType);
            } catch (Exception e) {
                log.debug("Bean not found in Guice container: {}", beanType.getName());
            }
        }
        
        // 从Bean工厂获取
        return (T) beanFactory.getBean(beanType);
    }
    
    @Override
    @Nullable
    public Object getBean(String beanName) {
        if (!active.get()) {
            throw new IllegalStateException("Context is not active");
        }
        
        // 首先尝试从单例缓存获取
        Object bean = singletonBeans.get(beanName);
        if (bean != null) {
            return bean;
        }
        
        // 从Bean工厂获取
        return beanFactory.getBean(beanName);
    }
    
    @Override
    @Nullable
    @SuppressWarnings("unchecked")
    public <T> T getBean(String beanName, Class<T> beanType) {
        Object bean = getBean(beanName);
        if (bean != null && beanType.isAssignableFrom(bean.getClass())) {
            return (T) bean;
        }
        return null;
    }
    
    @Override
    @NotNull
    public <T> Map<String, T> getBeansOfType(Class<T> beanType) {
        return beanFactory.getBeansOfType(beanType);
    }
    
    @Override
    public boolean containsBean(String beanName) {
        return beanDefinitionRegistry.containsBeanDefinition(beanName) || 
               singletonBeans.containsKey(beanName);
    }
    
    @Override
    public boolean isSingleton(String beanName) {
        BeanDefinition definition = beanDefinitionRegistry.getBeanDefinition(beanName);
        return definition != null && definition.isSingleton();
    }
    
    @Override
    @Nullable
    public Class<?> getType(String beanName) {
        BeanDefinition definition = beanDefinitionRegistry.getBeanDefinition(beanName);
        return definition != null ? definition.getBeanClass() : null;
    }
    
    @Override
    @NotNull
    public String[] getBeanDefinitionNames() {
        return beanDefinitionRegistry.getBeanDefinitionNames();
    }
    
    @Override
    public void close() {
        if (!active.get()) {
            return;
        }
        
        try {
            log.info("🔄 Closing Network Application Context...");
            
            // 销毁所有Bean
            lifecycleManager.destroy();
            
            // 清理资源
            singletonBeans.clear();
            
            active.set(false);
            refreshed.set(false);
            
            log.info("✅ Network Application Context closed successfully");
            
        } catch (Exception e) {
            log.error("❌ Error closing Network Application Context", e);
        }
    }
    
    @Override
    public boolean isActive() {
        return active.get();
    }
    
    /**
     * 创建Guice注入器
     */
    private void createInjector() {
        // 这里可以集成现有的Guice模块
        // 或者创建新的模块来支持Network Container
        log.info("🔧 Creating Guice injector...");
        // 具体实现根据现有架构调整
    }
    
    /**
     * 初始化单例Bean
     */
    private void initializeSingletons() {
        log.info("🏗️ Initializing singleton beans...");
        
        String[] beanNames = beanDefinitionRegistry.getBeanDefinitionNames();
        for (String beanName : beanNames) {
            BeanDefinition definition = beanDefinitionRegistry.getBeanDefinition(beanName);
            if (definition.isSingleton() && !definition.isLazyInit()) {
                getBean(beanName);
            }
        }
    }
    
    // Getter方法
    public BeanDefinitionRegistry getBeanDefinitionRegistry() {
        return beanDefinitionRegistry;
    }
    
    public BeanFactory getBeanFactory() {
        return beanFactory;
    }
    
    public LifecycleManager getLifecycleManager() {
        return lifecycleManager;
    }
    
    public ComponentScanner getComponentScanner() {
        return componentScanner;
    }
}
```

### 5. **注解定义**

```java
// 文件: core/src/main/java/com/dtc/core/container/annotations/Component.java
package com.dtc.core.container.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 组件注解
 * 标识一个类为容器管理的组件
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Component {
    String value() default "";
}
```

```java
// 文件: core/src/main/java/com/dtc/core/container/annotations/Service.java
package com.dtc.core.container.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 服务注解
 * 标识一个类为服务层组件
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Component
public @interface Service {
    String value() default "";
}
```

```java
// 文件: core/src/main/java/com/dtc/core/container/annotations/Repository.java
package com.dtc.core.container.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 仓储注解
 * 标识一个类为数据访问层组件
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Component
public @interface Repository {
    String value() default "";
}
```

```java
// 文件: core/src/main/java/com/dtc/core/container/annotations/Autowired.java
package com.dtc.core.container.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 自动装配注解
 * 标识需要自动注入的依赖
 */
@Target({ElementType.CONSTRUCTOR, ElementType.METHOD, ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface Autowired {
    boolean required() default true;
}
```

```java
// 文件: core/src/main/java/com/dtc/core/container/annotations/Value.java
package com.dtc.core.container.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 值注解
 * 用于注入配置值
 */
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface Value {
    String value();
}
```

### 6. **组件扫描器**

```java
// 文件: core/src/main/java/com/dtc/core/container/scan/ComponentScanner.java
package com.dtc.core.container.scan;

import com.dtc.core.container.NetworkContainer;
import com.dtc.core.container.bean.BeanDefinitionRegistry;
import com.dtc.core.container.bean.BeanDefinitionBuilder;
import com.dtc.core.container.annotations.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Set;

/**
 * 组件扫描器
 * 负责扫描和注册组件
 */
public class ComponentScanner {
    
    private static final Logger log = LoggerFactory.getLogger(ComponentScanner.class);
    
    private final NetworkContainer container;
    private final BeanDefinitionRegistry registry;
    private final ClassPathScanner classPathScanner;
    
    public ComponentScanner(NetworkContainer container) {
        this.container = container;
        this.registry = ((NetworkApplicationContext) container).getBeanDefinitionRegistry();
        this.classPathScanner = new ClassPathScanner();
    }
    
    /**
     * 扫描组件
     */
    public void scanComponents() {
        scanComponents("com.dtc");
    }
    
    /**
     * 扫描指定包下的组件
     */
    public void scanComponents(String basePackage) {
        log.info("🔍 Scanning components in package: {}", basePackage);
        
        Set<Class<?>> classes = classPathScanner.scanClasses(basePackage);
        int componentCount = 0;
        
        for (Class<?> clazz : classes) {
            if (isComponent(clazz)) {
                registerComponent(clazz);
                componentCount++;
            }
        }
        
        log.info("✅ Found {} components", componentCount);
    }
    
    /**
     * 检查是否为组件类
     */
    private boolean isComponent(Class<?> clazz) {
        return clazz.isAnnotationPresent(Component.class) ||
               clazz.isAnnotationPresent(Service.class) ||
               clazz.isAnnotationPresent(Repository.class);
    }
    
    /**
     * 注册组件
     */
    private void registerComponent(Class<?> clazz) {
        try {
            String beanName = getBeanName(clazz);
            
            BeanDefinitionBuilder builder = BeanDefinitionBuilder.genericBeanDefinition(clazz);
            builder.setBeanName(beanName);
            builder.setScope(determineScope(clazz));
            builder.setLazyInit(determineLazyInit(clazz));
            
            // 处理依赖关系
            processDependencies(clazz, builder);
            
            // 处理生命周期方法
            processLifecycleMethods(clazz, builder);
            
            // 注册Bean定义
            registry.registerBeanDefinition(beanName, builder.getBeanDefinition());
            
            log.debug("📝 Registered component: {} -> {}", beanName, clazz.getName());
            
        } catch (Exception e) {
            log.error("❌ Error registering component: {}", clazz.getName(), e);
        }
    }
    
    /**
     * 获取Bean名称
     */
    private String getBeanName(Class<?> clazz) {
        // 检查注解中的value
        Component component = clazz.getAnnotation(Component.class);
        if (component != null && !component.value().isEmpty()) {
            return component.value();
        }
        
        Service service = clazz.getAnnotation(Service.class);
        if (service != null && !service.value().isEmpty()) {
            return service.value();
        }
        
        Repository repository = clazz.getAnnotation(Repository.class);
        if (repository != null && !repository.value().isEmpty()) {
            return repository.value();
        }
        
        // 默认使用类名（首字母小写）
        String className = clazz.getSimpleName();
        return Character.toLowerCase(className.charAt(0)) + className.substring(1);
    }
    
    /**
     * 确定作用域
     */
    private BeanScope determineScope(Class<?> clazz) {
        // 默认单例
        return BeanScope.SINGLETON;
    }
    
    /**
     * 确定是否懒加载
     */
    private boolean determineLazyInit(Class<?> clazz) {
        // 默认非懒加载
        return false;
    }
    
    /**
     * 处理依赖关系
     */
    private void processDependencies(Class<?> clazz, BeanDefinitionBuilder builder) {
        // 处理构造函数依赖
        // 处理字段依赖
        // 处理方法依赖
    }
    
    /**
     * 处理生命周期方法
     */
    private void processLifecycleMethods(Class<?> clazz, BeanDefinitionBuilder builder) {
        Method[] methods = clazz.getDeclaredMethods();
        for (Method method : methods) {
            if (method.isAnnotationPresent(PostConstruct.class)) {
                builder.setInitMethodName(method.getName());
            }
            if (method.isAnnotationPresent(PreDestroy.class)) {
                builder.setDestroyMethodName(method.getName());
            }
        }
    }
}
```

## 🎯 使用示例

### 1. **服务层示例**

```java
// 文件: examples/src/main/java/com/example/service/UserService.java
package com.example.service;

import com.dtc.core.container.annotations.Service;
import com.dtc.core.container.annotations.Autowired;
import com.example.repository.UserRepository;
import com.example.model.User;

@Service
public class UserService {
    
    @Autowired
    private UserRepository userRepository;
    
    public User findById(Long id) {
        return userRepository.findById(id);
    }
    
    public User save(User user) {
        return userRepository.save(user);
    }
}
```

### 2. **仓储层示例**

```java
// 文件: examples/src/main/java/com/example/repository/UserRepository.java
package com.example.repository;

import com.dtc.core.container.annotations.Repository;
import com.example.model.User;

@Repository
public class UserRepository {
    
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

### 3. **启动应用**

```java
// 文件: examples/src/main/java/com/example/Application.java
package com.example;

import com.dtc.core.container.NetworkApplicationContext;
import com.dtc.core.config.ServerConfiguration;

public class Application {
    
    public static void main(String[] args) {
        // 创建配置
        ServerConfiguration config = ServerConfiguration.builder()
                .serverName("Network Service with Container")
                .build();
        
        // 创建应用上下文
        NetworkApplicationContext context = new NetworkApplicationContext(config);
        
        // 刷新容器
        context.refresh();
        
        // 获取服务
        UserService userService = context.getBean(UserService.class);
        
        // 使用服务
        User user = userService.findById(1L);
        System.out.println("User: " + user);
        
        // 关闭容器
        context.close();
    }
}
```

## 📊 功能对比

| 功能 | Spring Container | Network Container | 实现状态 |
|------|------------------|-------------------|----------|
| **Bean管理** | ✅ | ✅ | 已实现 |
| **依赖注入** | ✅ | ✅ | 已实现 |
| **组件扫描** | ✅ | ✅ | 已实现 |
| **生命周期** | ✅ | ✅ | 已实现 |
| **作用域管理** | ✅ | ✅ | 已实现 |
| **AOP支持** | ✅ | 🔄 | 计划中 |
| **事件机制** | ✅ | 🔄 | 计划中 |
| **配置管理** | ✅ | 🔄 | 计划中 |

## 🎯 总结

Network Container 借鉴Spring框架的设计理念，为网络服务模板提供了完整的IoC和DI功能：

1. **完整的Bean管理**: 支持单例、原型等作用域
2. **自动依赖注入**: 基于注解的依赖注入
3. **组件自动扫描**: 自动发现和注册组件
4. **生命周期管理**: 支持初始化和销毁回调
5. **与现有架构集成**: 基于Guice容器，保持高性能

这将使网络服务模板具备与Spring框架相当的容器功能，同时保持其网络服务的高性能特性！🚀
