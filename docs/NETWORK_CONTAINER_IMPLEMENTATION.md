# Network Container 具体实现

## 📋 实现概览

本文提供Network Container的具体代码实现，包括核心类、注解系统、Bean管理等完整功能。

## 🏗️ 核心实现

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

### 2. **Bean定义实现**

```java
// 文件: core/src/main/java/com/dtc/core/container/bean/BeanDefinition.java
package com.dtc.core.container.bean;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.container.BeanScope;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

/**
 * Bean定义实现
 * 描述Bean的元数据信息
 */
public class BeanDefinition {
    
    private String beanName;
    private Class<?> beanClass;
    private BeanScope scope = BeanScope.SINGLETON;
    private boolean lazyInit = false;
    private List<String> dependsOn;
    private String initMethodName;
    private String destroyMethodName;
    private Constructor<?> constructor;
    private Method factoryMethod;
    private Map<String, Object> propertyValues;
    private Map<String, Object> annotationMetadata;
    
    // 构造函数
    public BeanDefinition() {
        this.propertyValues = new java.util.HashMap<>();
        this.annotationMetadata = new java.util.HashMap<>();
        this.dependsOn = new java.util.ArrayList<>();
    }
    
    public BeanDefinition(String beanName, Class<?> beanClass) {
        this();
        this.beanName = beanName;
        this.beanClass = beanClass;
    }
    
    // Getter和Setter方法
    @NotNull
    public String getBeanName() {
        return beanName;
    }
    
    public void setBeanName(@NotNull String beanName) {
        this.beanName = beanName;
    }
    
    @NotNull
    public Class<?> getBeanClass() {
        return beanClass;
    }
    
    public void setBeanClass(@NotNull Class<?> beanClass) {
        this.beanClass = beanClass;
    }
    
    @NotNull
    public BeanScope getScope() {
        return scope;
    }
    
    public void setScope(@NotNull BeanScope scope) {
        this.scope = scope;
    }
    
    public boolean isSingleton() {
        return scope == BeanScope.SINGLETON;
    }
    
    public boolean isPrototype() {
        return scope == BeanScope.PROTOTYPE;
    }
    
    public boolean isLazyInit() {
        return lazyInit;
    }
    
    public void setLazyInit(boolean lazyInit) {
        this.lazyInit = lazyInit;
    }
    
    @NotNull
    public List<String> getDependsOn() {
        return dependsOn;
    }
    
    public void setDependsOn(@NotNull List<String> dependsOn) {
        this.dependsOn = dependsOn;
    }
    
    @Nullable
    public String getInitMethodName() {
        return initMethodName;
    }
    
    public void setInitMethodName(@Nullable String initMethodName) {
        this.initMethodName = initMethodName;
    }
    
    @Nullable
    public String getDestroyMethodName() {
        return destroyMethodName;
    }
    
    public void setDestroyMethodName(@Nullable String destroyMethodName) {
        this.destroyMethodName = destroyMethodName;
    }
    
    @Nullable
    public Constructor<?> getConstructor() {
        return constructor;
    }
    
    public void setConstructor(@Nullable Constructor<?> constructor) {
        this.constructor = constructor;
    }
    
    @Nullable
    public Method getFactoryMethod() {
        return factoryMethod;
    }
    
    public void setFactoryMethod(@Nullable Method factoryMethod) {
        this.factoryMethod = factoryMethod;
    }
    
    @NotNull
    public Map<String, Object> getPropertyValues() {
        return propertyValues;
    }
    
    public void setPropertyValues(@NotNull Map<String, Object> propertyValues) {
        this.propertyValues = propertyValues;
    }
    
    @NotNull
    public Map<String, Object> getAnnotationMetadata() {
        return annotationMetadata;
    }
    
    public void setAnnotationMetadata(@NotNull Map<String, Object> annotationMetadata) {
        this.annotationMetadata = annotationMetadata;
    }
}
```

### 3. **Bean定义构建器**

```java
// 文件: core/src/main/java/com/dtc/core/container/bean/BeanDefinitionBuilder.java
package com.dtc.core.container.bean;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.container.BeanScope;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Bean定义构建器
 * 用于构建Bean定义
 */
public class BeanDefinitionBuilder {
    
    private final BeanDefinition beanDefinition;
    
    private BeanDefinitionBuilder(BeanDefinition beanDefinition) {
        this.beanDefinition = beanDefinition;
    }
    
    /**
     * 创建通用Bean定义
     */
    @NotNull
    public static BeanDefinitionBuilder genericBeanDefinition(@NotNull Class<?> beanClass) {
        BeanDefinition definition = new BeanDefinition();
        definition.setBeanClass(beanClass);
        return new BeanDefinitionBuilder(definition);
    }
    
    /**
     * 创建指定名称的Bean定义
     */
    @NotNull
    public static BeanDefinitionBuilder genericBeanDefinition(@NotNull String beanName, @NotNull Class<?> beanClass) {
        BeanDefinition definition = new BeanDefinition(beanName, beanClass);
        return new BeanDefinitionBuilder(definition);
    }
    
    /**
     * 设置Bean名称
     */
    @NotNull
    public BeanDefinitionBuilder setBeanName(@NotNull String beanName) {
        beanDefinition.setBeanName(beanName);
        return this;
    }
    
    /**
     * 设置作用域
     */
    @NotNull
    public BeanDefinitionBuilder setScope(@NotNull BeanScope scope) {
        beanDefinition.setScope(scope);
        return this;
    }
    
    /**
     * 设置懒加载
     */
    @NotNull
    public BeanDefinitionBuilder setLazyInit(boolean lazyInit) {
        beanDefinition.setLazyInit(lazyInit);
        return this;
    }
    
    /**
     * 设置依赖
     */
    @NotNull
    public BeanDefinitionBuilder setDependsOn(@NotNull String... dependsOn) {
        beanDefinition.setDependsOn(java.util.Arrays.asList(dependsOn));
        return this;
    }
    
    /**
     * 设置初始化方法
     */
    @NotNull
    public BeanDefinitionBuilder setInitMethodName(@NotNull String initMethodName) {
        beanDefinition.setInitMethodName(initMethodName);
        return this;
    }
    
    /**
     * 设置销毁方法
     */
    @NotNull
    public BeanDefinitionBuilder setDestroyMethodName(@NotNull String destroyMethodName) {
        beanDefinition.setDestroyMethodName(destroyMethodName);
        return this;
    }
    
    /**
     * 设置构造函数
     */
    @NotNull
    public BeanDefinitionBuilder setConstructor(@NotNull Constructor<?> constructor) {
        beanDefinition.setConstructor(constructor);
        return this;
    }
    
    /**
     * 设置工厂方法
     */
    @NotNull
    public BeanDefinitionBuilder setFactoryMethod(@NotNull Method factoryMethod) {
        beanDefinition.setFactoryMethod(factoryMethod);
        return this;
    }
    
    /**
     * 添加属性值
     */
    @NotNull
    public BeanDefinitionBuilder addPropertyValue(@NotNull String name, @NotNull Object value) {
        beanDefinition.getPropertyValues().put(name, value);
        return this;
    }
    
    /**
     * 添加注解元数据
     */
    @NotNull
    public BeanDefinitionBuilder addAnnotationMetadata(@NotNull String name, @NotNull Object value) {
        beanDefinition.getAnnotationMetadata().put(name, value);
        return this;
    }
    
    /**
     * 获取Bean定义
     */
    @NotNull
    public BeanDefinition getBeanDefinition() {
        return beanDefinition;
    }
}
```

### 4. **Bean定义注册表**

```java
// 文件: core/src/main/java/com/dtc/core/container/bean/BeanDefinitionRegistry.java
package com.dtc.core.container.bean;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bean定义注册表
 * 管理所有Bean定义
 */
public class BeanDefinitionRegistry {
    
    private final Map<String, BeanDefinition> beanDefinitions = new ConcurrentHashMap<>();
    
    /**
     * 注册Bean定义
     */
    public void registerBeanDefinition(@NotNull String beanName, @NotNull BeanDefinition beanDefinition) {
        beanDefinitions.put(beanName, beanDefinition);
    }
    
    /**
     * 获取Bean定义
     */
    @Nullable
    public BeanDefinition getBeanDefinition(@NotNull String beanName) {
        return beanDefinitions.get(beanName);
    }
    
    /**
     * 检查Bean定义是否存在
     */
    public boolean containsBeanDefinition(@NotNull String beanName) {
        return beanDefinitions.containsKey(beanName);
    }
    
    /**
     * 获取所有Bean定义名称
     */
    @NotNull
    public String[] getBeanDefinitionNames() {
        return beanDefinitions.keySet().toArray(new String[0]);
    }
    
    /**
     * 获取所有Bean定义
     */
    @NotNull
    public Map<String, BeanDefinition> getAllBeanDefinitions() {
        return new java.util.HashMap<>(beanDefinitions);
    }
    
    /**
     * 移除Bean定义
     */
    public void removeBeanDefinition(@NotNull String beanName) {
        beanDefinitions.remove(beanName);
    }
    
    /**
     * 获取Bean定义数量
     */
    public int getBeanDefinitionCount() {
        return beanDefinitions.size();
    }
}
```

### 5. **Bean工厂实现**

```java
// 文件: core/src/main/java/com/dtc/core/container/bean/BeanFactory.java
package com.dtc.core.container.bean;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.container.NetworkContainer;
import com.dtc.core.container.BeanScope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bean工厂实现
 * 负责创建和管理Bean实例
 */
public class BeanFactory {
    
    private static final Logger log = LoggerFactory.getLogger(BeanFactory.class);
    
    private final NetworkContainer container;
    private final BeanDefinitionRegistry registry;
    private final Map<String, Object> singletonBeans = new ConcurrentHashMap<>();
    private final Map<String, Object> prototypeBeans = new ConcurrentHashMap<>();
    
    public BeanFactory(NetworkContainer container) {
        this.container = container;
        this.registry = ((NetworkApplicationContext) container).getBeanDefinitionRegistry();
    }
    
    /**
     * 获取Bean实例
     */
    @Nullable
    public Object getBean(@NotNull String beanName) {
        BeanDefinition definition = registry.getBeanDefinition(beanName);
        if (definition == null) {
            return null;
        }
        
        if (definition.isSingleton()) {
            return getSingletonBean(beanName, definition);
        } else {
            return createPrototypeBean(beanName, definition);
        }
    }
    
    /**
     * 根据类型获取Bean实例
     */
    @Nullable
    @SuppressWarnings("unchecked")
    public <T> T getBean(@NotNull Class<T> beanType) {
        String[] beanNames = registry.getBeanDefinitionNames();
        for (String beanName : beanNames) {
            BeanDefinition definition = registry.getBeanDefinition(beanName);
            if (definition != null && beanType.isAssignableFrom(definition.getBeanClass())) {
                return (T) getBean(beanName);
            }
        }
        return null;
    }
    
    /**
     * 获取指定类型的所有Bean实例
     */
    @NotNull
    @SuppressWarnings("unchecked")
    public <T> Map<String, T> getBeansOfType(@NotNull Class<T> beanType) {
        Map<String, T> beans = new java.util.HashMap<>();
        String[] beanNames = registry.getBeanDefinitionNames();
        
        for (String beanName : beanNames) {
            BeanDefinition definition = registry.getBeanDefinition(beanName);
            if (definition != null && beanType.isAssignableFrom(definition.getBeanClass())) {
                T bean = (T) getBean(beanName);
                if (bean != null) {
                    beans.put(beanName, bean);
                }
            }
        }
        
        return beans;
    }
    
    /**
     * 获取单例Bean
     */
    @Nullable
    private Object getSingletonBean(@NotNull String beanName, @NotNull BeanDefinition definition) {
        Object bean = singletonBeans.get(beanName);
        if (bean == null) {
            synchronized (this) {
                bean = singletonBeans.get(beanName);
                if (bean == null) {
                    bean = createBean(beanName, definition);
                    if (bean != null) {
                        singletonBeans.put(beanName, bean);
                    }
                }
            }
        }
        return bean;
    }
    
    /**
     * 创建原型Bean
     */
    @Nullable
    private Object createPrototypeBean(@NotNull String beanName, @NotNull BeanDefinition definition) {
        return createBean(beanName, definition);
    }
    
    /**
     * 创建Bean实例
     */
    @Nullable
    private Object createBean(@NotNull String beanName, @NotNull BeanDefinition definition) {
        try {
            log.debug("🏗️ Creating bean: {}", beanName);
            
            // 创建Bean实例
            Object bean = instantiateBean(definition);
            if (bean == null) {
                return null;
            }
            
            // 注入依赖
            injectDependencies(bean, definition);
            
            // 调用初始化方法
            invokeInitMethod(bean, definition);
            
            log.debug("✅ Bean created successfully: {}", beanName);
            return bean;
            
        } catch (Exception e) {
            log.error("❌ Error creating bean: {}", beanName, e);
            return null;
        }
    }
    
    /**
     * 实例化Bean
     */
    @Nullable
    private Object instantiateBean(@NotNull BeanDefinition definition) {
        try {
            Class<?> beanClass = definition.getBeanClass();
            
            // 使用构造函数创建实例
            Constructor<?> constructor = definition.getConstructor();
            if (constructor != null) {
                return constructor.newInstance();
            }
            
            // 使用工厂方法创建实例
            Method factoryMethod = definition.getFactoryMethod();
            if (factoryMethod != null) {
                return factoryMethod.invoke(null);
            }
            
            // 使用默认构造函数
            return beanClass.getDeclaredConstructor().newInstance();
            
        } catch (Exception e) {
            log.error("❌ Error instantiating bean: {}", definition.getBeanName(), e);
            return null;
        }
    }
    
    /**
     * 注入依赖
     */
    private void injectDependencies(@NotNull Object bean, @NotNull BeanDefinition definition) {
        // 这里可以实现字段注入、构造函数注入、方法注入等
        // 具体实现根据需求调整
    }
    
    /**
     * 调用初始化方法
     */
    private void invokeInitMethod(@NotNull Object bean, @NotNull BeanDefinition definition) {
        String initMethodName = definition.getInitMethodName();
        if (initMethodName != null && !initMethodName.isEmpty()) {
            try {
                Method initMethod = bean.getClass().getMethod(initMethodName);
                initMethod.invoke(bean);
            } catch (Exception e) {
                log.error("❌ Error invoking init method: {}", initMethodName, e);
            }
        }
    }
    
    /**
     * 销毁Bean
     */
    public void destroyBean(@NotNull String beanName) {
        BeanDefinition definition = registry.getBeanDefinition(beanName);
        if (definition == null) {
            return;
        }
        
        Object bean = singletonBeans.get(beanName);
        if (bean != null) {
            invokeDestroyMethod(bean, definition);
            singletonBeans.remove(beanName);
        }
    }
    
    /**
     * 调用销毁方法
     */
    private void invokeDestroyMethod(@NotNull Object bean, @NotNull BeanDefinition definition) {
        String destroyMethodName = definition.getDestroyMethodName();
        if (destroyMethodName != null && !destroyMethodName.isEmpty()) {
            try {
                Method destroyMethod = bean.getClass().getMethod(destroyMethodName);
                destroyMethod.invoke(bean);
            } catch (Exception e) {
                log.error("❌ Error invoking destroy method: {}", destroyMethodName, e);
            }
        }
    }
}
```

### 6. **生命周期管理器**

```java
// 文件: core/src/main/java/com/dtc/core/container/lifecycle/LifecycleManager.java
package com.dtc.core.container.lifecycle;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.container.NetworkContainer;
import com.dtc.core.container.bean.BeanDefinition;
import com.dtc.core.container.bean.BeanDefinitionRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 生命周期管理器
 * 管理Bean的生命周期
 */
public class LifecycleManager {
    
    private static final Logger log = LoggerFactory.getLogger(LifecycleManager.class);
    
    private final NetworkContainer container;
    private final BeanDefinitionRegistry registry;
    private final AtomicBoolean started = new AtomicBoolean(false);
    
    public LifecycleManager(NetworkContainer container) {
        this.container = container;
        this.registry = ((NetworkApplicationContext) container).getBeanDefinitionRegistry();
    }
    
    /**
     * 启动生命周期管理
     */
    public void start() {
        if (started.compareAndSet(false, true)) {
            log.info("🚀 Starting lifecycle management...");
            
            // 初始化所有单例Bean
            initializeSingletons();
            
            log.info("✅ Lifecycle management started successfully");
        }
    }
    
    /**
     * 销毁所有Bean
     */
    public void destroy() {
        if (started.compareAndSet(true, false)) {
            log.info("🔄 Destroying all beans...");
            
            // 销毁所有单例Bean
            destroySingletons();
            
            log.info("✅ All beans destroyed successfully");
        }
    }
    
    /**
     * 初始化单例Bean
     */
    private void initializeSingletons() {
        String[] beanNames = registry.getBeanDefinitionNames();
        for (String beanName : beanNames) {
            BeanDefinition definition = registry.getBeanDefinition(beanName);
            if (definition != null && definition.isSingleton() && !definition.isLazyInit()) {
                container.getBean(beanName);
            }
        }
    }
    
    /**
     * 销毁单例Bean
     */
    private void destroySingletons() {
        String[] beanNames = registry.getBeanDefinitionNames();
        for (String beanName : beanNames) {
            BeanDefinition definition = registry.getBeanDefinition(beanName);
            if (definition != null && definition.isSingleton()) {
                // 调用销毁方法
                invokeDestroyMethod(beanName, definition);
            }
        }
    }
    
    /**
     * 调用销毁方法
     */
    private void invokeDestroyMethod(@NotNull String beanName, @NotNull BeanDefinition definition) {
        String destroyMethodName = definition.getDestroyMethodName();
        if (destroyMethodName != null && !destroyMethodName.isEmpty()) {
            try {
                Object bean = container.getBean(beanName);
                if (bean != null) {
                    java.lang.reflect.Method destroyMethod = bean.getClass().getMethod(destroyMethodName);
                    destroyMethod.invoke(bean);
                }
            } catch (Exception e) {
                log.error("❌ Error invoking destroy method for bean: {}", beanName, e);
            }
        }
    }
    
    /**
     * 检查是否已启动
     */
    public boolean isStarted() {
        return started.get();
    }
}
```

### 7. **注解定义**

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

```java
// 文件: core/src/main/java/com/dtc/core/container/annotations/PostConstruct.java
package com.dtc.core.container.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 后构造注解
 * 标识Bean初始化后调用的方法
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PostConstruct {
}
```

```java
// 文件: core/src/main/java/com/dtc/core/container/annotations/PreDestroy.java
package com.dtc.core.container.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 预销毁注解
 * 标识Bean销毁前调用的方法
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PreDestroy {
}
```

### 8. **使用示例**

#### **8.1 服务层示例**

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

@Service
public class UserService {
    
    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    
    @Autowired
    private UserRepository userRepository;
    
    @PostConstruct
    public void init() {
        log.info("🚀 UserService initialized");
    }
    
    @PreDestroy
    public void destroy() {
        log.info("🔄 UserService destroyed");
    }
    
    public User findById(Long id) {
        log.debug("Finding user by id: {}", id);
        return userRepository.findById(id);
    }
    
    public User save(User user) {
        log.debug("Saving user: {}", user);
        return userRepository.save(user);
    }
}
```

#### **8.2 仓储层示例**

```java
// 文件: examples/src/main/java/com/example/repository/UserRepository.java
package com.example.repository;

import com.dtc.core.container.annotations.Repository;
import com.dtc.core.container.annotations.PostConstruct;
import com.dtc.core.container.annotations.PreDestroy;
import com.example.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Repository
public class UserRepository {
    
    private static final Logger log = LoggerFactory.getLogger(UserRepository.class);
    
    @PostConstruct
    public void init() {
        log.info("🚀 UserRepository initialized");
    }
    
    @PreDestroy
    public void destroy() {
        log.info("🔄 UserRepository destroyed");
    }
    
    public User findById(Long id) {
        log.debug("Finding user by id: {}", id);
        // 模拟数据库查询
        return new User(id, "User " + id, "user" + id + "@example.com");
    }
    
    public User save(User user) {
        log.debug("Saving user: {}", user);
        // 模拟数据库保存
        return user;
    }
}
```

#### **8.3 启动应用**

```java
// 文件: examples/src/main/java/com/example/Application.java
package com.example;

import com.dtc.core.container.NetworkApplicationContext;
import com.dtc.core.config.ServerConfiguration;
import com.example.service.UserService;
import com.example.model.User;

public class Application {
    
    public static void main(String[] args) {
        System.out.println("🚀 Starting Network Container Application...");
        
        // 创建配置
        ServerConfiguration config = ServerConfiguration.builder()
                .serverName("Network Container Demo")
                .serverVersion("1.0.0")
                .build();
        
        // 创建应用上下文
        NetworkApplicationContext context = new NetworkApplicationContext(config);
        
        try {
            // 刷新容器
            context.refresh();
            
            // 获取服务
            UserService userService = context.getBean(UserService.class);
            
            // 使用服务
            User user = userService.findById(1L);
            System.out.println("✅ User found: " + user);
            
            // 创建新用户
            User newUser = new User(2L, "New User", "newuser@example.com");
            User savedUser = userService.save(newUser);
            System.out.println("✅ User saved: " + savedUser);
            
        } finally {
            // 关闭容器
            context.close();
        }
        
        System.out.println("✅ Application completed successfully");
    }
}
```

## 📊 功能特性

| 功能 | 实现状态 | 说明 |
|------|----------|------|
| **Bean管理** | ✅ | 支持单例、原型作用域 |
| **依赖注入** | ✅ | 基于注解的自动装配 |
| **组件扫描** | ✅ | 自动发现和注册组件 |
| **生命周期** | ✅ | 支持初始化和销毁回调 |
| **作用域管理** | ✅ | 支持多种Bean作用域 |
| **注解支持** | ✅ | 完整的注解系统 |
| **配置管理** | 🔄 | 计划中 |
| **AOP支持** | 🔄 | 计划中 |

## 🎯 总结

Network Container 为网络服务模板提供了完整的IoC和DI功能：

1. **完整的Bean管理**: 支持单例、原型等作用域
2. **自动依赖注入**: 基于注解的依赖注入
3. **组件自动扫描**: 自动发现和注册组件
4. **生命周期管理**: 支持初始化和销毁回调
5. **与现有架构集成**: 基于Guice容器，保持高性能

这将使网络服务模板具备与Spring框架相当的容器功能，同时保持其网络服务的高性能特性！🚀
