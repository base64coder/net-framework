package com.dtc.framework.beans.factory.support;

import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.annotation.PostConstruct;
import com.dtc.framework.beans.annotation.PreDestroy;
import com.dtc.framework.beans.annotation.Value;
import com.dtc.framework.beans.exception.BeanCreationException;
import com.dtc.framework.beans.exception.BeansException;
import com.dtc.framework.beans.factory.BeanFactory;
import com.dtc.framework.beans.factory.BeanPostProcessor;
import com.dtc.framework.beans.factory.bytecode.BeanInstantiator;
import com.dtc.framework.beans.factory.bytecode.ByteBuddyAccessorGenerator;
import com.dtc.framework.beans.factory.bytecode.FieldAccessor;
import com.dtc.framework.beans.factory.bytecode.ReflectionUtils;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.config.StringValueResolver;
import com.dtc.framework.beans.scope.Scope;

import jakarta.inject.Named;
import jakarta.inject.Provider;

/**
 * 核心 Bean 工厂实现
 * 包含特性：12(循环依赖), 3(生命周期), 2(依赖注入)
 */
public class DefaultListableBeanFactory implements ConfigurableListableBeanFactory {
    private static final Logger log = LoggerFactory.getLogger(DefaultListableBeanFactory.class);

    // Bean定义 Map
    private final Map<String, BeanDefinition> beanDefinitionMap = new ConcurrentHashMap<>();
    
    // 一级缓存：单例池
    private final Map<String, Object> singletonObjects = new ConcurrentHashMap<>();
    
    // 二级缓存：早期对象（未填充属性，用于解决循环依赖）
    private final Map<String, Object> earlySingletonObjects = new ConcurrentHashMap<>();
    
    // 三级缓存：单例工厂（用于AOP代理提前生成）
    private final Map<String, ObjectFactory<?>> singletonFactories = new ConcurrentHashMap<>();
    
    // 扩展处理器（使用线程安全的 CopyOnWriteArrayList）
    private final List<BeanPostProcessor> beanPostProcessors = new CopyOnWriteArrayList<>();
    
    // 可解析的依赖（如 ApplicationContext）
    private final Map<Class<?>, Object> resolvableDependencies = new ConcurrentHashMap<>();

    @Override
    public void registerResolvableDependency(Class<?> dependencyType, Object autowiredValue) {
        resolvableDependencies.put(dependencyType, autowiredValue);
    }
    
    @Override
    public void ignoreDependencyType(Class<?> type) {
        ignoredDependencyTypes.add(type);
    }
    
    @Override
    public void ignoreDependencyInterface(Class<?> ifc) {
        ignoredDependencyInterfaces.add(ifc);
    }

    // 正在创建中的Bean集合
    private final Set<String> singletonsCurrentlyInCreation = Collections.newSetFromMap(new ConcurrentHashMap<>());
    
    // 细粒度锁：每个 beanName 一个锁对象（用于解决循环依赖时的线程安全）
    private final Map<String, Object> singletonLocks = new ConcurrentHashMap<>();
    
    // 循环依赖检测：记录创建路径（用于警告和调试）
    private final ThreadLocal<List<String>> creationPath = ThreadLocal.withInitial(ArrayList::new);
    
    /**
     * 获取指定 beanName 的锁对象（用于细粒度锁定）
     */
    private Object getSingletonLock(String beanName) {
        return singletonLocks.computeIfAbsent(beanName, k -> new Object());
    }
    
    // 循环依赖深度限制（防止无限递归）
    private static final int MAX_CIRCULAR_DEPENDENCY_DEPTH = 50;

    // ByteBuddy 访问器生成器
    private final ByteBuddyAccessorGenerator accessorGenerator = new ByteBuddyAccessorGenerator();
    
    // 注入元数据缓存 (Class -> List<InjectionPoint>)
    private final Map<Class<?>, List<InjectionPoint>> injectionMetadataCache = new ConcurrentHashMap<>();
    
    // 构造器缓存 (Class -> Constructor<?>)
    private final Map<Class<?>, Constructor<?>> constructorCache = new ConcurrentHashMap<>();
    
    // 工厂方法缓存 (BeanDefinition -> Method)
    private final Map<String, Method> factoryMethodCache = new ConcurrentHashMap<>();
    
    // Bean 创建指标
    private final Map<String, BeanCreationMetrics> beanMetrics = new ConcurrentHashMap<>();
    
    // 值解析器
    private final List<StringValueResolver> embeddedValueResolvers = new CopyOnWriteArrayList<>();
    
    // Scope 映射：Scope 注解类型 -> Scope 实现
    private final Map<Class<? extends Annotation>, Scope> scopeMap = new ConcurrentHashMap<>();
    
    // 忽略的依赖类型（用于自动装配）
    private final Set<Class<?>> ignoredDependencyTypes = new HashSet<>();
    
    // 忽略的依赖接口（用于自动装配）
    private final Set<Class<?>> ignoredDependencyInterfaces = new HashSet<>();

    public void registerBeanDefinition(String beanName, BeanDefinition beanDefinition) {
        beanDefinitionMap.put(beanName, beanDefinition);
    }
    
    /**
     * 注册 Scope
     * 
     * @param scopeAnnotation Scope 注解类型
     * @param scope Scope 实现
     */
    public void registerScope(Class<? extends Annotation> scopeAnnotation, Scope scope) {
        if (scopeAnnotation == null || scope == null) {
            throw new IllegalArgumentException("Scope annotation and implementation cannot be null");
        }
        scopeMap.put(scopeAnnotation, scope);
        log.debug("Registered scope: {} -> {}", scopeAnnotation.getSimpleName(), scope);
    }
    
    /**
     * 获取 Scope 实现
     */
    public Scope getScope(Class<? extends Annotation> scopeAnnotation) {
        return scopeMap.get(scopeAnnotation);
    }

    public void addBeanPostProcessor(BeanPostProcessor processor) {
        this.beanPostProcessors.add(processor);
    }

    public List<BeanPostProcessor> getBeanPostProcessors() {
        return this.beanPostProcessors;
    }

    @Override
    public Object getBean(String name) throws BeansException {
        return doGetBean(name);
    }

    @Override
    public <T> T getBean(String name, Class<T> requiredType) throws BeansException {
        return requiredType.cast(getBean(name));
    }

    @Override
    public <T> T getBean(Class<T> requiredType) throws BeansException {
        // 简化实现：遍历查找。优化方案：维护 type -> names 的索引
        List<String> candidates = new ArrayList<>();
        for (Map.Entry<String, BeanDefinition> entry : beanDefinitionMap.entrySet()) {
            if (entry.getValue().getBeanClass() != null && requiredType.isAssignableFrom(entry.getValue().getBeanClass())) {
                candidates.add(entry.getKey());
            }
        }
        
        if (candidates.isEmpty()) {
            // 尝试在单例池中查找（处理手动注册的单例）
            for (Map.Entry<String, Object> entry : singletonObjects.entrySet()) {
                if (requiredType.isInstance(entry.getValue())) {
                    return requiredType.cast(entry.getValue());
                }
            }
            throw new BeansException("No bean found of type " + requiredType.getName());
        }
        
        if (candidates.size() > 1) {
            // 如果有多个，优先找 Primary
            for (String candidate : candidates) {
                if (beanDefinitionMap.get(candidate).isPrimary()) {
                    return getBean(candidate, requiredType);
                }
            }
            throw new BeansException("Multiple beans found of type " + requiredType.getName() + ": " + candidates);
        }
        
        return getBean(candidates.get(0), requiredType);
    }

    @Override
    public boolean containsBean(String name) {
        return singletonObjects.containsKey(name) || beanDefinitionMap.containsKey(name);
    }

    @Override
    public boolean isSingleton(String name) throws BeansException {
        Object singleton = singletonObjects.get(name);
        if (singleton != null) return true;
        
        BeanDefinition bd = beanDefinitionMap.get(name);
        if (bd == null) throw new BeansException("No bean named '" + name + "' available");
        return bd.isSingleton();
    }

    @Override
    public boolean isPrototype(String name) throws BeansException {
        BeanDefinition bd = beanDefinitionMap.get(name);
        if (bd == null) throw new BeansException("No bean named '" + name + "' available");
        return bd.isPrototype();
    }

    protected Object doGetBean(String beanName) {
        long startTime = System.currentTimeMillis();
        BeanCreationMetrics metrics = beanMetrics.computeIfAbsent(beanName, k -> new BeanCreationMetrics());
        
        try {
            // 1. 尝试从缓存获取
            Object sharedInstance = getSingleton(beanName);
            if (sharedInstance != null) {
                metrics.recordCacheHit();
                if (log.isTraceEnabled()) {
                    log.trace("Bean '{}' retrieved from cache", beanName);
                }
                return sharedInstance;
            }

            BeanDefinition bd = beanDefinitionMap.get(beanName);
            if (bd == null) {
                throw new BeansException("No bean named '" + beanName + "' available");
            }

            // 2. 简化的循环依赖检测
            if (!checkCircularDependency(beanName)) {
                throw new BeanCreationException(beanName, 
                    "Circular dependency detected. Creation path: " + getCurrentCreationPath());
            }

            // 3. 检查是否有自定义 Scope
            Scope customScope = getCustomScope(bd);
            if (customScope != null) {
                return getScopedBean(beanName, bd, customScope);
            }
            
            // 4. 创建 Bean（标准 Scope：singleton 或 prototype）
            if (bd.isSingleton()) {
                return getSingleton(beanName, () -> {
                    try {
                        return createBean(beanName, bd);
                    } catch (Exception e) {
                        metrics.recordCreationFailure();
                        throw new BeanCreationException(beanName, "Creation failed", e);
                    }
                });
            } else {
                return createBean(beanName, bd);
            }
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            metrics.recordCreation(duration);
            if (log.isDebugEnabled() && duration > 100) {
                log.debug("Bean '{}' creation took {}ms", beanName, duration);
            }
            cleanupCreationPath(beanName);
        }
    }
    
    /**
     * 简化的循环依赖检测
     * 返回 true 表示可以继续创建，false 表示检测到循环依赖
     */
    private boolean checkCircularDependency(String beanName) {
        List<String> path = creationPath.get();
        
        // 如果已经在创建路径中，检测到循环依赖
        if (path.contains(beanName)) {
            path.add(beanName);
            String circularPath = String.join(" -> ", path);
            
            // 检查深度限制
            if (path.size() > MAX_CIRCULAR_DEPENDENCY_DEPTH) {
                log.error("Circular dependency depth exceeded maximum limit ({}): {}", 
                    MAX_CIRCULAR_DEPENDENCY_DEPTH, circularPath);
                return false;
            }
            
            // 记录循环依赖警告（但允许继续，因为三级缓存可以处理）
            log.warn("Circular dependency detected (will be resolved by three-level cache): {}", circularPath);
            return true; // 三级缓存可以处理，允许继续
        }
        
        // 添加到创建路径
        path.add(beanName);
        return true;
    }
    
    /**
     * 获取当前创建路径（用于错误信息）
     */
    private String getCurrentCreationPath() {
        List<String> path = creationPath.get();
        return path.isEmpty() ? "[]" : String.join(" -> ", path);
    }
    
    /**
     * 清理创建路径
     */
    private void cleanupCreationPath(String beanName) {
        List<String> path = creationPath.get();
        if (!path.isEmpty() && path.get(path.size() - 1).equals(beanName)) {
            path.remove(path.size() - 1);
        }
        if (path.isEmpty()) {
            creationPath.remove();
        }
    }

    // 三级缓存核心逻辑（优化：使用细粒度锁，消除竞态条件）
    protected Object getSingleton(String beanName) {
        // 第一级缓存：直接返回已完成的单例（快速路径，无锁）
        Object singletonObject = singletonObjects.get(beanName);
        if (singletonObject != null) {
            return singletonObject;
        }
        
        // 如果不在创建中，直接返回 null（不需要检查二级和三级缓存）
        if (!singletonsCurrentlyInCreation.contains(beanName)) {
            return null;
        }
        
        // 如果正在创建中，使用细粒度锁检查二级和三级缓存
        synchronized (getSingletonLock(beanName)) {
            // 双重检查：再次检查一级缓存（可能在其他线程中已创建完成）
            singletonObject = singletonObjects.get(beanName);
            if (singletonObject != null) {
                return singletonObject;
            }
            
            // 再次确认正在创建中（可能在加锁期间状态已改变）
            if (!singletonsCurrentlyInCreation.contains(beanName)) {
                return null;
            }
            
            // 第二级缓存：早期对象（已实例化但未完成初始化）
            singletonObject = earlySingletonObjects.get(beanName);
            if (singletonObject != null) {
                return singletonObject;
            }
            
            // 第三级缓存：单例工厂（用于 AOP 代理）
            ObjectFactory<?> singletonFactory = singletonFactories.get(beanName);
            if (singletonFactory != null) {
                singletonObject = singletonFactory.getObject();
                // 提升到二级缓存
                earlySingletonObjects.put(beanName, singletonObject);
                singletonFactories.remove(beanName);
                return singletonObject;
            }
        }
        return null;
    }

    /**
     * 获取单例 Bean（使用双重检查锁定和细粒度锁）
     * 优化并发性能，使用细粒度锁机制
     */
    public Object getSingleton(String beanName, ObjectFactory<?> singletonFactory) {
        // 第一级检查：快速路径，无需加锁
        Object singletonObject = this.singletonObjects.get(beanName);
        if (singletonObject != null) {
            return singletonObject;
        }
        
        // 使用细粒度锁，只锁定当前 beanName
        synchronized (getSingletonLock(beanName)) {
            // 第二级检查：双重检查锁定
            singletonObject = this.singletonObjects.get(beanName);
            if (singletonObject != null) {
                return singletonObject;
            }
            
            // 标记为正在创建
            singletonsCurrentlyInCreation.add(beanName);
            try {
                // 创建 Bean 实例（这里可能触发循环依赖，需要三级缓存支持）
                singletonObject = singletonFactory.getObject();
                
                // 添加到一级缓存（完成创建的单例）
                this.singletonObjects.put(beanName, singletonObject);
                
                // 清理二级和三级缓存
                this.singletonFactories.remove(beanName);
                this.earlySingletonObjects.remove(beanName);
            } finally {
                // 移除创建标记
                singletonsCurrentlyInCreation.remove(beanName);
                // 清理锁对象（可选，避免内存泄漏）
                singletonLocks.remove(beanName);
            }
            return singletonObject;
        }
    }

    protected Object createBean(String beanName, BeanDefinition bd) {
        long startTime = System.currentTimeMillis();
        if (log.isDebugEnabled()) {
            log.debug("Creating bean '{}' of type {}", beanName, 
                bd.getBeanClass() != null ? bd.getBeanClass().getSimpleName() : "unknown");
        }
        
        try {
            // 1. 实例化
            long instantiationStart = System.currentTimeMillis();
            Object instance = createBeanInstance(bd);
            long instantiationTime = System.currentTimeMillis() - instantiationStart;
            if (log.isTraceEnabled()) {
                log.trace("Bean '{}' instantiation took {}ms", beanName, instantiationTime);
            }

            // 2. 提前暴露单例工厂（解决循环依赖 + AOP）
            // 注意：getSingleton 方法已经标记了 singletonsCurrentlyInCreation
            // addSingletonFactory 内部会再次检查，确保线程安全
            if (bd.isSingleton()) {
                final Object finalInstance = instance;
                addSingletonFactory(beanName, () -> getEarlyBeanReference(beanName, bd, finalInstance));
                if (log.isTraceEnabled()) {
                    log.trace("Bean '{}' singleton factory added to level-3 cache", beanName);
                }
            }

            // 3. 属性注入
            long populationStart = System.currentTimeMillis();
            populateBean(beanName, bd, instance);
            long populationTime = System.currentTimeMillis() - populationStart;
            if (log.isTraceEnabled()) {
                log.trace("Bean '{}' population took {}ms", beanName, populationTime);
            }

            // 4. 初始化
            long initializationStart = System.currentTimeMillis();
            instance = initializeBean(beanName, instance, bd);
            long initializationTime = System.currentTimeMillis() - initializationStart;
            if (log.isTraceEnabled()) {
                log.trace("Bean '{}' initialization took {}ms", beanName, initializationTime);
            }

            long totalTime = System.currentTimeMillis() - startTime;
            if (log.isDebugEnabled()) {
                log.debug("Bean '{}' created successfully in {}ms (instantiation: {}ms, population: {}ms, initialization: {}ms)", 
                    beanName, totalTime, instantiationTime, populationTime, initializationTime);
            }

            return instance;
        } catch (Exception e) {
            long totalTime = System.currentTimeMillis() - startTime;
            log.error("Bean '{}' creation failed after {}ms", beanName, totalTime, e);
            throw new BeanCreationException(beanName, "Bean creation failed", e);
        }
    }
    
    /**
     * 添加单例工厂到三级缓存（用于解决循环依赖）
     * 使用细粒度锁优化并发性能
     */
    private void addSingletonFactory(String beanName, ObjectFactory<?> singletonFactory) {
        // 快速检查：如果已经在一级缓存中，不需要添加工厂
        if (this.singletonObjects.containsKey(beanName)) {
            return;
        }
        
        // 使用细粒度锁
        synchronized (getSingletonLock(beanName)) {
            // 双重检查：再次确认
            if (!this.singletonObjects.containsKey(beanName)) {
                // 添加到三级缓存
                this.singletonFactories.put(beanName, singletonFactory);
                // 清理二级缓存（三级缓存优先级更高）
                this.earlySingletonObjects.remove(beanName);
            }
        }
    }

    // 用于 AOP 的 Hook
    protected Object getEarlyBeanReference(String beanName, BeanDefinition bd, Object bean) {
        Object exposedObject = bean;
        // 这里可以遍历 SmartInstantiationAwareBeanPostProcessor 进行 AOP 代理
        return exposedObject;
    }
    
    /**
     * 获取自定义 Scope 的 Bean
     */
    private Object getScopedBean(String beanName, BeanDefinition bd, Scope scope) {
        // 创建 unscoped Provider
        Provider<Object> unscopedProvider = () -> {
            try {
                return createBean(beanName, bd);
            } catch (Exception e) {
                throw new BeanCreationException(beanName, "Failed to create bean in scope", e);
            }
        };
        
        // 使用 Scope 包装 Provider
        Provider<Object> scopedProvider = scope.scope(beanName, unscopedProvider);
        return scopedProvider.get();
    }
    
    /**
     * 检查 BeanDefinition 是否有自定义 Scope 注解
     */
    private Scope getCustomScope(BeanDefinition bd) {
        if (bd.getBeanClass() == null) {
            return null;
        }
        
        // 检查类级别的 Scope 注解
        for (Annotation annotation : bd.getBeanClass().getAnnotations()) {
            Scope scope = scopeMap.get(annotation.annotationType());
            if (scope != null) {
                return scope;
            }
        }
        
        // 检查 Scope 字符串值（如 "request", "session"）
        String scopeValue = bd.getScope();
        if ("request".equals(scopeValue)) {
            return getOrCreateRequestScope();
        } else if ("session".equals(scopeValue)) {
            return getOrCreateSessionScope();
        }
        
        return null;
    }
    
    /**
     * 获取或创建 RequestScope
     */
    private Scope getOrCreateRequestScope() {
        return scopeMap.computeIfAbsent(
            com.dtc.framework.beans.annotation.RequestScope.class,
            k -> new com.dtc.framework.beans.scope.RequestScope()
        );
    }
    
    /**
     * 获取或创建 SessionScope
     */
    private Scope getOrCreateSessionScope() {
        return scopeMap.computeIfAbsent(
            com.dtc.framework.beans.annotation.SessionScope.class,
            k -> new com.dtc.framework.beans.scope.SessionScope()
        );
    }

    private Object createBeanInstance(BeanDefinition bd) throws Exception {
        // 0. 检查是否是 FactoryBean
        if (bd.getBeanClass() != null && 
            com.dtc.framework.beans.factory.FactoryBean.class.isAssignableFrom(bd.getBeanClass())) {
            return createFactoryBean(bd);
        }
        
        // 1. 工厂方法创建 (Support @Bean)
        if (bd.getFactoryMethodName() != null) {
            return createBeanUsingFactoryMethod(bd);
        }

        Class<?> beanClass = bd.getBeanClass();
        if (beanClass == null) {
             throw new BeanCreationException(bd.getBeanClassName(), "Bean class is null");
        }
        
        // 检查是否有 Provider 实例
        String providerName = beanClass.getName() + ".provider";
        if (singletonObjects.containsKey(providerName)) {
            jakarta.inject.Provider<?> provider = (jakarta.inject.Provider<?>) singletonObjects.get(providerName);
            return provider.get();
        }
        
        // 检查是否有 Provider 类型的 BeanDefinition
        BeanDefinition providerBd = beanDefinitionMap.get(beanClass.getName() + "_provider");
        if (providerBd != null && jakarta.inject.Provider.class.isAssignableFrom(providerBd.getBeanClass())) {
            Object providerBean = getBean(beanClass.getName() + "_provider");
            if (providerBean instanceof jakarta.inject.Provider) {
                return ((jakarta.inject.Provider<?>) providerBean).get();
            }
        }
        
        // 尝试使用 ByteBuddy 高性能实例化（优先使用缓存）
        BeanInstantiator instantiator = accessorGenerator.getInstantiator(beanClass);
        if (instantiator != null) {
            if (log.isTraceEnabled()) {
                log.trace("Using ByteBuddy instantiator for class {}", beanClass.getSimpleName());
            }
            return instantiator.newInstance();
        }

        // 2. 构造器创建（使用缓存优化）
        Constructor<?> constructor = getCachedConstructor(beanClass);
        if (constructor != null) {
            return createInstanceWithConstructor(beanClass, constructor);
        }
        
        // fallback to no-arg
        try {
            return ReflectionUtils.newInstance(beanClass);
        } catch (Exception e) {
            // 如果没有无参构造函数，且没有@Inject标注的构造函数，且只有一个构造函数，尝试自动注入
            Constructor<?>[] constructors = beanClass.getDeclaredConstructors();
            if (constructors.length == 1) {
                Constructor<?> c = constructors[0];
                // 缓存构造器
                constructorCache.put(beanClass, c);
                return createInstanceWithConstructor(beanClass, c);
            }
            throw new BeanCreationException(beanClass.getName(), "Failed to create bean instance", e);
        }
    }
    
    /**
     * 创建 FactoryBean 实例
     */
    private Object createFactoryBean(BeanDefinition bd) throws Exception {
        Class<?> factoryBeanClass = bd.getBeanClass();
        Object factoryBean = ReflectionUtils.newInstance(factoryBeanClass);
        
        // 注入 FactoryBean 的依赖
        populateBean(bd.getBeanClassName(), bd, factoryBean);
        
        // 初始化 FactoryBean
        initializeBean(bd.getBeanClassName(), factoryBean, bd);
        
        // 获取 FactoryBean 创建的对象
        @SuppressWarnings("unchecked")
        com.dtc.framework.beans.factory.FactoryBean<Object> fb = 
            (com.dtc.framework.beans.factory.FactoryBean<Object>) factoryBean;
        
        Object object = fb.getObject();
        
        // 如果是单例，缓存 FactoryBean 本身（用于后续调用 getObject()）
        if (bd.isSingleton() && fb.isSingleton()) {
            String factoryBeanName = bd.getBeanClassName() + ".factory";
            singletonObjects.put(factoryBeanName, factoryBean);
        }
        
        return object;
    }
    
    /**
     * 获取缓存的构造器（性能优化）
     */
    private Constructor<?> getCachedConstructor(Class<?> beanClass) {
        return constructorCache.computeIfAbsent(beanClass, clazz -> {
            // 优先查找 @Inject 构造器
            for (Constructor<?> c : clazz.getDeclaredConstructors()) {
                if (c.isAnnotationPresent(Inject.class)) {
                    return c;
                }
            }
            return null; // 没有找到，返回 null
        });
    }
    
    /**
     * 使用构造器创建实例（统一处理）
     */
    private Object createInstanceWithConstructor(Class<?> unused, Constructor<?> constructor) throws Exception {
        Class<?>[] paramTypes = constructor.getParameterTypes();
        java.lang.reflect.Type[] genericTypes = constructor.getGenericParameterTypes();
        Annotation[][] parameterAnnotations = constructor.getParameterAnnotations();
        Object[] args = new Object[paramTypes.length];
        
        for (int i = 0; i < paramTypes.length; i++) {
            // 先检查 resolvableDependencies（如 ApplicationContext）
            args[i] = resolveDependency(paramTypes[i], genericTypes[i], 
                parameterAnnotations.length > i ? parameterAnnotations[i] : new Annotation[0]);
        }
        
        return ReflectionUtils.newInstance(constructor, args);
    }

    private Object createBeanUsingFactoryMethod(BeanDefinition bd) throws Exception {
        String factoryBeanName = bd.getFactoryBeanName();
        Object factoryBean = getBean(factoryBeanName);
        
        String factoryMethodName = bd.getFactoryMethodName();
        String cacheKey = factoryBeanName + "#" + factoryMethodName;
        
        // 使用缓存优化工厂方法查找
        Method factoryMethod = factoryMethodCache.computeIfAbsent(cacheKey, key -> {
            // 查找工厂方法
            for (java.lang.reflect.Method method : factoryBean.getClass().getDeclaredMethods()) {
                if (method.getName().equals(factoryMethodName)) {
                    return method;
                }
            }
            return null;
        });
        
        if (factoryMethod == null) {
            throw new BeanCreationException(bd.getBeanClassName(), 
                "Factory method '" + factoryMethodName + "' not found in bean '" + factoryBeanName + "'");
        }
        
        // 准备参数
        Class<?>[] paramTypes = factoryMethod.getParameterTypes();
        Object[] args = new Object[paramTypes.length];
        for (int i = 0; i < paramTypes.length; i++) {
            args[i] = getBean(paramTypes[i]);
        }
        
        // 调用工厂方法
        try {
            return ReflectionUtils.invokeMethod(factoryBean, factoryMethod, args);
        } catch (Throwable e) {
            throw new BeanCreationException(bd.getBeanClassName(), "Failed to invoke factory method", e);
        }
    }

    private void populateBean(String beanName, BeanDefinition bd, Object instance) throws Exception {
        Class<?> beanClass = bd.getBeanClass();
        if (beanClass == null) {
            if (log.isTraceEnabled()) {
                log.trace("Skipping population for bean '{}' - bean class is null", beanName);
            }
            return;
        }

        // 获取或计算注入点（缓存优化）
        List<InjectionPoint> injectionPoints = injectionMetadataCache.computeIfAbsent(beanClass, this::findInjectionPoints);

        // 执行注入
        for (InjectionPoint point : injectionPoints) {
            Object value = resolveDependency(point);
            if (value != null) {
                point.accessor.set(instance, value);
            }
        }
    }
    
    public void addEmbeddedValueResolver(StringValueResolver resolver) {
        this.embeddedValueResolvers.add(resolver);
    }

    public String resolveEmbeddedValue(String value) {
        String result = value;
        for (StringValueResolver resolver : this.embeddedValueResolvers) {
            result = resolver.resolveStringValue(result);
        }
        return result;
    }
    
    /**
     * 解析 DSL 表达式
     * 
     * @param expressionString DSL 表达式字符串（#{...} 格式）
     * @param targetType 目标类型
     * @return 解析后的值
     * @throws BeanCreationException 如果解析失败
     */
    private Object resolveDslExpression(String expressionString, Class<?> targetType) throws BeanCreationException {
        try {
            // 提取 DSL 表达式内容（移除 #{ 和 }）
            String dslContent = expressionString.trim();
            if (dslContent.startsWith("#{") && dslContent.endsWith("}")) {
                dslContent = dslContent.substring(2, dslContent.length() - 1).trim();
            }
            
            // 使用 DSL 表达式解析器
            com.dtc.framework.beans.core.expression.ExpressionParser parser = 
                new com.dtc.framework.beans.core.expression.support.SimpleExpressionParser();
            
            com.dtc.framework.beans.core.expression.Expression expression = 
                parser.parseExpression(dslContent);
            
            // 创建评估上下文
            com.dtc.framework.beans.core.expression.EvaluationContext context = 
                createEvaluationContext();
            
            // 评估表达式
            Object value = expression.getValue(context);
            
            // 类型转换
            return convertIfNecessary(value, targetType);
            
        } catch (com.dtc.framework.beans.core.expression.ExpressionParser.ParseException e) {
            throw new BeanCreationException(null, "Failed to parse DSL expression: " + expressionString, e);
        } catch (com.dtc.framework.beans.core.expression.Expression.EvaluationException e) {
            throw new BeanCreationException(null, "Failed to evaluate DSL expression: " + expressionString, e);
        } catch (Exception e) {
            throw new BeanCreationException(null, "Failed to resolve DSL expression: " + expressionString, e);
        }
    }
    
    /**
     * 创建评估上下文
     */
    private com.dtc.framework.beans.core.expression.EvaluationContext createEvaluationContext() {
        // 使用 DSL 模块的 SimpleEvaluationContext（如果可用）
        try {
            // 尝试使用 DSL 模块的 SimpleEvaluationContext
            Class<?> contextClass = Class.forName(
                "com.dtc.framework.expression.dsl.support.SimpleEvaluationContext"
            );
            com.dtc.framework.beans.core.expression.EvaluationContext context = 
                (com.dtc.framework.beans.core.expression.EvaluationContext) 
                contextClass.getDeclaredConstructor().newInstance();
            
            // 设置 BeanFactory 引用（用于 @beanName 查找）
            context.setVariable("beanFactory", this);
            
            // 设置配置属性解析器（用于 GetProperty 函数）
            try {
                java.lang.reflect.Method setResolverMethod = contextClass.getMethod("setStringValueResolver", Object.class);
                // 创建 StringValueResolver 包装器
                Object resolver = new StringValueResolver() {
                    @Override
                    public String resolveStringValue(String strVal) {
                        return DefaultListableBeanFactory.this.resolveEmbeddedValue(strVal);
                    }
                };
                setResolverMethod.invoke(context, resolver);
            } catch (Exception e) {
                // 如果方法不存在或调用失败，忽略（向后兼容）
                if (log.isDebugEnabled()) {
                    log.debug("Failed to set StringValueResolver in evaluation context", e);
                }
            }
            
            return context;
        } catch (Exception e) {
            // DSL 模块未加载，使用反射创建简单的上下文
            // 这里创建一个简单的实现
            return new com.dtc.framework.beans.core.expression.EvaluationContext() {
                private final java.util.Map<String, Object> variables = new java.util.HashMap<>();
                private TypedValue rootObject = new TypedValue(null);
                
                @Override
                public TypedValue getRootObject() {
                    return rootObject;
                }
                
                @Override
                public void setRootObject(Object rootObject) {
                    this.rootObject = new TypedValue(rootObject);
                }
                
                @Override
                public java.util.List<PropertyAccessor> getPropertyAccessors() {
                    return java.util.Collections.emptyList();
                }
                
                @Override
                public void setVariable(String name, Object value) {
                    variables.put(name, value);
                }
                
                @Override
                public Object lookupVariable(String name) {
                    // 支持 @beanName 格式的 Bean 查找
                    if (name.startsWith("@")) {
                        String beanName = name.substring(1);
                        try {
                            return DefaultListableBeanFactory.this.getBean(beanName);
                        } catch (BeansException e) {
                            return null;
                        }
                    }
                    return variables.get(name);
                }
            };
        }
    }
    
    /**
     * 解析依赖（重载方法，接受 Class 类型）
     */
    private Object resolveDependency(Class<?> type, java.lang.reflect.Type genericType, Annotation[] annotations) {
        // 0. Check resolvable dependencies（如 ApplicationContext）
        for (Map.Entry<Class<?>, Object> entry : resolvableDependencies.entrySet()) {
            if (type.isAssignableFrom(entry.getKey())) {
                return entry.getValue();
            }
        }
        
        // 0.1 Handle BeanFactory self-injection
        if (BeanFactory.class.isAssignableFrom(type)) {
            return this;
        }
        
        // 0.2 Handle Optional<T>
        if (type == java.util.Optional.class) {
            if (genericType instanceof java.lang.reflect.ParameterizedType) {
                java.lang.reflect.Type actualType = ((java.lang.reflect.ParameterizedType) genericType).getActualTypeArguments()[0];
                if (actualType instanceof Class) {
                    Class<?> dependencyType = (Class<?>) actualType;
                    try {
                        Object bean = getBean(dependencyType);
                        return java.util.Optional.of(bean);
                    } catch (BeansException e) {
                        // Bean 不存在，返回 Optional.empty()
                        return java.util.Optional.empty();
                    }
                }
            }
            return java.util.Optional.empty();
        }
        
        // 0.3 Handle List<T> (Multibinding support)
        if (List.class.isAssignableFrom(type)) {
            if (genericType instanceof java.lang.reflect.ParameterizedType) {
                java.lang.reflect.Type actualType = ((java.lang.reflect.ParameterizedType) genericType).getActualTypeArguments()[0];
                if (actualType instanceof Class) {
                    Class<?> elementType = (Class<?>) actualType;
                    Map<String, ?> beansOfType = getBeansOfType(elementType);
                    return new ArrayList<>(beansOfType.values());
                }
            }
            // 如果没有泛型类型信息，返回空列表
            return new ArrayList<>();
        }
        
        // 0.4 Handle Map<String, T> (Multibinding support)
        if (Map.class.isAssignableFrom(type)) {
            if (genericType instanceof java.lang.reflect.ParameterizedType) {
                java.lang.reflect.ParameterizedType paramType = (java.lang.reflect.ParameterizedType) genericType;
                java.lang.reflect.Type[] actualTypes = paramType.getActualTypeArguments();
                if (actualTypes.length == 2 && actualTypes[0] == String.class && actualTypes[1] instanceof Class) {
                    Class<?> valueType = (Class<?>) actualTypes[1];
                    Map<String, ?> beansOfType = getBeansOfType(valueType);
                    return new HashMap<>(beansOfType);
                }
            }
            // 如果没有泛型类型信息，返回空 Map
            return new HashMap<>();
        }
        
        // 0.5 Handle Set/Collection (Multibinding support) - 需要泛型类型信息
        if (Set.class.isAssignableFrom(type) || Collection.class.isAssignableFrom(type)) {
            if (genericType instanceof java.lang.reflect.ParameterizedType) {
                java.lang.reflect.Type actualType = ((java.lang.reflect.ParameterizedType) genericType).getActualTypeArguments()[0];
                if (actualType instanceof Class) {
                    Class<?> elementType = (Class<?>) actualType;
                    Map<String, ?> beansOfType = getBeansOfType(elementType);
                    if (Set.class.isAssignableFrom(type)) {
                        return new LinkedHashSet<>(beansOfType.values());
                    } else {
                        return new ArrayList<>(beansOfType.values());
                    }
                }
            }
            // 如果没有泛型类型信息，返回空集合
            return Set.class.isAssignableFrom(type) ? new LinkedHashSet<>() : new ArrayList<>();
        }
        
        // 检查是否有 @Nullable 注解（支持可选注入）
        boolean isNullable = false;
        if (annotations != null) {
            for (Annotation ann : annotations) {
                if (ann.annotationType().getSimpleName().equals("Nullable")) {
                    isNullable = true;
                    break;
                }
            }
        }
        
        // 如果不在 resolvableDependencies 中，使用 getBean 查找
        try {
            return getBean(type);
        } catch (BeansException e) {
            // 如果标记为 @Nullable，允许返回 null（可选注入）
            if (isNullable) {
                return null;
            }
            throw e;
        }
    }
    
    private Object resolveDependency(InjectionPoint point) {
        // 0. Check resolvable dependencies
        for (Map.Entry<Class<?>, Object> entry : resolvableDependencies.entrySet()) {
            if (point.type.isAssignableFrom(entry.getKey())) {
                return entry.getValue();
            }
        }
        
        // 0.1 Handle BeanFactory self-injection
        if (BeanFactory.class.isAssignableFrom(point.type)) {
            return this;
        }

        // 1. Handle Provider
        if (Provider.class.isAssignableFrom(point.type)) {
            Type genericType = point.genericType;
            if (genericType instanceof java.lang.reflect.ParameterizedType) {
                Type actualType = ((java.lang.reflect.ParameterizedType) genericType).getActualTypeArguments()[0];
                if (actualType instanceof Class) {
                    Class<?> dependencyType = (Class<?>) actualType;
                    return (Provider<Object>) () -> getBean(dependencyType);
                }
            }
            return null; 
        }
        
        // 2. Handle @Value
        for (Annotation ann : point.annotations) {
            if (ann instanceof Value) {
                String value = ((Value) ann).value();
                
                // 检查是否是 DSL 表达式（#{...} 格式）
                if (value != null && value.trim().startsWith("#{") && value.trim().endsWith("}")) {
                    // DSL 表达式：使用 DSL 解析器
                    try {
                        return resolveDslExpression(value, point.type);
                    } catch (Exception e) {
                        // DSL 解析失败，记录警告并回退到属性占位符解析
                        if (log.isDebugEnabled()) {
                            log.debug("Failed to parse DSL expression: {}, falling back to property placeholder", value, e);
                        }
                        // 回退到属性占位符解析
                        value = resolveEmbeddedValue(value);
                        return convertIfNecessary(value, point.type);
                    }
                } else {
                    // 属性占位符（${...} 格式）或其他格式
                    value = resolveEmbeddedValue(value);
                    return convertIfNecessary(value, point.type);
                }
            }
        }
        
        // 3. Handle Optional<T>
        if (point.type == java.util.Optional.class) {
            Type genericType = point.genericType;
            if (genericType instanceof java.lang.reflect.ParameterizedType) {
                Type actualType = ((java.lang.reflect.ParameterizedType) genericType).getActualTypeArguments()[0];
                if (actualType instanceof Class) {
                    Class<?> dependencyType = (Class<?>) actualType;
                    try {
                        Object bean = getBean(dependencyType);
                        return java.util.Optional.of(bean);
                    } catch (BeansException e) {
                        // Bean 不存在，返回 Optional.empty()
                        return java.util.Optional.empty();
                    }
                }
            }
            return java.util.Optional.empty();
        }
        
        // 4. Handle List<T> (Multibinding support)
        if (List.class.isAssignableFrom(point.type)) {
            Type genericType = point.genericType;
            if (genericType instanceof java.lang.reflect.ParameterizedType) {
                Type actualType = ((java.lang.reflect.ParameterizedType) genericType).getActualTypeArguments()[0];
                if (actualType instanceof Class) {
                    Class<?> elementType = (Class<?>) actualType;
                    Map<String, ?> beansOfType = getBeansOfType(elementType);
                    return new ArrayList<>(beansOfType.values());
                }
            }
            return new ArrayList<>();
        }
        
        // 5. Handle Map<String, T> (Multibinding support)
        if (Map.class.isAssignableFrom(point.type)) {
            Type genericType = point.genericType;
            if (genericType instanceof java.lang.reflect.ParameterizedType) {
                java.lang.reflect.ParameterizedType paramType = (java.lang.reflect.ParameterizedType) genericType;
                Type[] actualTypes = paramType.getActualTypeArguments();
                if (actualTypes.length == 2 && actualTypes[0] == String.class && actualTypes[1] instanceof Class) {
                    Class<?> valueType = (Class<?>) actualTypes[1];
                    Map<String, ?> beansOfType = getBeansOfType(valueType);
                    return new HashMap<>(beansOfType);
                }
            }
            return new HashMap<>();
        }
        
        // 6. Handle Set/Collection (Multibinding support)
        if (Set.class.isAssignableFrom(point.type) || Collection.class.isAssignableFrom(point.type)) {
            Type genericType = point.genericType;
            if (genericType instanceof java.lang.reflect.ParameterizedType) {
                Type actualType = ((java.lang.reflect.ParameterizedType) genericType).getActualTypeArguments()[0];
                if (actualType instanceof Class) {
                    Class<?> elementType = (Class<?>) actualType;
                    Map<String, ?> beansOfType = getBeansOfType(elementType);
                    if (Set.class.isAssignableFrom(point.type)) {
                        return new LinkedHashSet<>(beansOfType.values());
                    } else {
                        return new ArrayList<>(beansOfType.values());
                    }
                }
            }
            return Set.class.isAssignableFrom(point.type) ? new LinkedHashSet<>() : new ArrayList<>();
        }
        
        // 4. Handle @Named (explicit name)
        for (Annotation ann : point.annotations) {
            if (ann instanceof Named) {
                String name = ((Named) ann).value();
                return getBean(name, point.type);
            }
        }
        
        // 5. Handle single bean injection with uniqueness check
        return resolveSingleBean(point);
    }
    
    /**
     * 解析单个 Bean 注入，支持唯一性检查
     * 
     * 规则：
     * 1. 如果只有一个匹配的 Bean，直接返回
     * 2. 如果有多个匹配的 Bean：
     *    - 优先使用 @Primary 标记的 Bean
     *    - 如果有 @Named/@Qualifier，使用限定符匹配
     *    - 否则抛出异常，要求使用限定符
     */
    private Object resolveSingleBean(InjectionPoint point) {
        Class<?> dependencyType = point.type;
        
        // 查找所有匹配的 Bean
        List<String> candidates = new ArrayList<>();
        for (Map.Entry<String, BeanDefinition> entry : beanDefinitionMap.entrySet()) {
            BeanDefinition bd = entry.getValue();
            if (bd.getBeanClass() != null && dependencyType.isAssignableFrom(bd.getBeanClass())) {
                candidates.add(entry.getKey());
            }
        }
        
        // 也在单例池中查找（处理手动注册的单例）
        for (Map.Entry<String, Object> entry : singletonObjects.entrySet()) {
            if (dependencyType.isInstance(entry.getValue()) && !candidates.contains(entry.getKey())) {
                candidates.add(entry.getKey());
            }
        }
        
        if (candidates.isEmpty()) {
            // 如果字段标记为 @Nullable，允许返回 null（可选注入）
            if (point.nullable) {
                return null;
            }
            throw new BeansException("No bean found of type " + dependencyType.getName());
        }
        
        if (candidates.size() == 1) {
            // 唯一匹配，直接返回
            return getBean(candidates.get(0), dependencyType);
        }
        
        // 多个匹配，需要唯一性检查
        // 1. 检查是否有 @Primary
        List<String> primaryCandidates = new ArrayList<>();
        for (String candidate : candidates) {
            BeanDefinition bd = beanDefinitionMap.get(candidate);
            if (bd != null && bd.isPrimary()) {
                primaryCandidates.add(candidate);
            }
        }
        
        if (primaryCandidates.size() == 1) {
            return getBean(primaryCandidates.get(0), dependencyType);
        }
        
        if (primaryCandidates.size() > 1) {
            throw new BeansException("Multiple primary beans found of type " + dependencyType.getName() + ": " + primaryCandidates);
        }
        
        // 2. 检查是否有 @Named/@Qualifier
        String namedValue = null;
        for (Annotation ann : point.annotations) {
            if (ann instanceof Named) {
                namedValue = ((Named) ann).value();
                break;
            }
            // TODO: 支持其他 Qualifier 注解
        }
        
        if (namedValue != null) {
            if (candidates.contains(namedValue)) {
                return getBean(namedValue, dependencyType);
            }
            throw new BeansException("No bean named '" + namedValue + "' found of type " + dependencyType.getName());
        }
        
        // 3. 无法唯一定位，抛出异常
        throw new BeansException("Multiple beans found of type " + dependencyType.getName() + ": " + candidates + 
            ". Use @Named, @Qualifier, or @Primary to specify which bean to inject.");
    }
    
    private Object convertIfNecessary(Object value, Class<?> targetType) {
        if (targetType.isInstance(value)) return value;
        if (value instanceof String) {
            String strVal = (String) value;
            if (targetType == int.class || targetType == Integer.class) return Integer.parseInt(strVal);
            if (targetType == long.class || targetType == Long.class) return Long.parseLong(strVal);
            if (targetType == boolean.class || targetType == Boolean.class) return Boolean.parseBoolean(strVal);
            if (targetType == double.class || targetType == Double.class) return Double.parseDouble(strVal);
        }
        return value;
    }

    private List<InjectionPoint> findInjectionPoints(Class<?> clazz) {
        List<InjectionPoint> points = new ArrayList<>();
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                boolean isInjectionPoint = false;
                if (field.isAnnotationPresent(Inject.class)) {
                    isInjectionPoint = true;
                } else if (field.isAnnotationPresent(Value.class)) {
                    isInjectionPoint = true;
                }
                
                if (isInjectionPoint) {
                    FieldAccessor accessor = accessorGenerator.getFieldAccessor(field);
                    // 检查字段是否有 @Nullable 注解（支持可选注入）
                    boolean isNullable = false;
                    for (Annotation ann : field.getAnnotations()) {
                        if (ann.annotationType().getSimpleName().equals("Nullable")) {
                            isNullable = true;
                            break;
                        }
                    }
                    points.add(new InjectionPoint(accessor, field.getType(), field.getGenericType(), field.getAnnotations(), isNullable));
                }
            }
            current = current.getSuperclass();
        }
        return points;
    }

    private static class InjectionPoint {
        final FieldAccessor accessor;
        final Class<?> type;
        final Type genericType;
        final Annotation[] annotations;
        final boolean nullable;

        InjectionPoint(FieldAccessor accessor, Class<?> type, Type genericType, Annotation[] annotations, boolean nullable) {
            this.accessor = accessor;
            this.type = type;
            this.genericType = genericType;
            this.annotations = annotations;
            this.nullable = nullable;
        }
    }

    private Object initializeBean(String beanName, Object bean, BeanDefinition bd) {
        Object wrappedBean = bean;
        
        // 1. PostProcessBeforeInitialization
        for (BeanPostProcessor processor : beanPostProcessors) {
            wrappedBean = processor.postProcessBeforeInitialization(wrappedBean, beanName);
            if (wrappedBean == null) return null;
        }

        // 2. init-method
        try {
            invokeInitMethods(beanName, wrappedBean, bd);
        } catch (Exception e) {
            throw new BeanCreationException(beanName, "Invocation of init method failed", e);
        }

        // 3. PostProcessAfterInitialization (AOP 代理通常在这里生成)
        for (BeanPostProcessor processor : beanPostProcessors) {
            wrappedBean = processor.postProcessAfterInitialization(wrappedBean, beanName);
            if (wrappedBean == null) return null;
        }
        
        return wrappedBean;
    }

    private void invokeInitMethods(String unused, Object bean, BeanDefinition bd) throws Exception {
        // 1. 调用 @PostConstruct 方法
        Class<?> clazz = bean.getClass();
        while (clazz != null && clazz != Object.class) {
            for (Method method : clazz.getDeclaredMethods()) {
                if (method.isAnnotationPresent(PostConstruct.class)) {
                    try {
                        ReflectionUtils.invokeMethod(bean, method);
                    } catch (Throwable e) {
                        throw new Exception("Failed to invoke @PostConstruct method", e);
                    }
                }
            }
            clazz = clazz.getSuperclass();
        }
        
        // 2. 调用 init-method
        if (bd.getInitMethodName() != null && !bd.getInitMethodName().isEmpty()) {
            Method initMethod = bean.getClass().getMethod(bd.getInitMethodName());
            try {
                ReflectionUtils.invokeMethod(bean, initMethod);
            } catch (Throwable e) {
                throw new Exception("Failed to invoke init-method", e);
            }
        }
    }
    
    public void invokeDestroyMethods(String beanName, Object bean, BeanDefinition bd) throws Exception {
        try {
            // 1. 调用 @PreDestroy 方法
            Class<?> clazz = bean.getClass();
            while (clazz != null && clazz != Object.class) {
                for (Method method : clazz.getDeclaredMethods()) {
                    if (method.isAnnotationPresent(PreDestroy.class)) {
                        try {
                            ReflectionUtils.invokeMethod(bean, method);
                        } catch (Throwable e) {
                            log.warn("Error invoking @PreDestroy method for bean '{}'", beanName, e);
                        }
                    }
                }
                clazz = clazz.getSuperclass();
            }
            
            // 2. 调用 destroy-method
            if (bd.getDestroyMethodName() != null && !bd.getDestroyMethodName().isEmpty()) {
                bean.getClass().getMethod(bd.getDestroyMethodName()).invoke(bean);
            }
        } catch (Exception e) {
            log.warn("Error invoking destroy methods for bean '{}'", beanName, e);
        }
    }
    
    public void preInstantiateSingletons() {
        List<String> beanNames = new ArrayList<>(beanDefinitionMap.keySet());
        for (String beanName : beanNames) {
            BeanDefinition bd = beanDefinitionMap.get(beanName);
            if (bd.isSingleton() && !bd.isLazyInit()) { 
                getBean(beanName);
            }
        }
    }
    
    public String[] getBeanDefinitionNames() {
        return beanDefinitionMap.keySet().toArray(new String[0]);
    }

    @Override
    public int getBeanDefinitionCount() {
        return beanDefinitionMap.size();
    }

    @Override
    public <T> Map<String, T> getBeansOfType(Class<T> type) throws BeansException {
        Map<String, T> beans = new HashMap<>();
        for (String beanName : beanDefinitionMap.keySet()) {
            try {
                if (isTypeMatch(beanName, type)) {
                    beans.put(beanName, getBean(beanName, type));
                }
            } catch (Exception e) {
                // ignore
            }
        }
        return beans;
    }

    @Override
    public <T> String[] getBeanNamesForType(Class<T> type) {
        return getBeanNamesForType(type, true, true);
    }

    @Override
    public <T> String[] getBeanNamesForType(Class<T> type, boolean includeNonSingletons, boolean allowEagerInit) {
        List<String> names = new ArrayList<>();
        for (Map.Entry<String, BeanDefinition> entry : beanDefinitionMap.entrySet()) {
            String beanName = entry.getKey();
            BeanDefinition bd = entry.getValue();
            
            // 检查类型匹配
            if (type.isAssignableFrom(bd.getBeanClass())) {
                // 检查是否包含非单例
                if (includeNonSingletons || bd.isSingleton()) {
                    names.add(beanName);
                }
            }
        }
        return names.toArray(new String[0]);
    }

    private boolean isTypeMatch(String name, Class<?> typeToMatch) {
        if (singletonObjects.containsKey(name)) {
            Object bean = singletonObjects.get(name);
            return typeToMatch.isInstance(bean);
        }
        BeanDefinition bd = beanDefinitionMap.get(name);
        if (bd != null && bd.getBeanClass() != null) {
            return typeToMatch.isAssignableFrom(bd.getBeanClass());
        }
        return false;
    }

    @Override
    public BeanDefinition getBeanDefinition(String beanName) {
        return beanDefinitionMap.get(beanName);
    }
    
    @Override
    public boolean containsBeanDefinition(String beanName) {
        return beanDefinitionMap.containsKey(beanName);
    }
    
    
    /**
     * 手动注册单例 Bean
     * 使用细粒度锁优化并发性能
     */
    public void registerSingleton(String beanName, Object singletonObject) {
        // 使用细粒度锁
        synchronized (getSingletonLock(beanName)) {
            // 添加到一级缓存
            this.singletonObjects.put(beanName, singletonObject);
            // 清理其他缓存
            this.beanDefinitionMap.remove(beanName); // 手动注册的单例不需要定义
            this.earlySingletonObjects.remove(beanName);
            this.singletonFactories.remove(beanName);
            // 清理锁对象
            singletonLocks.remove(beanName);
        }
    }

    public Object autowireBean(Object existingBean) {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(existingBean.getClass());
        String beanName = existingBean.getClass().getName();
        try {
            populateBean(beanName, bd, existingBean);
            return initializeBean(beanName, existingBean, bd);
        } catch (Exception e) {
            throw new BeanCreationException(beanName, "Autowire failed", e);
        }
    }

    @FunctionalInterface
    public interface ObjectFactory<T> {
        T getObject();
    }
    
    /**
     * Bean 创建指标
     * 用于监控和性能分析
     */
    public static class BeanCreationMetrics {
        private volatile long creationCount = 0;
        private volatile long totalCreationTime = 0;
        private volatile long maxCreationTime = 0;
        private volatile long cacheHitCount = 0;
        private volatile long failureCount = 0;
        
        void recordCreation(long duration) {
            creationCount++;
            totalCreationTime += duration;
            if (duration > maxCreationTime) {
                maxCreationTime = duration;
            }
        }
        
        void recordCacheHit() {
            cacheHitCount++;
        }
        
        void recordCreationFailure() {
            failureCount++;
        }
        
        long getCreationCount() {
            return creationCount;
        }
        
        double getAverageCreationTime() {
            return creationCount > 0 ? (double) totalCreationTime / creationCount : 0;
        }
        
        long getMaxCreationTime() {
            return maxCreationTime;
        }
        
        long getCacheHitCount() {
            return cacheHitCount;
        }
        
        long getFailureCount() {
            return failureCount;
        }
    }
    
    /**
     * 获取 Bean 创建指标（用于监控）
     */
    public BeanCreationMetrics getBeanMetrics(String beanName) {
        return beanMetrics.get(beanName);
    }
    
    /**
     * 获取所有 Bean 的创建指标（用于性能分析）
     */
    public Map<String, BeanCreationMetrics> getAllBeanMetrics() {
        return Collections.unmodifiableMap(new HashMap<>(beanMetrics));
    }
    
    /**
     * 打印 Bean 创建统计信息（用于调试）
     */
    public void printBeanCreationStatistics() {
        if (log.isInfoEnabled()) {
            log.info("=== Bean Creation Statistics ===");
            for (Map.Entry<String, BeanCreationMetrics> entry : beanMetrics.entrySet()) {
                BeanCreationMetrics metrics = entry.getValue();
                log.info("Bean '{}': creations={}, avgTime={}ms, maxTime={}ms, cacheHits={}, failures={}",
                    entry.getKey(),
                    metrics.getCreationCount(),
                    String.format("%.2f", metrics.getAverageCreationTime()),
                    metrics.getMaxCreationTime(),
                    metrics.getCacheHitCount(),
                    metrics.getFailureCount());
            }
        }
    }
}
