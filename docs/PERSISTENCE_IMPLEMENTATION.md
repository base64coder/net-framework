# 持久层框架实现文档

## ✅ 已完成的功能

### 1. JDBC Repository 实现

#### 核心组件

- **`DataSourceProvider`** - 数据源提供者接口
- **`SimpleDataSourceProvider`** - 简单数据源实现（基于DriverManager）
- **`JdbcRepository<T, ID>`** - JDBC Repository实现类

#### 功能特性

- ✅ 基础的CRUD操作（findById, findAll, save, delete, update）
- ✅ 自动主键生成（支持AUTO_INCREMENT）
- ✅ 实体到数据库行的自动映射
- ✅ 支持驼峰转下划线
- ✅ 类型自动转换

#### 使用示例

```java
@Repository
public class UserRepository extends JdbcRepository<User, Long> {
    @Inject
    public UserRepository(DataSourceProvider dataSourceProvider) {
        super(dataSourceProvider);
    }
}
```

### 2. 关联关系处理器实现

#### 核心组件

- **`DefaultRelationHandler`** - 默认关联关系处理器实现

#### 支持的关联关系

- ✅ **OneToOne** - 一对一关联
  - 支持直接外键关联
  - 支持通过中间表关联（部分实现）
  
- ✅ **OneToMany** - 一对多关联
  - 支持通过外键关联
  - 支持排序（orderBy）
  - 支持额外条件（extraCondition）
  
- ✅ **ManyToOne** - 多对一关联
  - 支持通过外键关联
  - 支持额外条件
  
- ✅ **ManyToMany** - 多对多关联
  - 支持通过中间表关联
  - 支持排序和条件过滤

#### 功能特性

- ✅ 自动SQL生成
- ✅ 关联实体自动查询
- ✅ 支持EAGER和LAZY加载策略
- ✅ 批量加载关联关系

### 3. 延迟加载（Lazy Loading）机制

#### 核心组件

- **`LazyLoader<T>`** - 延迟加载器接口
- **`LazyRelationProxy`** - 延迟关联代理

#### 功能特性

- ✅ 延迟加载器实现（基于Supplier）
- ✅ 线程安全的延迟加载
- ✅ 代理对象自动加载
- ✅ 支持单个对象和集合的延迟加载

#### 使用示例

```java
// 在实体类中使用LAZY加载策略
@OneToOne(
    selfField = "id",
    targetField = "userId",
    fetch = FetchType.LAZY  // 延迟加载
)
private UserProfile profile;  // 只有在访问时才加载
```

### 4. 级联操作处理

#### 核心组件

- **`CascadeHandler`** - 级联操作处理器

#### 支持的级联操作

- ✅ **PERSIST** - 级联保存
- ✅ **MERGE** - 级联更新
- ✅ **REMOVE** - 级联删除
- ✅ **ALL** - 所有级联操作

#### 功能特性

- ✅ 自动检测级联注解
- ✅ 递归处理关联实体
- ✅ 支持所有关联关系类型的级联

#### 使用示例

```java
@OneToMany(
    selfField = "id",
    targetField = "userId",
    cascade = {CascadeType.ALL}  // 级联所有操作
)
private List<Order> orders;  // 保存User时会自动保存Order
```

## 📋 架构设计

### 类图关系

```
BaseRepository<T, ID>
    ↑
JdbcRepository<T, ID>
    ├── DataSourceProvider
    ├── EntityMetadata
    └── EntityMetadataRegistry

RelationHandler
    ↑
DefaultRelationHandler
    ├── DataSourceProvider
    └── EntityMetadataRegistry

CascadeHandler
    ├── DefaultRelationHandler
    └── BaseRepository

LazyLoader<T>
    └── LazyRelationProxy
```

### 数据流

1. **实体保存流程**：
   ```
   Repository.save() 
   → CascadeHandler.handleCascadePersist() 
   → 保存关联实体
   → JdbcRepository.insert/update()
   ```

2. **关联关系加载流程**：
   ```
   访问关联字段
   → LazyLoader.get() (如果是LAZY)
   → DefaultRelationHandler.handleXXX()
   → 执行SQL查询
   → 返回关联实体
   ```

3. **级联删除流程**：
   ```
   Repository.delete()
   → CascadeHandler.handleCascadeRemove()
   → 删除关联实体
   → JdbcRepository.delete()
   ```

## 🔧 配置说明

### 数据源配置

通过系统属性配置：

```properties
jdbc.url=jdbc:h2:mem:testdb
jdbc.username=sa
jdbc.password=
```

或通过构造函数注入：

```java
DataSourceProvider provider = new SimpleDataSourceProvider(
    "jdbc:mysql://localhost:3306/mydb",
    "root",
    "password"
);
```

## 📝 使用示例

### 完整示例

```java
// 1. 定义实体类
@Table("users")
public class User {
    @Id(keyType = Id.KeyType.AUTO)
    @Column("user_id")
    private Long id;
    
    @Column("username")
    private String username;
    
    // 一对多关联（延迟加载）
    @OneToMany(
        selfField = "id",
        targetField = "userId",
        fetch = FetchType.LAZY,
        cascade = {CascadeType.ALL}
    )
    private List<Order> orders;
}

// 2. 创建Repository
@Repository
public class UserRepository extends JdbcRepository<User, Long> {
    @Inject
    public UserRepository(DataSourceProvider dataSourceProvider) {
        super(dataSourceProvider);
    }
}

// 3. 使用Repository
@Inject
private UserRepository userRepository;

public void example() {
    // 保存用户（会自动级联保存订单）
    User user = new User();
    user.setUsername("test");
    user.setOrders(Arrays.asList(new Order(), new Order()));
    userRepository.save(user);
    
    // 查询用户（订单延迟加载）
    User found = userRepository.findById(1L);
    List<Order> orders = found.getOrders();  // 此时才加载订单
}
```

## 🚀 下一步优化

- [ ] 实现连接池支持（HikariCP）
- [ ] 实现事务管理
- [ ] 实现查询构建器（QueryBuilder）
- [ ] 实现分页查询
- [ ] 实现批量操作优化
- [ ] 实现缓存支持
- [ ] 完善中间表关联查询
- [ ] 实现数据库方言支持

## 📚 参考

- MyBatis-Flex - 关联关系实现参考
- Hibernate ORM - 延迟加载和级联操作参考
- Spring Data JPA - Repository模式参考

