package com.dtc.framework.beans.factory.bytecode;

import net.bytebuddy.ByteBuddy;
import net.bytebuddy.description.field.FieldDescription;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import net.bytebuddy.implementation.Implementation;
import net.bytebuddy.implementation.MethodCall;
import net.bytebuddy.dynamic.scaffold.InstrumentedType;
import net.bytebuddy.implementation.bytecode.ByteCodeAppender;
import net.bytebuddy.implementation.bytecode.StackManipulation;
import net.bytebuddy.implementation.bytecode.assign.Assigner;
import net.bytebuddy.implementation.bytecode.assign.TypeCasting;
import net.bytebuddy.implementation.bytecode.member.FieldAccess;
import net.bytebuddy.implementation.bytecode.member.MethodReturn;
import net.bytebuddy.implementation.bytecode.member.MethodVariableAccess;
import net.bytebuddy.jar.asm.MethodVisitor;
import net.bytebuddy.jar.asm.Opcodes;
import net.bytebuddy.matcher.ElementMatchers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 统一的反射工具类
 * 使用 ByteBuddy 优化所有反射操作，提供高性能的替代方案
 * 
 * 所有反射操作都应该通过这个工具类进行，以获得最佳性能
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ReflectionUtils {
    private static final Logger log = LoggerFactory.getLogger(ReflectionUtils.class);
    
    // 单例实例
    private static final ReflectionUtils INSTANCE = new ReflectionUtils();
    
    // 缓存生成的访问器
    private final Map<Class<?>, BeanInstantiator> instantiatorCache = new ConcurrentHashMap<>();
    private final Map<Field, FieldAccessor> fieldAccessorCache = new ConcurrentHashMap<>();
    private final Map<Method, MethodInvoker> methodInvokerCache = new ConcurrentHashMap<>();
    private final Map<Constructor<?>, BeanInstantiator> constructorCache = new ConcurrentHashMap<>();
    
    private final ByteBuddy byteBuddy = new ByteBuddy();
    
    private ReflectionUtils() {
        // 单例
    }
    
    /**
     * 获取单例实例
     */
    public static ReflectionUtils getInstance() {
        return INSTANCE;
    }
    
    // ==================== 实例化相关 ====================
    
    /**
     * 创建对象实例（无参构造器）
     * 替代: Class.getDeclaredConstructor().newInstance()
     * 
     * 优先使用 AOT 编译时生成的访问器，如果不存在则使用运行时 ByteBuddy 生成
     * 
     * @param clazz 目标类
     * @return 实例
     */
    public static <T> T newInstance(Class<T> clazz) {
        // 1. 优先尝试 AOT 生成的访问器（使用反射加载，避免直接依赖）
        try {
            Class<?> aotClass = Class.forName("com.dtc.framework.aot.runtime.AotReflectionUtils");
            java.lang.reflect.Method method = aotClass.getMethod("getAotInstantiator", Class.class);
            BeanInstantiator aotInstantiator = (BeanInstantiator) method.invoke(null, clazz);
            if (aotInstantiator != null) {
                return clazz.cast(aotInstantiator.newInstance());
            }
        } catch (Exception e) {
            // AOT 访问器不存在或加载失败，继续使用运行时生成
        }
        
               // 2. 使用运行时 ByteBuddy 生成
               BeanInstantiator instantiator = getInstantiator(clazz);
        if (instantiator != null) {
            return clazz.cast(instantiator.newInstance());
        }
        
        // 3. Fallback to reflection
        try {
            Constructor<T> constructor = clazz.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (Exception e) {
            throw new RuntimeException("Failed to create instance of " + clazz.getName(), e);
        }
    }
    
    /**
     * 创建对象实例（有参构造器）
     * 替代: Constructor.newInstance(args)
     * 
     * @param constructor 构造器
     * @param args 参数
     * @return 实例
     */
           public static <T> T newInstance(Constructor<T> constructor, Object... args) {
               BeanInstantiator instantiator = getInstantiator(constructor);
        if (instantiator != null && instantiator instanceof ParameterizedBeanInstantiator) {
            return constructor.getDeclaringClass().cast(instantiator.newInstance(args));
        }
        // Fallback to reflection
        try {
            constructor.setAccessible(true);
            return constructor.newInstance(args);
        } catch (Exception e) {
            throw new RuntimeException("Failed to create instance using constructor", e);
        }
    }
    
    // ==================== 字段访问相关 ====================
    
    /**
     * 获取字段值
     * 替代: Field.get(object)
     * 
     * 优先使用 AOT 编译时生成的访问器，如果不存在则使用运行时 ByteBuddy 生成
     * 
     * @param object 对象
     * @param field 字段
     * @return 字段值
     */
    public static Object getField(Object object, Field field) {
        // 1. 优先尝试 AOT 生成的访问器（使用反射加载，避免直接依赖）
        try {
            Class<?> aotClass = Class.forName("com.dtc.framework.aot.runtime.AotReflectionUtils");
            java.lang.reflect.Method method = aotClass.getMethod("getAotFieldAccessor", Field.class);
            FieldAccessor aotAccessor = (FieldAccessor) method.invoke(null, field);
            if (aotAccessor != null) {
                return aotAccessor.get(object);
            }
        } catch (Exception e) {
            // AOT 访问器不存在或加载失败，继续使用运行时生成
        }
        
               // 2. 使用运行时 ByteBuddy 生成
               FieldAccessor accessor = getFieldAccessor(field);
        return accessor.get(object);
    }
    
    /**
     * 设置字段值
     * 替代: Field.set(object, value)
     * 
     * 优先使用 AOT 编译时生成的访问器，如果不存在则使用运行时 ByteBuddy 生成
     * 
     * @param object 对象
     * @param field 字段
     * @param value 值
     */
    public static void setField(Object object, Field field, Object value) {
        // 1. 优先尝试 AOT 生成的访问器（使用反射加载，避免直接依赖）
        try {
            Class<?> aotClass = Class.forName("com.dtc.framework.aot.runtime.AotReflectionUtils");
            java.lang.reflect.Method method = aotClass.getMethod("getAotFieldAccessor", Field.class);
            FieldAccessor aotAccessor = (FieldAccessor) method.invoke(null, field);
            if (aotAccessor != null) {
                aotAccessor.set(object, value);
                return;
            }
        } catch (Exception e) {
            // AOT 访问器不存在或加载失败，继续使用运行时生成
        }
        
               // 2. 使用运行时 ByteBuddy 生成
               FieldAccessor accessor = getFieldAccessor(field);
        accessor.set(object, value);
    }
    
    /**
     * 获取字段值（通过字段名）
     * 替代: Class.getDeclaredField(name).get(object)
     * 
     * @param object 对象
     * @param fieldName 字段名
     * @return 字段值
     */
    public static Object getField(Object object, String fieldName) {
        try {
            Field field = object.getClass().getDeclaredField(fieldName);
            return getField(object, field);
        } catch (NoSuchFieldException e) {
            throw new RuntimeException("Field not found: " + fieldName, e);
        }
    }
    
    /**
     * 设置字段值（通过字段名）
     * 替代: Class.getDeclaredField(name).set(object, value)
     * 
     * @param object 对象
     * @param fieldName 字段名
     * @param value 值
     */
    public static void setField(Object object, String fieldName, Object value) {
        try {
            Field field = object.getClass().getDeclaredField(fieldName);
            setField(object, field, value);
        } catch (NoSuchFieldException e) {
            throw new RuntimeException("Field not found: " + fieldName, e);
        }
    }
    
    // ==================== 方法调用相关 ====================
    
    /**
     * 调用方法
     * 替代: Method.invoke(object, args)
     * 
     * 优先使用 AOT 编译时生成的访问器，如果不存在则使用运行时 ByteBuddy 生成
     * 
     * @param object 对象
     * @param method 方法
     * @param args 参数
     * @return 返回值
     * @throws Throwable 方法执行异常
     */
    public static Object invokeMethod(Object object, Method method, Object... args) throws Throwable {
        // 1. 优先尝试 AOT 生成的访问器（使用反射加载，避免直接依赖）
        try {
            Class<?> aotClass = Class.forName("com.dtc.framework.aot.runtime.AotReflectionUtils");
            java.lang.reflect.Method aotMethod = aotClass.getMethod("getAotMethodInvoker", Method.class);
            MethodInvoker aotInvoker = (MethodInvoker) aotMethod.invoke(null, method);
            if (aotInvoker != null) {
                return aotInvoker.invoke(object, args);
            }
        } catch (Exception e) {
            // AOT 访问器不存在或加载失败，继续使用运行时生成
        }
        
               // 2. 使用运行时 ByteBuddy 生成
               MethodInvoker invoker = getMethodInvoker(method);
        return invoker.invoke(object, args);
    }
    
    /**
     * 调用方法（无参数）
     * 替代: Method.invoke(object)
     * 
     * @param object 对象
     * @param method 方法
     * @return 返回值
     */
    public static Object invokeMethod(Object object, Method method) throws Throwable {
        return invokeMethod(object, method, new Object[0]);
    }
    
    // ==================== 内部实现 ====================
    
           // 包私有方法，供测试使用
           BeanInstantiator getInstantiatorInternal(Class<?> clazz) {
               return instantiatorCache.computeIfAbsent(clazz, this::createInstantiator);
           }

           BeanInstantiator getInstantiatorInternal(Constructor<?> constructor) {
               return constructorCache.computeIfAbsent(constructor, this::createInstantiator);
           }

           FieldAccessor getFieldAccessorInternal(Field field) {
               return fieldAccessorCache.computeIfAbsent(field, this::createFieldAccessor);
           }

           MethodInvoker getMethodInvokerInternal(Method method) {
               return methodInvokerCache.computeIfAbsent(method, this::createMethodInvoker);
           }
           
           // 公共静态方法，供测试使用
           public static BeanInstantiator getInstantiator(Class<?> clazz) {
               return INSTANCE.getInstantiatorInternal(clazz);
           }
           
           public static BeanInstantiator getInstantiator(Constructor<?> constructor) {
               return INSTANCE.getInstantiatorInternal(constructor);
           }
           
           public static FieldAccessor getFieldAccessor(Field field) {
               return INSTANCE.getFieldAccessorInternal(field);
           }
           
           public static MethodInvoker getMethodInvoker(Method method) {
               return INSTANCE.getMethodInvokerInternal(method);
           }
    
    private BeanInstantiator createInstantiator(Class<?> beanClass) {
        try {
            if (beanClass.isInterface() || Modifier.isAbstract(beanClass.getModifiers())) {
                return null;
            }
            
            // 如果类不是 public，ByteBuddy 生成的类可能无法访问它，直接使用反射
            if (!Modifier.isPublic(beanClass.getModifiers())) {
                log.debug("Class {} is not public, using reflection fallback", beanClass.getName());
                return new ReflectionBeanInstantiator(beanClass);
            }
            
            return new ByteBuddy()
                    .subclass(BeanInstantiator.class)
                    .method(ElementMatchers.named("newInstance").and(ElementMatchers.takesArguments(0)))
                    .intercept(new Implementation() {
                        @Override
                        public ByteCodeAppender appender(Target implementationTarget) {
                            return (mv, context, instrumentedMethod) -> {
                                TypeDescription targetType = new TypeDescription.ForLoadedType(beanClass);
                                StackManipulation.Size size = new StackManipulation.Compound(
                                        new StackManipulation() {
                                            @Override
                                            public boolean isValid() { return true; }
                                            @Override
                                            public Size apply(MethodVisitor mv, Implementation.Context implementationContext) {
                                                mv.visitTypeInsn(Opcodes.NEW, targetType.getInternalName());
                                                mv.visitInsn(Opcodes.DUP);
                                                return new Size(2, 2);
                                            }
                                        },
                                        net.bytebuddy.implementation.bytecode.member.MethodInvocation.invoke(
                                                targetType.getDeclaredMethods()
                                                        .filter(ElementMatchers.isConstructor().and(ElementMatchers.takesArguments(0)))
                                                        .getOnly()
                                        ),
                                        MethodReturn.REFERENCE
                                ).apply(mv, context);
                                return new ByteCodeAppender.Size(size.getMaximalSize(), instrumentedMethod.getStackSize());
                            };
                        }
                        
                        @Override
                        public InstrumentedType prepare(InstrumentedType instrumentedType) {
                            return instrumentedType;
                        }
                    })
                    .make()
                    .load(beanClass.getClassLoader(), ClassLoadingStrategy.Default.INJECTION)
                    .getLoaded()
                    .getDeclaredConstructor()
                    .newInstance();
        } catch (Throwable e) {
            log.debug("Failed to generate ByteBuddy Instantiator for {}, falling back to reflection", beanClass.getName(), e);
            return new ReflectionBeanInstantiator(beanClass);
        }
    }
    
    private BeanInstantiator createInstantiator(Constructor<?> constructor) {
        try {
            // 使用反射 fallback，因为 ByteBuddy 的 withArgumentArray 不支持构造器参数数组
            // 对于有参构造器，直接使用反射实现
            return new ReflectionConstructorInstantiator(constructor);
        } catch (Throwable e) {
            log.debug("Failed to generate ByteBuddy Constructor Instantiator, falling back to reflection", e);
            return new ReflectionConstructorInstantiator(constructor);
        }
    }
    
    private FieldAccessor createFieldAccessor(Field field) {
        // 私有字段使用反射（ByteBuddy 无法直接访问）
        if (Modifier.isPrivate(field.getModifiers())) {
            return new ReflectionFieldAccessor(field);
        }
        
        Class<?> beanClass = field.getDeclaringClass();
        // 如果类不是 public，ByteBuddy 生成的类可能无法访问它，直接使用反射
        if (!Modifier.isPublic(beanClass.getModifiers())) {
            log.debug("Class {} is not public, using reflection fallback for field access", beanClass.getName());
            return new ReflectionFieldAccessor(field);
        }
        
        try {
            
            return new ByteBuddy()
                    .subclass(FieldAccessor.class)
                    .method(ElementMatchers.named("set"))
                    .intercept(new Implementation() {
                        @Override
                        public ByteCodeAppender appender(Target implementationTarget) {
                            return (mv, context, instrumentedMethod) -> {
                                StackManipulation.Size size = new StackManipulation.Compound(
                                        MethodVariableAccess.REFERENCE.loadFrom(1), // bean
                                        TypeCasting.to(new TypeDescription.ForLoadedType(beanClass)),
                                        MethodVariableAccess.REFERENCE.loadFrom(2), // value
                                        TypeCasting.to(new TypeDescription.ForLoadedType(field.getType())),
                                        FieldAccess.forField(new FieldDescription.ForLoadedField(field)).write(),
                                        MethodReturn.VOID
                                ).apply(mv, context);
                                return new ByteCodeAppender.Size(size.getMaximalSize(), instrumentedMethod.getStackSize());
                            };
                        }
                        
                        @Override
                        public InstrumentedType prepare(InstrumentedType instrumentedType) {
                            return instrumentedType;
                        }
                    })
                    .method(ElementMatchers.named("get"))
                    .intercept(new Implementation() {
                        @Override
                        public ByteCodeAppender appender(Target implementationTarget) {
                            return (mv, context, instrumentedMethod) -> {
                                StackManipulation.Size size = new StackManipulation.Compound(
                                        MethodVariableAccess.REFERENCE.loadFrom(1), // bean
                                        TypeCasting.to(new TypeDescription.ForLoadedType(beanClass)),
                                        FieldAccess.forField(new FieldDescription.ForLoadedField(field)).read(),
                                        Assigner.DEFAULT.assign(
                                                new TypeDescription.ForLoadedType(field.getType()).asGenericType(),
                                                new TypeDescription.ForLoadedType(Object.class).asGenericType(),
                                                Assigner.Typing.STATIC
                                        ),
                                        MethodReturn.REFERENCE
                                ).apply(mv, context);
                                return new ByteCodeAppender.Size(size.getMaximalSize(), instrumentedMethod.getStackSize());
                            };
                        }
                        
                        @Override
                        public InstrumentedType prepare(InstrumentedType instrumentedType) {
                            return instrumentedType;
                        }
                    })
                    .make()
                    .load(beanClass.getClassLoader(), ClassLoadingStrategy.Default.INJECTION)
                    .getLoaded()
                    .getDeclaredConstructor()
                    .newInstance();
        } catch (Throwable e) {
            log.debug("Failed to generate ByteBuddy FieldAccessor, falling back to reflection", e);
            return new ReflectionFieldAccessor(field);
        }
    }
    
    private MethodInvoker createMethodInvoker(Method method) {
        Class<?> declaringClass = method.getDeclaringClass();
        // 如果类不是 public，ByteBuddy 生成的类可能无法访问它，直接使用反射
        if (!Modifier.isPublic(declaringClass.getModifiers())) {
            log.debug("Class {} is not public, using reflection fallback for method invocation", declaringClass.getName());
            return new ReflectionMethodInvoker(method);
        }
        
        try {
            return new ByteBuddy()
                    .subclass(MethodInvoker.class)
                    .method(ElementMatchers.named("invoke"))
                    .intercept(MethodCall.invoke(method)
                            .onArgument(0)  // target
                            .withArgumentArrayElements(1))  // args from index 1
                    .make()
                    .load(method.getDeclaringClass().getClassLoader(), ClassLoadingStrategy.Default.INJECTION)
                    .getLoaded()
                    .getDeclaredConstructor()
                    .newInstance();
        } catch (Throwable e) {
            log.debug("Failed to generate ByteBuddy MethodInvoker, falling back to reflection", e);
            return new ReflectionMethodInvoker(method);
        }
    }
    
    // ==================== Fallback 实现 ====================
    
    private static class ReflectionBeanInstantiator implements BeanInstantiator {
        private final Constructor<?> constructor;
        
        public ReflectionBeanInstantiator(Class<?> beanClass) {
            try {
                this.constructor = beanClass.getDeclaredConstructor();
                this.constructor.setAccessible(true);
            } catch (NoSuchMethodException e) {
                throw new RuntimeException(e);
            }
        }
        
        @Override
        public Object newInstance() {
            try {
                return constructor.newInstance();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        
        @Override
        public Object newInstance(Object... args) {
            throw new UnsupportedOperationException("Use newInstance(Constructor, args) for parameterized constructors");
        }
    }
    
    /**
     * 支持参数的 Bean 实例化器接口
     */
    private interface ParameterizedBeanInstantiator extends BeanInstantiator {
        @Override
        Object newInstance(Object... args);
    }
    
    private static class ReflectionConstructorInstantiator implements ParameterizedBeanInstantiator {
        private final Constructor<?> constructor;
        
        public ReflectionConstructorInstantiator(Constructor<?> constructor) {
            this.constructor = constructor;
            this.constructor.setAccessible(true);
        }
        
        @Override
        public Object newInstance() {
            throw new UnsupportedOperationException("Constructor requires arguments");
        }
        
        @Override
        public Object newInstance(Object... args) {
            try {
                return constructor.newInstance(args);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }
    
    private static class ReflectionFieldAccessor implements FieldAccessor {
        private final Field field;
        
        public ReflectionFieldAccessor(Field field) {
            this.field = field;
            this.field.setAccessible(true);
        }
        
        @Override
        public void set(Object bean, Object value) {
            try {
                field.set(bean, value);
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        }
        
        @Override
        public Object get(Object bean) {
            try {
                return field.get(bean);
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        }
    }
    
    private static class ReflectionMethodInvoker implements MethodInvoker {
        private final Method method;
        
        public ReflectionMethodInvoker(Method method) {
            this.method = method;
            this.method.setAccessible(true);
        }
        
        @Override
        public Object invoke(Object target, Object... args) throws Throwable {
            return method.invoke(target, args);
        }
    }
}

