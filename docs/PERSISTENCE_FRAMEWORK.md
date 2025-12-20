# 持久层框架设计文档

## 📋 概述

参考 MyBatis-Flex 和 Hibernate ORM，实现了一个轻量级的持久层框架，支持实体映射和关联关系（OneToOne、OneToMany、ManyToOne、ManyToMany）。

## 🏗️ 核心组件

### 1. 注解模块（persistence-annotations）

#### 基础注解

- **@Table** - 标识实体类对应的数据库表
- **@Column** - 标识实体属性对应的数据库列
- **@Id** - 标识主键字段，支持多种生成策略

#### 关联关系注解

- **@OneToOne** - 一对一关联
- **@OneToMany** - 一对多关联
- **@ManyToOne** - 多对一关联
- **@ManyToMany** - 多对多关联

#### 枚举类型

- **FetchType** - 数据加载策略（EAGER/LAZY）
- **CascadeType** - 级联操作类型（ALL, PERSIST, MERGE, REMOVE, REFRESH, DETACH）

### 2. 核心接口（core/persistence）

- **BaseRepository<T, ID>** - 基础Repository接口，提供CRUD操作
- **RelationHandler** - 关联关系处理器接口
- **EntityMetadata** - 实体元数据接口
- **EntityMetadataParser** - 实体元数据解析器
- **EntityMetadataRegistry** - 实体元数据注册表

## 📝 使用示例

### 基础实体类

```java
package com.dtc.example.entity;

import com.dtc.persistence.annotations.*;

@Table("users")
public class User {
    
    @Id(keyType = Id.KeyType.AUTO)
    @Column("user_id")
    private Long id;
    
    @Column("username")
    private String username;
    
    @Column("email")
    private String email;
    
    @Column(value = "password", ignore = false)
    private String password;
    
    // 一对一：用户详情
    @OneToOne(
        selfField = "id",
        targetField = "userId",
        fetch = FetchType.LAZY
    )
    private UserProfile profile;
    
    // 一对多：用户的订单
    @OneToMany(
        selfField = "id",
        targetField = "userId",
        fetch = FetchType.LAZY,
        orderBy = "createTime DESC"
    )
    private List<Order> orders;
    
    // 多对多：用户的角色
    @ManyToMany(
        selfField = "id",
        targetField = "id",
        joinTable = "user_role",
        joinSelfColumn = "user_id",
        joinTargetColumn = "role_id",
        fetch = FetchType.LAZY
    )
    private List<Role> roles;
    
    // Getters and Setters...
}
```

### 关联实体示例

```java
@Table("user_profiles")
public class UserProfile {
    
    @Id(keyType = Id.KeyType.AUTO)
    @Column("profile_id")
    private Long id;
    
    @Column("user_id")
    private Long userId;
    
    @Column("nickname")
    private String nickname;
    
    @Column("avatar")
    private String avatar;
    
    // 多对一：所属用户
    @ManyToOne(
        selfField = "userId",
        targetField = "id",
        fetch = FetchType.EAGER
    )
    private User user;
    
    // Getters and Setters...
}
```

```java
@Table("orders")
public class Order {
    
    @Id(keyType = Id.KeyType.AUTO)
    @Column("order_id")
    private Long id;
    
    @Column("user_id")
    private Long userId;
    
    @Column("total_amount")
    private Double totalAmount;
    
    @Column("status")
    private String status;
    
    // 多对一：订单所属用户
    @ManyToOne(
        selfField = "userId",
        targetField = "id",
        fetch = FetchType.EAGER
    )
    private User user;
    
    // 一对多：订单项
    @OneToMany(
        selfField = "id",
        targetField = "orderId",
        fetch = FetchType.LAZY
    )
    private List<OrderItem> items;
    
    // Getters and Setters...
}
```

```java
@Table("roles")
public class Role {
    
    @Id(keyType = Id.KeyType.AUTO)
    @Column("role_id")
    private Long id;
    
    @Column("role_name")
    private String roleName;
    
    @Column("description")
    private String description;
    
    // 多对多：拥有该角色的用户
    @ManyToMany(
        selfField = "id",
        targetField = "id",
        joinTable = "user_role",
        joinSelfColumn = "role_id",
        joinTargetColumn = "user_id",
        fetch = FetchType.LAZY
    )
    private List<User> users;
    
    // Getters and Setters...
}
```

### Repository 使用示例

```java
package com.dtc.example.repository;

import com.dtc.core.persistence.BaseRepository;
import com.dtc.example.entity.User;
import com.dtc.web.annotations.Repository;

@Repository
public interface UserRepository extends BaseRepository<User, Long> {
    
    // 可以添加自定义查询方法
    User findByUsername(String username);
    
    List<User> findByEmail(String email);
}
```

## ✨ 核心特性

### 1. 实体映射

- 自动驼峰转下划线
- 支持自定义列名
- 支持忽略字段
- 支持主键生成策略（AUTO, UUID, SNOWFLAKE等）

### 2. 关联关系

- **OneToOne** - 一对一关系，支持通过外键或中间表维护
- **OneToMany** - 一对多关系，支持排序和条件过滤
- **ManyToOne** - 多对一关系，通常用于外键关联
- **ManyToMany** - 多对多关系，通过中间表维护

### 3. 加载策略

- **EAGER** - 立即加载，查询主实体时立即加载关联实体
- **LAZY** - 延迟加载，只有在访问关联实体时才加载

### 4. 级联操作

- **ALL** - 所有级联操作
- **PERSIST** - 保存时级联
- **MERGE** - 更新时级联
- **REMOVE** - 删除时级联
- **REFRESH** - 刷新时级联
- **DETACH** - 分离时级联

## 🔄 与 MyBatis-Flex 和 Hibernate 的对比

| 特性 | MyBatis-Flex | Hibernate | 本框架 |
|------|-------------|-----------|--------|
| 实体映射 | @Table, @Column | @Entity, @Column | @Table, @Column |
| 主键 | @Id | @Id | @Id |
| OneToOne | @RelationOneToOne | @OneToOne | @OneToOne |
| OneToMany | @RelationOneToMany | @OneToMany | @OneToMany |
| ManyToOne | @RelationManyToOne | @ManyToOne | @ManyToOne |
| ManyToMany | @RelationManyToMany | @ManyToMany | @ManyToMany |
| 加载策略 | 支持 | FetchType | FetchType |
| 级联操作 | 支持 | CascadeType | CascadeType |

## 📦 已实现的组件

### 注解
- ✅ `@Table` - 表映射注解
- ✅ `@Column` - 列映射注解
- ✅ `@Id` - 主键注解
- ✅ `@OneToOne` - 一对一关联
- ✅ `@OneToMany` - 一对多关联
- ✅ `@ManyToOne` - 多对一关联
- ✅ `@ManyToMany` - 多对多关联
- ✅ `FetchType` - 加载策略枚举
- ✅ `CascadeType` - 级联操作枚举

### 核心接口
- ✅ `BaseRepository<T, ID>` - 基础Repository接口
- ✅ `RelationHandler` - 关联关系处理器接口
- ✅ `EntityMetadata` - 实体元数据接口
- ✅ `EntityMetadataParser` - 实体元数据解析器
- ✅ `EntityMetadataRegistry` - 实体元数据注册表

## 🚀 下一步

- [ ] 实现具体的Repository实现类（基于JDBC或MyBatis）
- [ ] 实现RelationHandler的具体实现
- [ ] 实现关联关系的自动查询和加载
- [ ] 实现级联操作的自动处理
- [ ] 实现延迟加载（Lazy Loading）机制
- [ ] 实现查询构建器（QueryBuilder）
- [ ] 实现分页查询支持
- [ ] 实现事务管理支持

## 📚 参考

- [MyBatis-Flex](https://mybatis-flex.com/) - 轻量级MyBatis增强框架
- [Hibernate ORM](https://hibernate.org/orm/) - 对象关系映射框架
- [JPA Specification](https://jakarta.ee/specifications/persistence/) - Jakarta Persistence API规范

