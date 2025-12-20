# AOP 重构计划：统一拦截器模型

## 📋 目标

重构 AOP 实现，建立统一的拦截器模型，支持：

- ✅ **编译期增强**：注解处理器在编译期生成代理类（无反射、无 CGLIB、无 JDK Proxy）
- ✅ **运行期增强**：ByteBuddy 字节码增强作为兜底方案
- ✅ **显式优先级和顺序控制**：支持 `@Order` 和 `@Priority` 注解
- ✅ **统一拦截器模型**：所有拦截器实现统一的接口

## 🏗️ 架构设计

### 1. 统一拦截器模型

```java
// 核心接口层次
Advice (标记接口)
  └── Interceptor (拦截器基接口)
      ├── MethodInterceptor (方法拦截器)
      ├── ConstructorInterceptor (构造器拦截器)
      └── FieldInterceptor (字段拦截器)

Advisor (顾问接口)
  ├── PointcutAdvisor (切点顾问)
  └── IntroductionAdvisor (引入顾问)

// 优先级和顺序
@Order(int value)          // Spring 风格
@Priority(int value)      // JSR-250 风格
@InterceptOrder(int value) // 自定义顺序
```

### 2. 编译期 AOP 实现

**特点：**

- 注解处理器在编译期扫描 `@Aspect` 和拦截器注解
- 生成代理类源码（`.java` 文件）
- 运行时直接使用生成的类，无需反射或动态代理

**生成代码示例：**

```java
// 编译期生成：UserService$Proxy.java
public class UserService$Proxy extends UserService {
    private final UserService target;
    private final InterceptorChain chain;

    public UserService$Proxy(UserService target, InterceptorChain chain) {
        this.target = target;
        this.chain = chain;
    }

    @Override
    public void save(User user) {
        MethodInvocation invocation = new MethodInvocation(
            target, "save", new Object[]{user}, chain
        );
        invocation.proceed();
    }
}
```

### 3. 运行期 AOP 实现（兜底）

**特点：**

- 当编译期代理类不存在时，使用 ByteBuddy 动态生成
- 支持所有编译期特性
- 性能略低于编译期，但功能完整

### 4. 优先级和顺序控制

```java
@Order(1)  // 数字越小，优先级越高
public class TransactionInterceptor implements MethodInterceptor {
    // ...
}

@Order(2)
public class LoggingInterceptor implements MethodInterceptor {
    // ...
}

// 执行顺序：TransactionInterceptor -> LoggingInterceptor -> 目标方法
```

## 📦 实现步骤

### Phase 1: 统一拦截器模型

#### 1.1 定义核心接口

```java
// net-framework/net-aop/src/main/java/com/dtc/framework/aop/
package com.dtc.framework.aop;

/**
 * 拦截器基接口
 */
public interface Interceptor extends Advice {
    /**
     * 获取拦截器优先级（数字越小，优先级越高）
     */
    default int getOrder() {
        Order order = this.getClass().getAnnotation(Order.class);
        if (order != null) {
            return order.value();
        }
        Priority priority = this.getClass().getAnnotation(Priority.class);
        if (priority != null) {
            return priority.value();
        }
        return Ordered.LOWEST_PRECEDENCE;
    }
}

/**
 * 方法拦截器
 */
public interface MethodInterceptor extends Interceptor {
    Object invoke(MethodInvocation invocation) throws Throwable;
}

/**
 * 方法调用接口
 */
public interface MethodInvocation {
    Method getMethod();
    Object[] getArguments();
    Object getThis();
    Object proceed() throws Throwable;
}
```

#### 1.2 拦截器链实现

```java
public class InterceptorChain {
    private final List<MethodInterceptor> interceptors;
    private final Object target;
    private final Method method;
    private final Object[] arguments;

    public Object proceed(int index) throws Throwable {
        if (index >= interceptors.size()) {
            // 调用目标方法
            return method.invoke(target, arguments);
        }

        MethodInterceptor interceptor = interceptors.get(index);
        return interceptor.invoke(new ChainMethodInvocation(this, index));
    }
}
```

### Phase 2: 编译期 AOP 注解处理器

#### 2.1 注解处理器

```java
// net-framework/net-aot/src/main/java/com/dtc/framework/aot/processor/AopProxyProcessor.java
@SupportedAnnotationTypes({
    "com.dtc.framework.aop.annotation.Aspect",
    "com.dtc.annotations.transaction.Transactional",
    "com.dtc.annotations.transaction.DistributedTransactional"
})
@SupportedSourceVersion(SourceVersion.RELEASE_17)
public class AopProxyProcessor extends AbstractProcessor {

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        // 1. 扫描需要代理的类
        Set<TypeElement> proxyTargets = findProxyTargets(roundEnv);

        // 2. 为每个目标类生成代理类
        for (TypeElement target : proxyTargets) {
            generateProxyClass(target, roundEnv);
        }

        return true;
    }

    private void generateProxyClass(TypeElement target, RoundEnvironment roundEnv) {
        // 生成代理类源码
        String proxyClassName = target.getQualifiedName() + "$Proxy";
        JavaFileObject file = filer.createSourceFile(proxyClassName);

        try (Writer writer = file.openWriter()) {
            generateProxyCode(writer, target, roundEnv);
        }
    }
}
```

#### 2.2 代理类生成逻辑

```java
private void generateProxyCode(Writer writer, TypeElement target, RoundEnvironment roundEnv) {
    // 1. 生成类声明
    writer.write("package " + getPackage(target) + ";\n");
    writer.write("public class " + target.getSimpleName() + "$Proxy extends " + target.getSimpleName() + " {\n");

    // 2. 生成字段
    writer.write("    private final " + target.getSimpleName() + " target;\n");
    writer.write("    private final InterceptorChain chain;\n");

    // 3. 生成构造函数
    writer.write("    public " + target.getSimpleName() + "$Proxy(" +
                 target.getSimpleName() + " target, InterceptorChain chain) {\n");
    writer.write("        super();\n");
    writer.write("        this.target = target;\n");
    writer.write("        this.chain = chain;\n");
    writer.write("    }\n");

    // 4. 为每个需要拦截的方法生成代理方法
    for (ExecutableElement method : getInterceptableMethods(target, roundEnv)) {
        generateProxyMethod(writer, method);
    }

    writer.write("}\n");
}
```

### Phase 3: 运行期 AOP 改进

#### 3.1 代理工厂改进

```java
public class DefaultAopProxyFactory implements AopProxyFactory {

    @Override
    public AopProxy createAopProxy(AdvisedSupport config) {
        // 1. 优先使用编译期生成的代理类
        Class<?> compiledProxy = findCompiledProxy(config.getTargetClass());
        if (compiledProxy != null) {
            return new CompiledAopProxy(compiledProxy, config);
        }

        // 2. 兜底：使用 ByteBuddy 动态生成
        return new ByteBuddyAopProxy(config);
    }

    private Class<?> findCompiledProxy(Class<?> targetClass) {
        String proxyClassName = targetClass.getName() + "$Proxy";
        try {
            return Class.forName(proxyClassName);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }
}
```

#### 3.2 编译期代理实现

```java
public class CompiledAopProxy implements AopProxy {
    private final Class<?> proxyClass;
    private final AdvisedSupport config;

    @Override
    public Object getProxy() {
        try {
            // 创建拦截器链
            InterceptorChain chain = buildInterceptorChain(config);

            // 使用编译期生成的代理类
            Constructor<?> constructor = proxyClass.getConstructor(
                config.getTargetClass(),
                InterceptorChain.class
            );
            return constructor.newInstance(
                config.getTargetSource().getTarget(),
                chain
            );
        } catch (Exception e) {
            throw new RuntimeException("Failed to create compiled proxy", e);
        }
    }
}
```

### Phase 4: 优先级和顺序控制

#### 4.1 拦截器排序

```java
public class InterceptorRegistry {
    private final List<MethodInterceptor> interceptors = new ArrayList<>();

    public void register(MethodInterceptor interceptor) {
        interceptors.add(interceptor);
        // 按优先级排序
        interceptors.sort(Comparator.comparingInt(MethodInterceptor::getOrder));
    }

    public List<MethodInterceptor> getInterceptors() {
        return Collections.unmodifiableList(interceptors);
    }
}
```

#### 4.2 在 AopProxyPostProcessor 中应用

```java
@Override
public Object postProcessAfterInitialization(Object bean, String beanName) {
    // 查找所有匹配的拦截器
    List<MethodInterceptor> interceptors = findInterceptors(bean.getClass());

    // 按优先级排序
    interceptors.sort(Comparator.comparingInt(MethodInterceptor::getOrder));

    // 创建拦截器链
    InterceptorChain chain = new InterceptorChain(interceptors, bean);

    // 创建代理
    return createProxy(bean, chain);
}
```

## 🔄 迁移计划

### Step 1: 创建新接口（向后兼容）

保持现有接口，添加新接口：

- `com.dtc.framework.aop.Interceptor` (新)
- `com.dtc.framework.aop.MethodInterceptor` (保持，实现新接口)

### Step 2: 重构现有拦截器

```java
// 旧代码
public class SmartTransactionInterceptor {
    public Object invoke(Object invocation) { ... }
}

// 新代码
@Order(1)
public class SmartTransactionInterceptor implements MethodInterceptor {
    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        // 使用新的 MethodInvocation 接口
    }
}
```

### Step 3: 更新 DefaultBinder

```java
@Override
public void bindInterceptor(Matcher classMatcher, Matcher methodMatcher, Object... interceptors) {
    for (Object interceptor : interceptors) {
        // 转换为统一的 MethodInterceptor
        MethodInterceptor methodInterceptor = adaptInterceptor(interceptor);

        // 注册到拦截器注册表
        interceptorRegistry.register(methodInterceptor, classMatcher, methodMatcher);
    }
}
```

## 📊 性能对比

| 方案             | 启动时间     | 运行时性能       | 内存占用 |
| ---------------- | ------------ | ---------------- | -------- |
| 编译期 AOP       | 快（无反射） | 最优（直接调用） | 低       |
| 运行期 ByteBuddy | 中等         | 良好             | 中等     |
| JDK Proxy        | 快           | 中等             | 低       |
| CGLIB            | 慢           | 良好             | 高       |

## ✅ 验收标准

1. ✅ 所有拦截器实现统一的 `MethodInterceptor` 接口
2. ✅ 编译期生成的代理类可以直接使用，无需反射
3. ✅ 运行期 ByteBuddy 作为兜底方案，功能完整
4. ✅ 支持 `@Order` 和 `@Priority` 控制拦截器顺序
5. ✅ 向后兼容现有代码
6. ✅ 性能测试通过（编译期 AOP 性能优于运行期）

## 🚀 实施优先级

1. **P0**: 统一拦截器模型接口
2. **P0**: 运行期 AOP 改进（ByteBuddy）
3. **P1**: 编译期 AOP 注解处理器
4. **P1**: 优先级和顺序控制
5. **P2**: 性能优化和测试
