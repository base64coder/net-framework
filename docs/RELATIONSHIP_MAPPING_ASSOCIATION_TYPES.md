# 关系映射关联方式说明

## 📋 概述

本文档说明框架中关系映射注解支持的关联方式，回答"关系表是否必须通过外键关联才能使用这些注解"的问题。

**最后更新**: 2025.12.17 (添加 `useForeignKey` 属性，默认使用中间表关联)

---

## 🔍 关联方式总结

**答案：不是所有关系都必须通过外键关联，不同的关系类型支持不同的关联方式。**

**重要更新**：所有关系映射注解现在都支持 `useForeignKey()` 属性：

- **默认值**: `false`（使用中间表关联）
- **设置为 `true`**: 使用外键关联
- 当 `useForeignKey=false` 时，必须配置 `joinTable`、`joinSelfColumn`、`joinTargetColumn`

### 1. `@OneToOne` - 一对一关系

**支持两种关联方式**：

#### 方式一：外键关联（`useForeignKey=true`）

```java
@OneToOne(
    selfField = "id",           // 当前实体的关联字段（通常是主键）
    targetField = "userId",     // 目标实体的关联字段（外键）
    targetTable = "user_profiles",
    useForeignKey = true       // 使用外键关联
)
private UserProfile profile;
```

**实现逻辑**（`DefaultRelationHandler.handleOneToOne()` 第 78-92 行）：

```java
// 否则使用外键关联
String sql = String.format("SELECT * FROM %s WHERE %s = ?",
    targetTable, targetMetadata.getColumnName(targetField));
```

**数据库结构**：

```sql
-- users 表
CREATE TABLE users (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100)
);

-- user_profiles 表（包含外键）
CREATE TABLE user_profiles (
    id BIGINT PRIMARY KEY,
    user_id BIGINT,  -- 外键，关联 users.id
    bio TEXT,
    FOREIGN KEY (user_id) REFERENCES users(id)
);
```

#### 方式二：中间表关联（默认，`useForeignKey=false`）

```java
@OneToOne(
    selfField = "id",
    targetField = "id",
    targetTable = "user_profiles",
    useForeignKey = false,                 // 使用中间表关联（默认值）
    joinTable = "user_profile_links",      // 中间表（必需）
    joinSelfColumn = "user_id",            // 中间表关联当前表的字段（必需）
    joinTargetColumn = "profile_id"        // 中间表关联目标表的字段（必需）
)
private UserProfile profile;
```

**实现状态**：

- ✅ 注解支持（`@OneToOne` 定义了 `useForeignKey`、`joinTable`、`joinSelfColumn`、`joinTargetColumn`）
- ✅ **已完全实现**（`handleOneToOneViaJoinTable()` 已实现）

**数据库结构**：

```sql
-- users 表
CREATE TABLE users (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100)
);

-- user_profiles 表（不包含外键）
CREATE TABLE user_profiles (
    id BIGINT PRIMARY KEY,
    bio TEXT
);

-- 中间表
CREATE TABLE user_profile_links (
    user_id BIGINT,
    profile_id BIGINT,
    PRIMARY KEY (user_id, profile_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (profile_id) REFERENCES user_profiles(id)
);
```

---

### 2. `@OneToMany` - 一对多关系

**支持两种关联方式**：

#### 方式一：外键关联（`useForeignKey=true`）

```java
@OneToMany(
    selfField = "id",           // 当前实体的主键
    targetField = "userId",     // 目标实体的外键字段
    targetTable = "orders",
    useForeignKey = true        // 使用外键关联
)
private List<Order> orders;
```

**数据库结构**：

```sql
-- users 表
CREATE TABLE users (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100)
);

-- orders 表（包含外键）
CREATE TABLE orders (
    id BIGINT PRIMARY KEY,
    user_id BIGINT,  -- 外键，关联 users.id
    amount DECIMAL(10,2),
    FOREIGN KEY (user_id) REFERENCES users(id)
);
```

#### 方式二：中间表关联（默认，`useForeignKey=false`）

```java
@OneToMany(
    selfField = "id",
    targetField = "id",
    targetTable = "orders",
    useForeignKey = false,              // 使用中间表关联（默认值）
    joinTable = "user_order_links",      // 中间表（必需）
    joinSelfColumn = "user_id",          // 中间表关联当前表的字段（必需）
    joinTargetColumn = "order_id"         // 中间表关联目标表的字段（必需）
)
private List<Order> orders;
```

**数据库结构**：

```sql
-- users 表
CREATE TABLE users (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100)
);

-- orders 表（不包含外键）
CREATE TABLE orders (
    id BIGINT PRIMARY KEY,
    amount DECIMAL(10,2)
);

-- 中间表
CREATE TABLE user_order_links (
    user_id BIGINT,
    order_id BIGINT,
    PRIMARY KEY (user_id, order_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (order_id) REFERENCES orders(id)
);
```

---

### 3. `@ManyToOne` - 多对一关系

**支持两种关联方式**：

#### 方式一：外键关联（`useForeignKey=true`）

```java
@ManyToOne(
    selfField = "userId",       // 当前实体的外键字段（必需）
    targetField = "id",         // 目标实体的主键（默认）
    targetTable = "users",
    useForeignKey = true        // 使用外键关联
)
private User user;
```

**数据库结构**：

```sql
-- users 表
CREATE TABLE users (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100)
);

-- orders 表（包含外键）
CREATE TABLE orders (
    id BIGINT PRIMARY KEY,
    user_id BIGINT,  -- 外键，关联 users.id
    amount DECIMAL(10,2),
    FOREIGN KEY (user_id) REFERENCES users(id)
);
```

#### 方式二：中间表关联（默认，`useForeignKey=false`）

```java
@ManyToOne(
    selfField = "id",                    // 当前实体的主键
    targetField = "id",                  // 目标实体的主键
    targetTable = "users",
    useForeignKey = false,               // 使用中间表关联（默认值）
    joinTable = "order_user_links",      // 中间表（必需）
    joinSelfColumn = "order_id",         // 中间表关联当前表的字段（必需）
    joinTargetColumn = "user_id"         // 中间表关联目标表的字段（必需）
)
private User user;
```

**数据库结构**：

```sql
-- users 表
CREATE TABLE users (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100)
);

-- orders 表（不包含外键）
CREATE TABLE orders (
    id BIGINT PRIMARY KEY,
    amount DECIMAL(10,2)
);

-- 中间表
CREATE TABLE order_user_links (
    order_id BIGINT,
    user_id BIGINT,
    PRIMARY KEY (order_id, user_id),
    FOREIGN KEY (order_id) REFERENCES orders(id),
    FOREIGN KEY (user_id) REFERENCES users(id)
);
```

---

### 4. `@ManyToMany` - 多对多关系

**必须使用中间表**（不是直接外键关联）：

```java
@ManyToMany(
    selfField = "id",                    // 当前实体的主键
    targetField = "id",                  // 目标实体的主键
    targetTable = "roles",
    joinTable = "user_roles",            // 中间表（必需）
    joinSelfColumn = "user_id",          // 中间表关联当前表的字段（必需）
    joinTargetColumn = "role_id"         // 中间表关联目标表的字段（必需）
)
private Set<Role> roles;
```

**实现逻辑**（`DefaultRelationHandler.handleManyToMany()` 第 219-234 行）：

```java
// 通过连接表查询多对多关联
String sql = String.format(
    "SELECT t.* FROM %s t " +
    "INNER JOIN %s j ON t.%s = j.%s " +
    "WHERE j.%s = ?",
    targetTable, joinTable, targetColumn, joinTargetColumn, joinSelfColumn);
```

**数据库结构**：

```sql
-- users 表
CREATE TABLE users (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100)
);

-- roles 表
CREATE TABLE roles (
    id BIGINT PRIMARY KEY,
    name VARCHAR(50)
);

-- 中间表（必需）
CREATE TABLE user_roles (
    user_id BIGINT,
    role_id BIGINT,
    PRIMARY KEY (user_id, role_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (role_id) REFERENCES roles(id)
);
```

**说明**：

- **必须使用中间表**，不能直接通过外键关联
- 中间表包含两个外键，分别指向两个实体表
- `joinTable`、`joinSelfColumn`、`joinTargetColumn` 都是**必需**的

---

## 📊 关联方式对比表

| 关系类型      | 外键关联（`useForeignKey=true`） | 中间表关联（`useForeignKey=false`，默认） | 说明                 |
| ------------- | -------------------------------- | ----------------------------------------- | -------------------- |
| `@OneToOne`   | ✅ 支持                          | ✅ 支持（默认）                           | 可以选择外键或中间表 |
| `@OneToMany`  | ✅ 支持                          | ✅ 支持（默认）                           | 可以选择外键或中间表 |
| `@ManyToOne`  | ✅ 支持                          | ✅ 支持（默认）                           | 可以选择外键或中间表 |
| `@ManyToMany` | ❌ 不支持                        | ✅ 支持（必需）                           | 必须使用中间表       |

---

## 🎯 关键点总结

### 1. 外键关联 vs 中间表关联

**外键关联**：

- 一个表包含指向另一个表的外键字段
- 适用于 `@OneToOne`、`@OneToMany`、`@ManyToOne`
- 关系信息存储在一方表中

**中间表关联**：

- 使用独立的中间表存储关系信息
- 中间表包含两个外键，分别指向两个实体表
- 适用于 `@ManyToMany`（必需）和 `@OneToOne`（可选）

### 2. 外键字段的位置

- **`@OneToMany`**：外键在**目标表**（多的一方）
- **`@ManyToOne`**：外键在**当前表**（多的一方）
- **`@OneToOne`**：外键可以在**目标表**或通过**中间表**

### 3. 实现状态

| 功能                     | 状态      | 说明                                     |
| ------------------------ | --------- | ---------------------------------------- |
| `@OneToOne` 外键关联     | ✅ 已实现 | `useForeignKey=true`                     |
| `@OneToOne` 中间表关联   | ✅ 已实现 | `useForeignKey=false`（默认）            |
| `@OneToMany` 外键关联    | ✅ 已实现 | `useForeignKey=true`                     |
| `@OneToMany` 中间表关联  | ✅ 已实现 | `useForeignKey=false`（默认）            |
| `@ManyToOne` 外键关联    | ✅ 已实现 | `useForeignKey=true`                     |
| `@ManyToOne` 中间表关联  | ✅ 已实现 | `useForeignKey=false`（默认）            |
| `@ManyToMany` 中间表关联 | ✅ 已实现 | 必须使用中间表（`useForeignKey` 不适用） |

---

## 🔧 使用建议

### 1. `useForeignKey` 属性

- **默认值**: `false`（使用中间表关联）
- **设置为 `true`**: 使用外键关联
- **当 `useForeignKey=false` 时**：必须配置 `joinTable`、`joinSelfColumn`、`joinTargetColumn`

### 2. `@OneToOne` 选择

- **外键关联**（`useForeignKey=true`）：性能更好，适合大多数场景
- **中间表关联**（`useForeignKey=false`，默认）：适合需要解耦或特殊业务场景

### 3. `@OneToMany` / `@ManyToOne`

- **外键关联**（`useForeignKey=true`）：性能更好，传统方式
- **中间表关联**（`useForeignKey=false`，默认）：适合需要解耦的场景

### 4. `@ManyToMany`

- 必须使用中间表（`useForeignKey` 属性不适用）
- 确保中间表已创建，包含两个外键字段

---

## 📝 代码位置

- **实现类**: `core/src/main/java/com/dtc/core/persistence/impl/DefaultRelationHandler.java`
- **注解定义**: `net-framework/net-annotations/src/main/java/com/dtc/annotations/persistence/`

---

_最后更新: 2025.12.17_
