# 自研IoC框架设计文档

## 📋 概述

本文档设计一个全新的自研IoC框架，借鉴Spring和Guice的优点，为网络服务模板提供高性能、易用的依赖注入功能。

## 🎯 设计目标

### 1. **借鉴Spring的优点**
- 丰富的注解系统
- 强大的生命周期管理
- 灵活的配置方式
- 完善的AOP支持
- 企业级特性

### 2. **借鉴Guice的优点**
- 高性能的依赖注入
- 编译时类型安全
- 简洁的API设计
- 轻量级实现
- 优秀的性能表现

### 3. **自研框架的优势**
- 针对网络服务优化
- 更好的性能表现
- 更简洁的API
- 更灵活的扩展性
- 与现有架构完美集成

## 🏗️ 架构设计

### 1. **整体架构**

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                            自研IoC框架架构                                      │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                        ioc-core (核心模块)                             │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ Container       │  │ BeanFactory     │  │ BeanRegistry    │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  │                                                                         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ DependencyGraph │  │ LifecycleManager│  │ EventPublisher  │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                   │                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                      ioc-annotations (注解模块)                       │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ @Component      │  │ @Service        │  │ @Repository     │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  │                                                                         │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ @Autowired      │  │ @Value          │  │ @PostConstruct  │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                   │                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                      ioc-scanner (扫描模块)                           │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ ComponentScanner│  │ AnnotationScanner│  │ ClassPathScanner │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                   │                                           │
│  ┌─────────────────────────────────────────────────────────────────────────┐    │
│  │                    ioc-lifecycle (生命周期模块)                        │    │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐        │    │
│  │  │ LifecycleManager│  │ Initialization  │  │ Destruction     │        │    │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘        │    │
│  └─────────────────────────────────────────────────────────────────────────┘    │
│                                                                                 │
└─────────────────────────────────────────────────────────────────────────────────┘
```

### 2. **模块划分**

| 模块 | 功能 | 依赖关系 |
|------|------|----------|
| **ioc-core** | 核心容器、Bean管理、依赖注入 | 无 |
| **ioc-annotations** | 注解定义 | 无 |
| **ioc-scanner** | 组件扫描、注解处理 | ioc-annotations |
| **ioc-lifecycle** | 生命周期管理 | ioc-core, ioc-annotations |
| **ioc-aop** | AOP支持 | ioc-core, ioc-annotations |
| **ioc-config** | 配置管理 | ioc-core, ioc-annotations |

## 🔧 核心设计

### 1. **容器接口设计**

```java
/**
 * 自研IoC容器接口
 * 借鉴Spring ApplicationContext和Guice Injector的优点
 */
public interface IoCContainer {
    
    /**
     * 获取Bean实例
     */
    <T> T getBean(Class<T> beanType);
    
    /**
     * 根据名称获取Bean实例
     */
    Object getBean(String beanName);
    
    /**
     * 根据名称和类型获取Bean实例
     */
    <T> T getBean(String beanName, Class<T> beanType);
    
    /**
     * 获取指定类型的所有Bean实例
     */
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
    Class<?> getType(String beanName);
    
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

### 2. **Bean定义设计**

```java
/**
 * Bean定义接口
 * 借鉴Spring BeanDefinition的设计
 */
public interface BeanDefinition {
    
    String getBeanName();
    Class<?> getBeanClass();
    BeanScope getScope();
    boolean isSingleton();
    boolean isPrototype();
    boolean isLazyInit();
    List<String> getDependsOn();
    String getInitMethodName();
    String getDestroyMethodName();
    Constructor<?> getConstructor();
    Method getFactoryMethod();
    Map<String, Object> getPropertyValues();
    Map<String, Object> getAnnotationMetadata();
}
```

### 3. **依赖注入设计**

```java
/**
 * 依赖注入器接口
 * 借鉴Guice的依赖注入机制
 */
public interface DependencyInjector {
    
    /**
     * 注入依赖
     */
    void injectDependencies(Object bean, BeanDefinition definition);
    
    /**
     * 注入字段依赖
     */
    void injectFieldDependencies(Object bean, Class<?> beanClass);
    
    /**
     * 注入构造函数依赖
     */
    Object createBeanWithConstructor(Constructor<?> constructor, Object[] args);
    
    /**
     * 注入方法依赖
     */
    void injectMethodDependencies(Object bean, Class<?> beanClass);
}
```

## 📊 与现有框架对比

### 1. **性能对比**

| 特性 | Spring | Guice | 自研IoC | 优势 |
|------|--------|-------|---------|------|
| **启动速度** | 中等 | 快 | 很快 | 针对网络服务优化 |
| **内存占用** | 高 | 低 | 很低 | 轻量级实现 |
| **运行时性能** | 中等 | 高 | 很高 | 编译时优化 |
| **类型安全** | 运行时 | 编译时 | 编译时 | 编译时检查 |

### 2. **功能对比**

| 功能 | Spring | Guice | 自研IoC | 实现方式 |
|------|--------|-------|---------|----------|
| **Bean管理** | ✅ | ✅ | ✅ | 借鉴Spring的BeanDefinition |
| **依赖注入** | ✅ | ✅ | ✅ | 借鉴Guice的高性能注入 |
| **生命周期** | ✅ | ❌ | ✅ | 借鉴Spring的生命周期 |
| **AOP支持** | ✅ | ✅ | ✅ | 借鉴Spring的AOP |
| **事件机制** | ✅ | ❌ | ✅ | 借鉴Spring的事件 |
| **配置管理** | ✅ | ❌ | ✅ | 借鉴Spring的配置 |

### 3. **API设计对比**

| 特性 | Spring | Guice | 自研IoC | 设计理念 |
|------|--------|-------|---------|----------|
| **注解系统** | 丰富 | 简洁 | 平衡 | 借鉴Spring的注解，简化使用 |
| **配置方式** | XML/注解 | 代码 | 注解优先 | 注解优先，代码配置 |
| **API复杂度** | 高 | 低 | 中等 | 平衡易用性和功能 |
| **学习曲线** | 陡峭 | 平缓 | 平缓 | 借鉴Guice的简洁性 |

## 🚀 实现计划

### 1. **第一阶段：核心功能**
- 实现基础容器
- 实现Bean管理
- 实现依赖注入
- 实现生命周期管理

### 2. **第二阶段：注解系统**
- 实现注解扫描
- 实现注解处理
- 实现自动配置

### 3. **第三阶段：高级功能**
- 实现AOP支持
- 实现事件机制
- 实现配置管理

### 4. **第四阶段：集成优化**
- 与现有架构集成
- 性能优化
- 测试完善

## 🎯 总结

自研IoC框架将结合Spring和Guice的优点：

1. **借鉴Spring的优点**：
   - 丰富的注解系统
   - 强大的生命周期管理
   - 灵活的配置方式
   - 完善的AOP支持

2. **借鉴Guice的优点**：
   - 高性能的依赖注入
   - 编译时类型安全
   - 简洁的API设计
   - 轻量级实现

3. **自研框架的优势**：
   - 针对网络服务优化
   - 更好的性能表现
   - 更简洁的API
   - 更灵活的扩展性

这将为网络服务模板提供一个高性能、易用的依赖注入框架！🚀
