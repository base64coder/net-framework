# IoC 容器迁移计划：删除 core/framework/ioc

## 执行摘要

本文档分析 `core/framework/ioc` 和 `net-framework/net-beans` 两个 IoC 容器实现的差异，识别需要迁移的优秀代码，并制定删除计划。

---

## 1. 使用情况分析

### core/framework/ioc 使用情况

- ✅ **仅在测试代码中使用**（`core/src/test/java/com/dtc/core/framework/ioc/test/`）
- ❌ **未在生产代码中使用**
- ✅ **可以安全删除**（删除后需要更新测试代码）

### net-framework/net-beans 使用情况

- ✅ **被广泛使用**：
  - `net-context` - 应用上下文
  - `net-web` - Web 框架
  - `net-persistent` - 持久化框架
  - `net-aot` - AOT 编译支持
- ✅ **功能更完善**，包含：
  - ByteBuddy 字节码增强
  - 类型转换服务
  - 表达式解析
  - 环境变量支持
  - Module 系统（Guice 兼容）

---

## 2. 功能对比分析

### 2.1 核心功能对比

| 功能           | core/framework/ioc | net-framework/net-beans | 说明                         |
| -------------- | ------------------ | ----------------------- | ---------------------------- |
| Bean 定义      | ✅                 | ✅                      | 基本相同                     |
| 依赖注入       | ✅                 | ✅                      | net-beans 支持更多注入方式   |
| 循环依赖处理   | ✅ 三级缓存        | ✅ 三级缓存             | 相同                         |
| 生命周期管理   | ✅                 | ✅                      | 相同                         |
| AOP 支持       | ⚠️ 简单实现        | ✅ 完整实现             | net-beans 更完善             |
| 条件装配       | ✅                 | ✅                      | 相同                         |
| 事件机制       | ✅                 | ✅                      | 相同                         |
| 类型转换       | ❌                 | ✅                      | net-beans 独有               |
| 表达式解析     | ❌                 | ✅                      | net-beans 独有               |
| 环境变量       | ❌                 | ✅                      | net-beans 独有               |
| Module 系统    | ❌                 | ✅                      | net-beans 独有（Guice 兼容） |
| ByteBuddy 增强 | ❌                 | ✅                      | net-beans 独有               |

### 2.2 代码质量对比

#### core/framework/ioc 的优势

1. **循环依赖检测机制更详细**

   - 使用 `ThreadLocal<List<String>> creationPath` 记录创建路径
   - 有深度限制（MAX_CIRCULAR_DEPENDENCY_DEPTH = 50）
   - 提供详细的循环依赖警告信息

2. **ClassScanner 实现更简单直接**
   - 使用文件系统扫描
   - 代码简洁，易于理解

#### net-framework/net-beans 的优势

1. **功能更全面**

   - 支持 ByteBuddy 字节码增强
   - 类型转换服务（ConversionService）
   - 表达式解析（ExpressionParser）
   - 环境变量支持（Environment）

2. **性能优化**

   - 使用 ByteBuddy 生成访问器，减少反射调用
   - 注入元数据缓存（injectionMetadataCache）

3. **扩展性更好**
   - Module 系统支持
   - 可解析依赖注册（resolvableDependencies）
   - 值解析器链（embeddedValueResolvers）

---

## 3. 需要迁移的优秀代码

### 3.1 循环依赖检测机制

**位置：** `core/framework/ioc/factory/DefaultListableBeanFactory.java:43-47, 138-174`

**优秀特性：**

- 使用 `ThreadLocal<List<String>> creationPath` 记录 Bean 创建路径
- 提供详细的循环依赖警告信息
- 有深度限制防止无限递归

**迁移方案：**

```java
// 需要添加到 net-framework/net-beans/src/main/java/com/dtc/framework/beans/factory/support/DefaultListableBeanFactory.java

// 1. 添加字段
// 循环依赖检测：记录创建路径（用于警告和调试）
private final ThreadLocal<List<String>> creationPath = ThreadLocal.withInitial(ArrayList::new);

// 循环依赖深度限制（防止无限递归）
private static final int MAX_CIRCULAR_DEPENDENCY_DEPTH = 50;

// 2. 修改 doGetBean 方法
protected Object doGetBean(String beanName) {
    // 1. 尝试从缓存获取
    Object sharedInstance = getSingleton(beanName);
    if (sharedInstance != null) {
        return sharedInstance;
    }

    BeanDefinition bd = beanDefinitionMap.get(beanName);
    if (bd == null) {
        throw new BeansException("No bean named '" + beanName + "' available");
    }

    // ✅ 添加循环依赖检测
    List<String> path = creationPath.get();
    if (path.contains(beanName)) {
        // 检测到循环依赖
        path.add(beanName);
        String circularPath = String.join(" -> ", path);
        log.warn("Circular dependency detected: {}", circularPath);

        // 检查深度限制
        if (path.size() > MAX_CIRCULAR_DEPENDENCY_DEPTH) {
            throw new BeanCreationException(beanName,
                "Circular dependency depth exceeded maximum limit (" + MAX_CIRCULAR_DEPENDENCY_DEPTH + "): " + circularPath);
        }
    } else {
        path.add(beanName);
    }

    try {
        // 2. 创建 Bean
        if (bd.isSingleton()) {
            return getSingleton(beanName, () -> {
                try {
                    return createBean(beanName, bd);
                } catch (Exception e) {
                    throw new BeanCreationException(beanName, "Creation failed", e);
                }
            });
        } else {
            return createBean(beanName, bd);
        }
    } finally {
        // ✅ 清理创建路径
        path.remove(path.size() - 1);
        if (path.isEmpty()) {
            creationPath.remove();
        }
    }
}
```

### 3.2 isCreatingBean 方法

**位置：** `core/framework/ioc/factory/DefaultListableBeanFactory.java:425-440`

**功能：** 检查是否正在创建指定类型的 Bean，用于检测构造器注入的循环依赖

**迁移方案：**

```java
// 添加到 DefaultListableBeanFactory
/**
 * 检查是否正在创建指定类型的 Bean
 * 用于检测构造器注入的循环依赖
 */
private boolean isCreatingBean(Class<?> beanType) {
    List<String> path = creationPath.get();
    if (path.isEmpty()) {
        return false;
    }

    // 检查创建路径中是否有该类型的 Bean
    for (String beanName : path) {
        BeanDefinition bd = beanDefinitionMap.get(beanName);
        if (bd != null && bd.getBeanClass() != null && beanType.isAssignableFrom(bd.getBeanClass())) {
            return true;
        }
    }

    return false;
}
```

### 3.3 ClassScanner 实现（可选）

**位置：** `core/framework/ioc/utils/ClassScanner.java`

**说明：** net-framework 已经有 ClassScanner 实现，但 core 的实现更简单。如果 net-framework 的实现有问题，可以考虑迁移。

**建议：** 先检查 net-framework 的 ClassScanner 是否满足需求，如果满足则不需要迁移。

---

## 4. 迁移实施步骤

### 步骤 1：迁移循环依赖检测机制 ✅ **已完成**

1. ✅ 在 `net-framework/net-beans/src/main/java/com/dtc/framework/beans/factory/support/DefaultListableBeanFactory.java` 中已添加：

   - ✅ `creationPath` 字段（第 62-63 行）
   - ✅ `MAX_CIRCULAR_DEPENDENCY_DEPTH` 常量（第 66 行）
   - ✅ 修改 `doGetBean` 方法添加循环依赖检测（第 150-200 行）
   - ✅ 添加 `isCreatingBean` 方法（第 656-670 行）

2. ⚠️ **待执行**：运行测试确保功能正常

### 步骤 2：更新测试代码

1. 将 `core/src/test/java/com/dtc/core/framework/ioc/test/` 中的测试迁移到使用 `net-framework/net-beans`
2. 更新 import 语句
3. 运行测试确保通过

### 步骤 3：删除 core/framework/ioc

1. 删除目录：`core/src/main/java/com/dtc/core/framework/ioc/`
2. 删除测试目录：`core/src/test/java/com/dtc/core/framework/ioc/`
3. 检查是否有其他引用（已确认无生产代码引用）

### 步骤 4：验证

1. 运行所有测试
2. 检查编译是否通过
3. 验证功能是否正常

---

## 5. 风险评估

### 低风险

- ✅ core/framework/ioc 未在生产代码中使用
- ✅ net-framework/net-beans 功能更完善
- ✅ 迁移的代码是增强功能，不会破坏现有功能

### 注意事项

- ⚠️ 需要确保测试代码迁移正确
- ⚠️ 需要验证循环依赖检测不影响现有功能

---

## 6. 迁移检查清单

- [x] 迁移循环依赖检测机制到 net-framework/net-beans ✅ **已完成**
- [x] 添加 `isCreatingBean` 方法 ✅ **已完成**
- [ ] 运行 net-framework 的测试确保通过
- [ ] 迁移 core 的测试代码到使用 net-framework
- [ ] 更新所有 import 语句
- [ ] 删除 core/framework/ioc 目录
- [ ] 删除 core 的测试目录
- [ ] 运行完整测试套件
- [ ] 验证编译通过
- [x] 更新文档 ✅ **已完成**

---

## 7. 代码迁移示例

### 7.1 完整的循环依赖检测代码

```java
// 添加到 DefaultListableBeanFactory.java

// 字段声明（在类的字段区域）
// 循环依赖检测：记录创建路径（用于警告和调试）
private final ThreadLocal<List<String>> creationPath = ThreadLocal.withInitial(ArrayList::new);

// 循环依赖深度限制（防止无限递归）
private static final int MAX_CIRCULAR_DEPENDENCY_DEPTH = 50;

// 修改 doGetBean 方法（完整版本）
protected Object doGetBean(String beanName) {
    // 1. 尝试从缓存获取
    Object sharedInstance = getSingleton(beanName);
    if (sharedInstance != null) {
        return sharedInstance;
    }

    BeanDefinition bd = beanDefinitionMap.get(beanName);
    if (bd == null) {
        throw new BeansException("No bean named '" + beanName + "' available");
    }

    // 循环依赖检测
    List<String> path = creationPath.get();
    if (path.contains(beanName)) {
        // 检测到循环依赖
        path.add(beanName);
        String circularPath = String.join(" -> ", path);
        log.warn("Circular dependency detected: {}", circularPath);

        // 检查深度限制
        if (path.size() > MAX_CIRCULAR_DEPENDENCY_DEPTH) {
            throw new BeanCreationException(beanName,
                "Circular dependency depth exceeded maximum limit (" + MAX_CIRCULAR_DEPENDENCY_DEPTH + "): " + circularPath);
        }
    } else {
        path.add(beanName);
    }

    try {
        // 2. 创建 Bean
        if (bd.isSingleton()) {
            return getSingleton(beanName, () -> {
                try {
                    return createBean(beanName, bd);
                } catch (Exception e) {
                    throw new BeanCreationException(beanName, "Creation failed", e);
                }
            });
        } else {
            return createBean(beanName, bd);
        }
    } finally {
        // 清理创建路径
        path.remove(path.size() - 1);
        if (path.isEmpty()) {
            creationPath.remove();
        }
    }
}

// 添加 isCreatingBean 方法
/**
 * 检查是否正在创建指定类型的 Bean
 * 用于检测构造器注入的循环依赖
 */
private boolean isCreatingBean(Class<?> beanType) {
    List<String> path = creationPath.get();
    if (path.isEmpty()) {
        return false;
    }

    // 检查创建路径中是否有该类型的 Bean
    for (String beanName : path) {
        BeanDefinition bd = beanDefinitionMap.get(beanName);
        if (bd != null && bd.getBeanClass() != null && beanType.isAssignableFrom(bd.getBeanClass())) {
            return true;
        }
    }

    return false;
}
```

---

## 8. 总结

### 结论

- ✅ **可以安全删除** `core/framework/ioc`
- ✅ **需要迁移** 循环依赖检测机制到 `net-framework/net-beans`
- ✅ **net-framework/net-beans** 功能更完善，是更好的选择

### 迁移收益

1. 统一 IoC 容器实现，减少维护成本
2. 增强循环依赖检测能力
3. 保持 net-framework 的完整功能

### 下一步

按照迁移步骤执行，优先迁移循环依赖检测机制，然后删除 core/framework/ioc。

---

_文档版本：1.0_
_创建时间：2024 年_
