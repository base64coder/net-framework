package com.dtc.framework.context;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.dtc.framework.context.annotation.ImportSelector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.context.ComponentScan;
import com.dtc.framework.beans.annotation.Bean;
import com.dtc.framework.beans.annotation.Configuration;
import com.dtc.framework.beans.annotation.Scope;
import com.dtc.framework.beans.env.Environment;
import com.dtc.framework.beans.exception.BeansException;
import com.dtc.framework.beans.factory.BeanFactory;
import com.dtc.framework.beans.factory.BeanPostProcessor;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.config.BeanFactoryPostProcessor;
import com.dtc.framework.beans.factory.config.ConfigurationPropertiesBindingPostProcessor;
import com.dtc.framework.beans.factory.support.ConfigurableListableBeanFactory;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import com.dtc.framework.beans.module.Module;
import com.dtc.framework.beans.module.support.DefaultBinder;
import com.dtc.framework.context.annotation.AnnotatedBeanDefinitionReader;
import com.dtc.framework.context.annotation.ClassPathBeanDefinitionScanner;
import com.dtc.framework.context.annotation.ConditionEvaluator;
import com.dtc.framework.context.env.StandardEnvironment;
import com.dtc.framework.context.event.ApplicationListener;
import com.dtc.framework.context.event.ContextClosedEvent;
import com.dtc.framework.context.event.ContextRefreshedEvent;
import com.dtc.framework.context.event.SimpleEventMulticaster;

/**
 * 注解驱动的应用上下文
 * 支撑特性 4(自动扫描), 5(配置类)
 */
public class AnnotationConfigApplicationContext implements ConfigurableApplicationContext {
    private static final Logger log = LoggerFactory.getLogger(AnnotationConfigApplicationContext.class);
    private final DefaultListableBeanFactory beanFactory;
    private String[] basePackages;
    private final Set<Module> modules = new HashSet<>();
    private final StandardEnvironment environment;
    private final SimpleEventMulticaster eventMulticaster = new SimpleEventMulticaster();
    
    // 新增：使用新组件实现职责分离
    private final AnnotatedBeanDefinitionReader reader;
    private final ClassPathBeanDefinitionScanner scanner;

    public AnnotationConfigApplicationContext() {
        this.environment = new StandardEnvironment();
        this.beanFactory = new DefaultListableBeanFactory();
        this.beanFactory.addEmbeddedValueResolver(environment::resolvePlaceholders);
        this.beanFactory.registerResolvableDependency(ApplicationContext.class, this);
        this.basePackages = new String[0];
        
        // 初始化新组件
        this.reader = new AnnotatedBeanDefinitionReader(beanFactory, environment);
        this.scanner = new ClassPathBeanDefinitionScanner(beanFactory, environment);
        
        // 注册 Web Scope
        registerWebScopes();
    }
    
    /**
     * 注册 Web Scope（Request 和 Session）
     */
    private void registerWebScopes() {
        DefaultListableBeanFactory factory = (DefaultListableBeanFactory) beanFactory;
        factory.registerScope(
            com.dtc.framework.beans.annotation.RequestScope.class,
            new com.dtc.framework.beans.scope.RequestScope()
        );
        factory.registerScope(
            com.dtc.framework.beans.annotation.SessionScope.class,
            new com.dtc.framework.beans.scope.SessionScope()
        );
    }

    public AnnotationConfigApplicationContext(String... basePackages) {
        this();
        this.basePackages = basePackages; // Reassign
        refresh(); // Refresh automatically
    }

    public AnnotationConfigApplicationContext(Module... modules) {
        this();
        // this.basePackages already set
        for (Module m : modules) {
            this.modules.add(m);
        }
        refresh();
    }
    
    public Environment getEnvironment() {
        return environment;
    }

    public void registerModule(Module module) {
        this.modules.add(module);
    }

    @Override
    public void refresh() {
        log.info("Refreshing DtcIoc ApplicationContext...");
        
        // 0. 调用 ApplicationContextInitializer（在刷新之前）
        applyInitializers();
        
        // 1. Install Modules (Guice Compatibility)
        installModules();

        // 2. 如果 basePackages 为空，尝试从 @ComponentScan 提取
        if (basePackages.length == 0) {
            extractBasePackagesFromComponentScan();
        }

        // 3. 扫描包（使用新的 scanner）
        if (basePackages.length > 0) {
            scanner.scan(basePackages);
        }
        
        // 4. 处理自动配置（在扫描之后，处理配置类之前）
        processAutoConfiguration();
        
        // 5. 注册内部后置处理器
        registerInternalPostProcessors();
        
        // 6. 调用 BeanFactoryPostProcessor（在 Bean 定义注册后、实例化前）
        invokeBeanFactoryPostProcessors();
        
        // 7. 处理 @Configuration 类中的 @Bean 方法和 @Import
        processConfigurationClasses();

        // 8. 注册并实例化所有的 BeanPostProcessor
        registerBeanPostProcessors();
        
        // 9. 实例化所有非懒加载单例
        beanFactory.preInstantiateSingletons();
        
        // 10. 注册事件监听器
        registerEventListeners();
        
        // 11. 发布ContextRefreshedEvent
        eventMulticaster.multicastEvent(new ContextRefreshedEvent(this));
        
        log.info("DtcIoc ApplicationContext refreshed successfully.");
    }
    
    /**
     * 应用 ApplicationContextInitializer
     */
    private void applyInitializers() {
        // 从 Bean 定义中查找 ApplicationContextInitializer
        String[] beanNames = beanFactory.getBeanDefinitionNames();
        for (String beanName : beanNames) {
            BeanDefinition bd = beanFactory.getBeanDefinition(beanName);
            if (bd != null && bd.getBeanClass() != null) {
                Class<?> clazz = bd.getBeanClass();
                if (ApplicationContextInitializer.class.isAssignableFrom(clazz)) {
                    try {
                        @SuppressWarnings("unchecked")
                        ApplicationContextInitializer<ConfigurableApplicationContext> initializer = 
                            (ApplicationContextInitializer<ConfigurableApplicationContext>) beanFactory.getBean(beanName);
                        initializer.initialize(this);
                        log.debug("Applied ApplicationContextInitializer: {}", beanName);
                    } catch (Exception e) {
                        log.warn("Failed to apply ApplicationContextInitializer: {}", beanName, e);
                    }
                }
            }
        }
    }
    
    private void installModules() {
        if (modules.isEmpty()) return;
        
        DefaultBinder binder = new DefaultBinder(beanFactory);
        for (Module module : modules) {
            binder.install(module);
        }
        // 处理通过 requestInjection 注册的对象
        binder.processPendingInjections();
    }
    
    /**
     * 处理自动配置
     * 检查是否有 @EnableAutoConfiguration 注解，如果有则加载并注册自动配置类
     * 使用反射来避免直接依赖 core 模块
     */
    private void processAutoConfiguration() {
        try {
            // 检查已注册的 Bean 中是否有 @EnableAutoConfiguration 注解
            Object enableAutoConfiguration = null;
            
            // 检查已扫描的类
            String[] beanNames = beanFactory.getBeanDefinitionNames();
            for (String beanName : beanNames) {
                com.dtc.framework.beans.factory.config.BeanDefinition bd = beanFactory.getBeanDefinition(beanName);
                if (bd != null && bd.getBeanClass() != null) {
                    Class<?> clazz = bd.getBeanClass();
                    try {
                        Class<?> enableAutoConfigClass = Class.forName(
                            "com.dtc.annotations.autoconfigure.EnableAutoConfiguration");
                        if (clazz.isAnnotationPresent((Class<? extends java.lang.annotation.Annotation>) enableAutoConfigClass)) {
                            enableAutoConfiguration = clazz.getAnnotation((Class<? extends java.lang.annotation.Annotation>) enableAutoConfigClass);
                            break;
                        }
                    } catch (ClassNotFoundException e) {
                        // 如果注解类不存在，跳过
                        continue;
                    }
                }
            }
            
            // 如果没有找到，检查环境变量是否启用自动配置（默认启用）
            if (enableAutoConfiguration == null) {
                String autoConfigEnabled = environment.getProperty("dtc.autoconfigure.enabled");
                if (autoConfigEnabled != null && !Boolean.parseBoolean(autoConfigEnabled)) {
                    log.debug("Auto-configuration is disabled via property");
                    return;
                }
            }
            
            // 使用反射调用 AutoConfigurationProcessor（避免直接依赖）
            try {
                Class<?> processorClass = Class.forName(
                    "com.dtc.core.bootstrap.autoconfigure.AutoConfigurationProcessor");
                Object processor = processorClass.getConstructor(ApplicationContext.class)
                    .newInstance(this);
                processorClass.getMethod("processAutoConfiguration", 
                    Class.forName("com.dtc.annotations.autoconfigure.EnableAutoConfiguration"))
                    .invoke(processor, enableAutoConfiguration);
            } catch (ClassNotFoundException e) {
                log.debug("AutoConfigurationProcessor not found, skipping auto-configuration");
            } catch (Exception e) {
                log.warn("Failed to process auto-configuration", e);
            }
        } catch (Exception e) {
            log.warn("Failed to process auto-configuration", e);
        }
    }

    private void registerEventListeners() {
        String[] beanNames = beanFactory.getBeanDefinitionNames();
        for (String beanName : beanNames) {
            BeanDefinition bd = beanFactory.getBeanDefinition(beanName);
            if (bd != null && bd.getBeanClass() != null) {
                // 检查是否实现了ApplicationListener接口
                if (ApplicationListener.class.isAssignableFrom(bd.getBeanClass())) {
                    try {
                        Object listener = beanFactory.getBean(beanName);
                        eventMulticaster.addListener((ApplicationListener<?>) listener);
                    } catch (Exception e) {
                        log.warn("Failed to register event listener: {}", beanName, e);
                    }
                }
            }
        }
    }
    
    @Override
    public void close() {
        log.info("Closing DtcIoc ApplicationContext...");
        
        // 发布ContextClosedEvent
        eventMulticaster.multicastEvent(new ContextClosedEvent(this));
        
        // 销毁所有单例Bean
        String[] beanNames = beanFactory.getBeanDefinitionNames();
        for (String beanName : beanNames) {
            try {
                Object bean = beanFactory.getBean(beanName);
                BeanDefinition bd = beanFactory.getBeanDefinition(beanName);
                if (bd != null && bd.isSingleton()) {
                    ((DefaultListableBeanFactory) beanFactory).invokeDestroyMethods(beanName, bean, bd);
                }
            } catch (Exception e) {
                log.warn("Error destroying bean '{}'", beanName, e);
            }
        }
    }

    @Override
    public String getApplicationName() {
        return "DtcApplication";
    }

    private void registerInternalPostProcessors() {
        // ConfigurationPropertiesBindingPostProcessor
        BeanDefinition cpBd = new BeanDefinition();
        cpBd.setBeanClass(ConfigurationPropertiesBindingPostProcessor.class);
        beanFactory.registerBeanDefinition(ConfigurationPropertiesBindingPostProcessor.class.getName(), cpBd);
        
        // AopProxyPostProcessor
        try {
            Class<?> aopClass = Class.forName("com.dtc.framework.aop.framework.AopProxyPostProcessor");
            BeanDefinition aopBd = new BeanDefinition();
            aopBd.setBeanClass(aopClass);
            beanFactory.registerBeanDefinition(aopClass.getName(), aopBd);
        } catch (ClassNotFoundException e) {
            // ignore
        }
    }

    private void processConfigurationClasses() {
        // 获取当前所有已注册的BeanDefinition名称（此时主要是扫描到的类）
        String[] beanNames = beanFactory.getBeanDefinitionNames();
        for (String beanName : beanNames) {
            BeanDefinition bd = beanFactory.getBeanDefinition(beanName);
            // 确保已经设置了 beanClass (扫描来的都有，但手动注册的可能没有)
            if (bd.getBeanClass() != null && bd.getBeanClass().isAnnotationPresent(Configuration.class)) {
                parseConfigurationClassWithImport(bd.getBeanClass(), beanName);
            }
        }
    }
    
    /**
     * 处理 @Import 注解
     */
    private void processImport(Class<?> configClass) {
        try {
            // 检查是否有 @Import 注解
            Class<?> importAnnotationClass = Class.forName("com.dtc.framework.context.annotation.Import");
            if (configClass.isAnnotationPresent((Class<? extends java.lang.annotation.Annotation>) importAnnotationClass)) {
                java.lang.annotation.Annotation importAnnotation = configClass.getAnnotation(
                    (Class<? extends java.lang.annotation.Annotation>) importAnnotationClass);
                
                // 获取 value 方法
                java.lang.reflect.Method valueMethod = importAnnotationClass.getMethod("value");
                Class<?>[] importClasses = (Class<?>[]) valueMethod.invoke(importAnnotation);
                
                for (Class<?> importClass : importClasses) {
                    // 检查是否是 ImportSelector
                    if (ImportSelector.class.isAssignableFrom(importClass)) {
                        processImportSelector(importClass, configClass);
                    } else {
                        // 直接导入配置类
                        register(importClass);
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Failed to process @Import for class: {}", configClass.getName(), e);
        }
    }
    
    /**
     * 处理 ImportSelector
     */
    private void processImportSelector(Class<?> selectorClass, Class<?> importingClass) {
        try {
            ImportSelector selector = (ImportSelector) selectorClass.getDeclaredConstructor().newInstance();
            
            // 获取导入类的元数据
            com.dtc.framework.context.type.AnnotationMetadata metadata = 
                getAnnotationMetadata(importingClass);
            
            // 选择要导入的类
            String[] importClassNames = selector.selectImports(metadata);
            
            // 应用排除过滤器
            java.util.function.Predicate<String> exclusionFilter = selector.getExclusionFilter();
            
            for (String className : importClassNames) {
                if (exclusionFilter != null && exclusionFilter.test(className)) {
                    continue; // 被排除
                }
                
                try {
                    Class<?> importClass = Class.forName(className);
                    register(importClass);
                    log.debug("Imported configuration class: {}", className);
                } catch (ClassNotFoundException e) {
                    log.warn("Failed to import class: {}", className, e);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to process ImportSelector: {}", selectorClass.getName(), e);
        }
    }
    
    /**
     * 获取类的注解元数据
     */
    private com.dtc.framework.context.type.AnnotationMetadata getAnnotationMetadata(Class<?> clazz) {
        // 使用 SimpleAnnotationMetadata 读取注解
        // 注意：这个实现会加载类，主要用于简化场景
        // 生产环境应该使用 ASM 读取，避免加载类
        return new com.dtc.framework.context.type.classreading.SimpleAnnotationMetadata(clazz);
    }
    
    /**
     * 处理配置类（包括 @Import）
     */
    private void parseConfigurationClassWithImport(Class<?> configClass, String configBeanName) {
        // 处理 @Import
        processImport(configClass);
        
        // 处理 @Bean 方法
        parseConfigurationClass(configClass, configBeanName);
    }

    private void parseConfigurationClass(Class<?> configClass, String configBeanName) {
        for (Method method : configClass.getDeclaredMethods()) {
            if (method.isAnnotationPresent(Bean.class)) {
                // 检查条件装配
                if (!shouldRegisterMethod(method)) {
                    log.debug("Skipping @Bean method {} due to condition", method.getName());
                    continue;
                }
                
                Bean beanAnno = method.getAnnotation(Bean.class);
                String methodBeanName = method.getName();
                if (beanAnno.value().length > 0) {
                    methodBeanName = beanAnno.value()[0];
                }

                BeanDefinition methodBd = new BeanDefinition();
                methodBd.setBeanClass(method.getReturnType());
                methodBd.setFactoryBeanName(configBeanName);
                methodBd.setFactoryMethodName(method.getName());
                
                if (!beanAnno.initMethod().isEmpty()) {
                    methodBd.setInitMethodName(beanAnno.initMethod());
                }
                
                if (!beanAnno.destroyMethod().isEmpty()) {
                    methodBd.setDestroyMethodName(beanAnno.destroyMethod());
                }

                if (method.isAnnotationPresent(Scope.class)) {
                    methodBd.setScope(method.getAnnotation(Scope.class).value());
                }

                // 注册 @Bean 定义
                beanFactory.registerBeanDefinition(methodBeanName, methodBd);
            }
        }
    }
    
    private boolean shouldRegisterMethod(Method method) {
        // 使用 ConditionEvaluator 检查条件装配
        ConditionEvaluator conditionEvaluator = new ConditionEvaluator(new ConditionContextImpl());
        return !conditionEvaluator.shouldSkip(method);
    }
    
    /**
     * 条件上下文实现（用于 ConditionEvaluator）
     */
    private class ConditionContextImpl implements com.dtc.framework.beans.context.ConditionContext {
        @Override
        public BeanFactory getBeanFactory() {
            return beanFactory;
        }

        @Override
        public Environment getEnvironment() {
            return environment;
        }

        @Override
        public ClassLoader getClassLoader() {
            return getClass().getClassLoader();
        }
    }

    private void registerBeanPostProcessors() {
        String[] beanNames = beanFactory.getBeanDefinitionNames();
        for (String beanName : beanNames) {
            BeanDefinition bd = beanFactory.getBeanDefinition(beanName);
            if (bd.getBeanClass() != null && BeanPostProcessor.class.isAssignableFrom(bd.getBeanClass())) {
                Object processor = beanFactory.getBean(beanName);
                if (processor instanceof ConfigurationPropertiesBindingPostProcessor) {
                    ((ConfigurationPropertiesBindingPostProcessor) processor).setEmbeddedValueResolver(environment::resolvePlaceholders);
                }
                beanFactory.addBeanPostProcessor((BeanPostProcessor) processor);
            }
        }
    }

    public void register(Class<?>... componentClasses) {
        // 使用 AnnotatedBeanDefinitionReader 进行职责分离
        reader.register(componentClasses);
    }

    public void scan(String... basePackages) {
        // 使用 ClassPathBeanDefinitionScanner 进行职责分离
        if (basePackages != null && basePackages.length > 0) {
            scanner.scan(basePackages);
        }
    }
    
    /**
     * 从 @ComponentScan 注解中提取基础包路径
     */
    private void extractBasePackagesFromComponentScan() {
        try {
            // 从已注册的 Bean 定义中查找 @ComponentScan 注解
            String[] beanNames = beanFactory.getBeanDefinitionNames();
            Set<String> extractedPackages = new HashSet<>();
            
            for (String beanName : beanNames) {
                BeanDefinition bd = beanFactory.getBeanDefinition(beanName);
                if (bd != null && bd.getBeanClass() != null) {
                    Class<?> clazz = bd.getBeanClass();
                    
                    // 检查是否有 @ComponentScan 注解
                    if (clazz.isAnnotationPresent(ComponentScan.class)) {
                        ComponentScan componentScan = clazz.getAnnotation(ComponentScan.class);
                        
                        // 提取 basePackages
                        String[] basePackagesArray = componentScan.basePackages();
                        for (String pkg : basePackagesArray) {
                            if (pkg != null && !pkg.isEmpty()) {
                                extractedPackages.add(pkg);
                            }
                        }
                        
                        // 提取 basePackageClasses
                        Class<?>[] basePackageClasses = componentScan.basePackageClasses();
                        for (Class<?> pkgClass : basePackageClasses) {
                            if (pkgClass != null && pkgClass.getPackage() != null) {
                                String pkg = pkgClass.getPackage().getName();
                                if (!pkg.isEmpty()) {
                                    extractedPackages.add(pkg);
                                }
                            }
                        }
                        
                        // 如果都没有指定，使用配置类所在的包
                        if (basePackagesArray.length == 0 && basePackageClasses.length == 0) {
                            if (clazz.getPackage() != null) {
                                String pkg = clazz.getPackage().getName();
                                if (!pkg.isEmpty()) {
                                    extractedPackages.add(pkg);
                                }
                            }
                        }
                        
                        // 配置扫描器的过滤器（如果指定了）
                        scanner.configureFromComponentScan(componentScan);
                    }
                }
            }
            
            if (!extractedPackages.isEmpty()) {
                this.basePackages = extractedPackages.toArray(new String[0]);
                log.info("Extracted {} base packages from @ComponentScan: {}", 
                    extractedPackages.size(), extractedPackages);
            } else {
                log.debug("No @ComponentScan found, basePackages remains empty");
            }
        } catch (Exception e) {
            log.warn("Failed to extract base packages from @ComponentScan", e);
        }
    }
    
    /**
     * 调用 BeanFactoryPostProcessor
     * 在 Bean 定义注册后、Bean 实例化前调用
     */
    private void invokeBeanFactoryPostProcessors() {
        String[] beanNames = beanFactory.getBeanDefinitionNames();
        for (String beanName : beanNames) {
            BeanDefinition bd = beanFactory.getBeanDefinition(beanName);
            if (bd != null && bd.getBeanClass() != null && 
                BeanFactoryPostProcessor.class.isAssignableFrom(bd.getBeanClass())) {
                try {
                    // 实例化 BeanFactoryPostProcessor
                    BeanFactoryPostProcessor processor = 
                        (BeanFactoryPostProcessor) beanFactory.getBean(beanName);
                    
                    // 调用后处理方法
                    processor.postProcessBeanFactory((ConfigurableListableBeanFactory) beanFactory);
                    
                    log.debug("Invoked BeanFactoryPostProcessor: {}", beanName);
                } catch (Exception e) {
                    log.warn("Failed to invoke BeanFactoryPostProcessor: {}", beanName, e);
                }
            }
        }
    }
    
    // 注意：旧的 registerBean()、isComponentClass()、shouldRegister()、checkConditions()、evaluateCondition() 
    // 和 ConditionContextImpl 方法已移除，因为它们的职责已由 AnnotatedBeanDefinitionReader 和 
    // ClassPathBeanDefinitionScanner 承担，实现了职责分离

    @Override
    public Object getBean(String name) throws BeansException {
        return beanFactory.getBean(name);
    }

    @Override
    public <T> T getBean(Class<T> requiredType) throws BeansException {
        return beanFactory.getBean(requiredType);
    }

    @Override
    public <T> T getBean(String name, Class<T> requiredType) throws BeansException {
        return beanFactory.getBean(name, requiredType);
    }

    @Override
    public boolean containsBean(String name) {
        return beanFactory.containsBean(name);
    }

    @Override
    public boolean isSingleton(String name) throws BeansException {
        return beanFactory.isSingleton(name);
    }

    @Override
    public boolean isPrototype(String name) throws BeansException {
        return beanFactory.isPrototype(name);
    }

    @Override
    public <T> Map<String, T> getBeansOfType(Class<T> type) throws BeansException {
        return beanFactory.getBeansOfType(type);
    }

    @Override
    public String[] getBeanDefinitionNames() {
        return beanFactory.getBeanDefinitionNames();
    }

    @Override
    public int getBeanDefinitionCount() {
        return beanFactory.getBeanDefinitionCount();
    }

    @Override
    public <T> String[] getBeanNamesForType(Class<T> type) {
        return beanFactory.getBeanNamesForType(type);
    }

    @Override
    public <T> String[] getBeanNamesForType(Class<T> type, boolean includeNonSingletons, boolean allowEagerInit) {
        return beanFactory.getBeanNamesForType(type, includeNonSingletons, allowEagerInit);
    }
}
