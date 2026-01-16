package com.dtc.framework.beans.module.support;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.dtc.framework.beans.annotation.Scope;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import com.dtc.framework.beans.module.AnnotatedBindingBuilder;
import com.dtc.framework.beans.module.Binder;
import com.dtc.framework.beans.module.Module;
import com.dtc.framework.beans.module.ScopedBindingBuilder;
import com.dtc.framework.beans.module.matcher.Matcher;

public class DefaultBinder implements Binder {
    private final DefaultListableBeanFactory beanFactory;
    
    // 统一的拦截器注册表（新架构，使用 Object 避免直接依赖 net-aop）
    private final Object interceptorRegistry;
    
    // 存储需要注入的对象（通过 requestInjection 注册）
    private final List<Object> pendingInjections = new CopyOnWriteArrayList<>();
    
    // 存储 Scope 注解到 Scope 实现的映射
    private final java.util.Map<Class<? extends Annotation>, com.dtc.framework.beans.scope.Scope> scopeMap = new java.util.concurrent.ConcurrentHashMap<>();

    public DefaultBinder(DefaultListableBeanFactory beanFactory) {
        this.beanFactory = beanFactory;
        this.interceptorRegistry = getOrCreateInterceptorRegistry();
    }
    
    /**
     * 获取或创建 InterceptorRegistry
     * 如果 BeanFactory 中已存在，则使用它；否则创建新的并注册
     * 使用反射加载，避免直接依赖 net-aop 模块
     */
    private Object getOrCreateInterceptorRegistry() {
        try {
            // 使用反射加载 InterceptorRegistry 类
            Class<?> registryClass = Class.forName("com.dtc.framework.aop.framework.InterceptorRegistry");
            
            // 尝试从 BeanFactory 获取
            try {
                Object registry = beanFactory.getBean(registryClass);
                if (registry != null) {
                    return registry;
                }
            } catch (Exception e) {
                // 不存在，创建新的
            }
            
            // 创建新的 InterceptorRegistry
            Object registry = registryClass.getDeclaredConstructor().newInstance();
            
            // 注册为 Bean，以便 AopProxyPostProcessor 可以访问
            try {
                BeanDefinition bd = new BeanDefinition();
                bd.setBeanClass(registryClass);
                bd.setScope("singleton");
                beanFactory.registerBeanDefinition(registryClass.getName(), bd);
                beanFactory.registerSingleton(registryClass.getName(), registry);
            } catch (Exception e) {
                // 如果注册失败，继续使用本地实例
            }
            
            return registry;
        } catch (Exception e) {
            // net-aop 模块不可用，返回 null
            // bindInterceptor 方法会处理这种情况
            return null;
        }
    }
    
    /**
     * 获取拦截器注册表
     */
    public Object getInterceptorRegistry() {
        return interceptorRegistry;
    }

    @Override
    public <T> AnnotatedBindingBuilder<T> bind(Class<T> type) {
        return new DefaultBindingBuilder<>(type);
    }

    @Override
    public void install(Module module) {
        module.configure(this);
    }
    
    @Override
    public void bindInterceptor(Matcher classMatcher, Matcher methodMatcher, Object... interceptors) {
        // 使用新的 InterceptorRegistry 统一管理拦截器
        // 使用反射加载，避免直接依赖 net-aop 模块
        try {
            if (interceptorRegistry == null) {
                throw new IllegalStateException("InterceptorRegistry not available. net-aop module may not be on classpath.");
            }
            
            // 使用反射调用 register 方法
            java.lang.reflect.Method registerMethod = interceptorRegistry.getClass()
                .getMethod("register", 
                    com.dtc.framework.beans.module.matcher.Matcher.class,
                    com.dtc.framework.beans.module.matcher.Matcher.class,
                    Object[].class);
            registerMethod.invoke(interceptorRegistry, classMatcher, methodMatcher, interceptors);
        } catch (Exception e) {
            throw new RuntimeException("Failed to bind interceptor: net-aop module may not be available", e);
        }
    }
    
    private Object createPointcutImpl(GuiceMatcherPointcut pointcutAdapter) throws Exception {
        // 使用 ByteBuddy 动态创建 Pointcut 接口实现
        // 该类同时实现 Pointcut、ClassFilter 和 MethodMatcher
        Class<?> pointcutInterface = Class.forName("com.dtc.framework.aop.Pointcut");
        Class<?> classFilterInterface = Class.forName("com.dtc.framework.aop.ClassFilter");
        Class<?> methodMatcherInterface = Class.forName("com.dtc.framework.aop.MethodMatcher");
        
        // 获取方法引用
        java.lang.reflect.Method matchesClassMethod = GuiceMatcherPointcut.class.getMethod("matches", Class.class);
        java.lang.reflect.Method matchesMethodClassMethod = GuiceMatcherPointcut.class.getMethod("matches", Method.class, Class.class);
        
        net.bytebuddy.dynamic.DynamicType.Unloaded<?> unloadedType = new net.bytebuddy.ByteBuddy()
            .subclass(Object.class)
            .implement(pointcutInterface, classFilterInterface, methodMatcherInterface)
            .defineField("adapter", GuiceMatcherPointcut.class, java.lang.reflect.Modifier.PRIVATE | java.lang.reflect.Modifier.FINAL)
            // 定义构造函数，接受 GuiceMatcherPointcut 参数
            // 手动构建字节码：先调用 Object 的无参构造函数，然后设置字段
            .defineConstructor(java.lang.reflect.Modifier.PUBLIC)
            .withParameter(GuiceMatcherPointcut.class, "adapter")
            .intercept(new net.bytebuddy.implementation.Implementation() {
                @Override
                public net.bytebuddy.implementation.bytecode.ByteCodeAppender appender(net.bytebuddy.implementation.Implementation.Target implementationTarget) {
                    net.bytebuddy.description.field.FieldDescription adapterField = 
                        implementationTarget.getInstrumentedType().getDeclaredFields().filter(
                            net.bytebuddy.matcher.ElementMatchers.named("adapter")).getOnly();
                    net.bytebuddy.description.type.TypeDescription objectType = 
                        new net.bytebuddy.description.type.TypeDescription.ForLoadedType(Object.class);
                    
                    return (methodVisitor, implementationContext, instrumentedMethod) -> {
                        net.bytebuddy.implementation.bytecode.StackManipulation.Size size = 
                            new net.bytebuddy.implementation.bytecode.StackManipulation.Compound(
                                // 加载 this
                                net.bytebuddy.implementation.bytecode.member.MethodVariableAccess.loadThis(),
                                // 调用 Object 的无参构造函数
                                net.bytebuddy.implementation.bytecode.member.MethodInvocation.invoke(
                                    objectType.getDeclaredMethods()
                                        .filter(net.bytebuddy.matcher.ElementMatchers.isConstructor()
                                            .and(net.bytebuddy.matcher.ElementMatchers.takesArguments(0)))
                                        .getOnly()),
                                // 加载 this
                                net.bytebuddy.implementation.bytecode.member.MethodVariableAccess.loadThis(),
                                // 加载参数（adapter）
                                net.bytebuddy.implementation.bytecode.member.MethodVariableAccess.REFERENCE.loadFrom(1),
                                // 设置字段
                                net.bytebuddy.implementation.bytecode.member.FieldAccess.forField(adapterField).write(),
                                // 返回
                                net.bytebuddy.implementation.bytecode.member.MethodReturn.VOID
                            ).apply(methodVisitor, implementationContext);
                        return new net.bytebuddy.implementation.bytecode.ByteCodeAppender.Size(size.getMaximalSize(), instrumentedMethod.getStackSize());
                    };
                }
                
                @Override
                public net.bytebuddy.dynamic.scaffold.InstrumentedType prepare(net.bytebuddy.dynamic.scaffold.InstrumentedType instrumentedType) {
                    return instrumentedType;
                }
            })
            // getClassFilter() 返回 this（因为实现了 ClassFilter）
            .method(net.bytebuddy.matcher.ElementMatchers.named("getClassFilter"))
            .intercept(net.bytebuddy.implementation.FixedValue.self())
            // getMethodMatcher() 返回 this（因为实现了 MethodMatcher）
            .method(net.bytebuddy.matcher.ElementMatchers.named("getMethodMatcher"))
            .intercept(net.bytebuddy.implementation.FixedValue.self())
            // matches(Class) 委托给 pointcutAdapter.matches(Class)
            // 使用自定义 Implementation 手动构建字节码
            .method(net.bytebuddy.matcher.ElementMatchers.named("matches").and(net.bytebuddy.matcher.ElementMatchers.takesArguments(Class.class)))
            .intercept(new net.bytebuddy.implementation.Implementation() {
                @Override
                public net.bytebuddy.implementation.bytecode.ByteCodeAppender appender(net.bytebuddy.implementation.Implementation.Target implementationTarget) {
                    net.bytebuddy.description.field.FieldDescription adapterField = 
                        implementationTarget.getInstrumentedType().getDeclaredFields().filter(
                            net.bytebuddy.matcher.ElementMatchers.named("adapter")).getOnly();
                    net.bytebuddy.implementation.bytecode.StackManipulation stackManipulation = 
                        new net.bytebuddy.implementation.bytecode.StackManipulation.Compound(
                            net.bytebuddy.implementation.bytecode.member.MethodVariableAccess.loadThis(),
                            net.bytebuddy.implementation.bytecode.member.FieldAccess.forField(adapterField).read(),
                            net.bytebuddy.implementation.bytecode.member.MethodVariableAccess.REFERENCE.loadFrom(1), // 加载参数 Class
                            net.bytebuddy.implementation.bytecode.member.MethodInvocation.invoke(
                                new net.bytebuddy.description.method.MethodDescription.ForLoadedMethod(matchesClassMethod)),
                            net.bytebuddy.implementation.bytecode.member.MethodReturn.INTEGER
                        );
                    return new net.bytebuddy.implementation.bytecode.ByteCodeAppender.Simple(stackManipulation);
                }
                
                @Override
                public net.bytebuddy.dynamic.scaffold.InstrumentedType prepare(net.bytebuddy.dynamic.scaffold.InstrumentedType instrumentedType) {
                    return instrumentedType;
                }
            })
            // matches(Method, Class) 委托给 pointcutAdapter.matches(Method, Class)
            .method(net.bytebuddy.matcher.ElementMatchers.named("matches").and(net.bytebuddy.matcher.ElementMatchers.takesArguments(Method.class, Class.class)))
            .intercept(new net.bytebuddy.implementation.Implementation() {
                @Override
                public net.bytebuddy.implementation.bytecode.ByteCodeAppender appender(net.bytebuddy.implementation.Implementation.Target implementationTarget) {
                    net.bytebuddy.description.field.FieldDescription adapterField = 
                        implementationTarget.getInstrumentedType().getDeclaredFields().filter(
                            net.bytebuddy.matcher.ElementMatchers.named("adapter")).getOnly();
                    net.bytebuddy.implementation.bytecode.StackManipulation stackManipulation = 
                        new net.bytebuddy.implementation.bytecode.StackManipulation.Compound(
                            net.bytebuddy.implementation.bytecode.member.MethodVariableAccess.loadThis(),
                            net.bytebuddy.implementation.bytecode.member.FieldAccess.forField(adapterField).read(),
                            net.bytebuddy.implementation.bytecode.member.MethodVariableAccess.REFERENCE.loadFrom(1), // 加载参数 Method
                            net.bytebuddy.implementation.bytecode.member.MethodVariableAccess.REFERENCE.loadFrom(2), // 加载参数 Class
                            net.bytebuddy.implementation.bytecode.member.MethodInvocation.invoke(
                                new net.bytebuddy.description.method.MethodDescription.ForLoadedMethod(matchesMethodClassMethod)),
                            net.bytebuddy.implementation.bytecode.member.MethodReturn.INTEGER
                        );
                    return new net.bytebuddy.implementation.bytecode.ByteCodeAppender.Simple(stackManipulation);
                }
                
                @Override
                public net.bytebuddy.dynamic.scaffold.InstrumentedType prepare(net.bytebuddy.dynamic.scaffold.InstrumentedType instrumentedType) {
                    return instrumentedType;
                }
            })
            .make();
        
        Class<?> generatedClass = unloadedType
            .load(getClass().getClassLoader(), net.bytebuddy.dynamic.loading.ClassLoadingStrategy.Default.WRAPPER)
            .getLoaded();
        
        // 使用带参数的构造函数创建实例
        return generatedClass.getDeclaredConstructor(GuiceMatcherPointcut.class).newInstance(pointcutAdapter);
    }
    
    private Object createAdvisor(Object pointcut, Object interceptor) throws Exception {
        // 使用反射创建 DefaultPointcutAdvisor
        Class<?> advisorClass = Class.forName("com.dtc.framework.aop.support.DefaultPointcutAdvisor");
        Class<?> pointcutInterface = Class.forName("com.dtc.framework.aop.Pointcut");
        Class<?> adviceInterface = Class.forName("com.dtc.framework.aop.Advice");
        
        // 检查拦截器是否已经实现了 Advice 接口
        if (!adviceInterface.isInstance(interceptor)) {
            throw new IllegalArgumentException(
                "Interceptor " + interceptor.getClass().getName() + 
                " must implement " + adviceInterface.getName());
        }
        
        java.lang.reflect.Constructor<?> constructor = advisorClass.getConstructor(
            pointcutInterface,
            adviceInterface
        );
        return constructor.newInstance(pointcut, interceptor);
    }
    
    @Override
    public void requestInjection(Object instance) {
        // 将对象添加到待注入列表，稍后在容器刷新时注入
        pendingInjections.add(instance);
        // 立即尝试注入（如果 beanFactory 已准备好）
        try {
            beanFactory.autowireBean(instance);
        } catch (Exception e) {
            // 如果 beanFactory 还未准备好，稍后会在容器刷新时注入
        }
    }
    
    @Override
    public void bindScope(Class<? extends Annotation> scopeAnnotation, com.dtc.framework.beans.scope.Scope scope) {
        if (scopeAnnotation == null) {
            throw new IllegalArgumentException("Scope annotation cannot be null");
        }
        if (scope == null) {
            throw new IllegalArgumentException("Scope implementation cannot be null");
        }
        
        // 检查注解是否使用了 @ScopeAnnotation 元注解（可选，但建议）
        // 这里不强制检查，以保持灵活性
        
        scopeMap.put(scopeAnnotation, scope);
        
        // 将 Scope 注册到 BeanFactory，以便在创建 Bean 时使用
        beanFactory.registerScope(scopeAnnotation, scope);
    }
    
    /**
     * 获取 Scope 实现
     */
    public com.dtc.framework.beans.scope.Scope getScope(Class<? extends Annotation> scopeAnnotation) {
        return scopeMap.get(scopeAnnotation);
    }
    
    /**
     * 处理所有待注入的对象
     */
    public void processPendingInjections() {
        for (Object instance : pendingInjections) {
            try {
                beanFactory.autowireBean(instance);
            } catch (Exception e) {
                // 记录错误但继续处理其他对象
                System.err.println("Failed to inject dependencies into " + instance.getClass().getName() + ": " + e.getMessage());
            }
        }
        pendingInjections.clear();
    }
    
    /**
     * 将 Guice Matcher 适配为 net-framework Pointcut
     * 使用反射实现接口，避免直接依赖 net-aop
     * 必须是 public，以便 ByteBuddy 生成的类可以访问
     */
    public static class GuiceMatcherPointcut {
        private final Matcher classMatcher;
        private final Matcher methodMatcher;
        
        public GuiceMatcherPointcut(Matcher classMatcher, Matcher methodMatcher) {
            this.classMatcher = classMatcher;
            this.methodMatcher = methodMatcher;
        }
        
        public Object getClassFilter() {
            return this;
        }
        
        public Object getMethodMatcher() {
            return this;
        }
        
        public boolean matches(Class<?> clazz) {
            return classMatcher.matches(clazz);
        }
        
        public boolean matches(Method method, Class<?> targetClass) {
            return methodMatcher.matches(method, targetClass);
        }
    }

    private class DefaultBindingBuilder<T> implements AnnotatedBindingBuilder<T> {
        private final Class<T> type;
        private Class<? extends T> implementation;
        private String scope = "singleton"; 
        private boolean eager = false;
        private jakarta.inject.Provider<? extends T> provider;

        public DefaultBindingBuilder(Class<T> type) {
            this.type = type;
            this.implementation = type;
            registerBean(); // Register default binding (self)
        }

        @Override
        public ScopedBindingBuilder to(Class<? extends T> implementation) {
            this.implementation = implementation;
            this.provider = null; // Clear provider if set
            registerBean(); // Update binding
            return this;
        }

        @Override
        public void toInstance(T instance) {
            // Inject dependencies into instance
            Object autowiredInstance = beanFactory.autowireBean(instance);
            // Register as singleton with the type name
            beanFactory.registerSingleton(type.getName(), autowiredInstance);
        }
        
        @Override
        public ScopedBindingBuilder toProvider(jakarta.inject.Provider<? extends T> provider) {
            this.provider = provider;
            this.implementation = null; // Clear implementation if set
            registerProviderBean();
            return this;
        }
        
        @Override
        public ScopedBindingBuilder toProvider(Class<? extends jakarta.inject.Provider<? extends T>> providerType) {
            // 注册 Provider 类，容器会自动实例化
            BeanDefinition providerBd = new BeanDefinition();
            providerBd.setBeanClass(providerType);
            providerBd.setScope(scope);
            providerBd.setLazyInit(!eager);
            String providerName = type.getName() + "_provider";
            beanFactory.registerBeanDefinition(providerName, providerBd);
            
            // 注册目标类型，通过 Provider 获取实例
            BeanDefinition bd = new BeanDefinition();
            bd.setBeanClass(type);
            bd.setScope(scope);
            bd.setLazyInit(!eager);
            beanFactory.registerBeanDefinition(type.getName(), bd);
            return this;
        }
        
        private void registerProviderBean() {
            BeanDefinition bd = new BeanDefinition();
            if (provider != null) {
                // 直接使用 Provider 实例
                bd.setBeanClass(type);
                bd.setScope(scope);
                bd.setLazyInit(!eager);
                // 使用 FactoryBean 模式
                bd.setFactoryBeanName(null);
                bd.setFactoryMethodName(null);
                beanFactory.registerBeanDefinition(type.getName(), bd);
                // 注册 Provider 实例
                beanFactory.registerSingleton(type.getName() + ".provider", provider);
            } else {
                // Provider 类模式，在创建 Bean 时通过 Provider 获取
                bd.setBeanClass(type);
                bd.setScope(scope);
                bd.setLazyInit(!eager);
                beanFactory.registerBeanDefinition(type.getName(), bd);
            }
        }

        @Override
        public void asEagerSingleton() {
            this.scope = "singleton";
            this.eager = true;
            updateBeanDefinition();
        }

        @Override
        public void in(Class<? extends Annotation> scopeAnnotation) {
            // Simple mapping for standard scopes
            String name = scopeAnnotation.getSimpleName();
            if ("Singleton".equalsIgnoreCase(name)) {
                this.scope = "singleton";
            } else if ("Prototype".equalsIgnoreCase(name)) {
                this.scope = "prototype";
            }
            updateBeanDefinition();
        }

        @Override
        public void in(Scope scope) {
            this.scope = scope.value();
            updateBeanDefinition();
        }
        
        private void registerBean() {
            BeanDefinition bd = new BeanDefinition();
            bd.setBeanClass(implementation);
            bd.setScope(scope);
            bd.setLazyInit(!eager);
            // Use fully qualified name of the *Interface* (or Type) as the bean name
            // This ensures getBean(Interface.class) works via name lookup or type scan
            beanFactory.registerBeanDefinition(type.getName(), bd);
        }
        
        private void updateBeanDefinition() {
            BeanDefinition bd = beanFactory.getBeanDefinition(type.getName());
            if (bd == null) {
                if (provider != null) {
                    registerProviderBean();
                } else {
                    registerBean();
                }
                return;
            }
            bd.setScope(scope);
            bd.setLazyInit(!eager);
        }
    }
}

