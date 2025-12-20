# 数据源初始化流程说明

## 概述

本项目已整合 HikariCP 作为数据库连接池，并支持动态切换数据源。本文档说明数据源的初始化流程和验证方法。

## 架构设计

### 核心组件

1. **DataSourceConfig**: 数据源配置类，包含连接URL、用户名、密码、连接池参数等
2. **HikariDataSourceProvider**: 基于 HikariCP 的数据源提供者实现
3. **DynamicDataSourceProvider**: 动态数据源提供者，支持运行时切换
4. **DataSourceInitializer**: 数据源初始化器，从 ServerConfiguration 读取配置并初始化
5. **DataSourceHealthChecker**: 数据源健康检查器

### 初始化流程

```
ServerConfiguration (包含 DataSourceConfig)
    ↓
GuiceContainerFactory.bootstrapInjector()
    ↓
PersistenceModule (绑定 DynamicDataSourceProvider 和 DataSourceInitializer)
    ↓
DataSourceInitializer (在构造函数中自动初始化)
    ↓
DynamicDataSourceProvider.initialize(config)
    ↓
HikariDataSourceProvider (创建 HikariCP 连接池)
```

## 配置方式

### 方式1: 通过 ServerConfiguration Builder

```java
DataSourceConfig dataSourceConfig = new DataSourceConfig();
dataSourceConfig.setUrl("jdbc:h2:mem:testdb");
dataSourceConfig.setUsername("sa");
dataSourceConfig.setPassword("");
dataSourceConfig.setMaximumPoolSize(10);
dataSourceConfig.setMinimumIdle(2);
dataSourceConfig.setConnectionTimeout(30000);
dataSourceConfig.setIdleTimeout(600000);
dataSourceConfig.setMaxLifetime(1800000);

ServerConfiguration config = ServerConfiguration.builder()
    .dataSourceConfig(dataSourceConfig)
    .build();
```

### 方式2: 通过系统属性（默认值）

如果 `ServerConfiguration` 中没有配置数据源，系统会从以下系统属性读取：

- `jdbc.url` (默认: `jdbc:h2:mem:testdb`)
- `jdbc.username` (默认: `sa`)
- `jdbc.password` (默认: `""`)
- `jdbc.driver` (默认: `org.h2.Driver`)
- `jdbc.maxPoolSize` (默认: `10`)
- `jdbc.minIdle` (默认: `2`)
- `jdbc.connectionTimeout` (默认: `30000`)
- `jdbc.idleTimeout` (默认: `600000`)
- `jdbc.maxLifetime` (默认: `1800000`)

## 动态切换数据源

在运行时可以动态切换数据源：

```java
@Inject
private DynamicDataSourceProvider dataSourceProvider;

public void switchToNewDatabase() {
    DataSourceConfig newConfig = new DataSourceConfig();
    newConfig.setUrl("jdbc:mysql://localhost:3306/newdb");
    newConfig.setUsername("user");
    newConfig.setPassword("password");
    newConfig.setDriverClassName("com.mysql.cj.jdbc.Driver");
    
    dataSourceProvider.switchDataSource(newConfig);
}
```

**注意**: 切换数据源时会自动关闭旧的数据源连接池。

## 健康检查

使用 `DataSourceHealthChecker` 检查数据源状态：

```java
@Inject
private DataSourceHealthChecker healthChecker;

public void checkHealth() {
    boolean healthy = healthChecker.isHealthy();
    String info = healthChecker.getDataSourceInfo();
    log.info("DataSource health: {}, Info: {}", healthy, info);
}
```

## 验证清单

### 1. 配置验证

- [ ] `ServerConfiguration` 包含 `DataSourceConfig`
- [ ] `PersistenceModule` 已添加到 `GuiceContainerFactory.bootstrapInjector()`
- [ ] `DataSourceInitializer` 已绑定为 EagerSingleton

### 2. 初始化验证

- [ ] `DynamicDataSourceProvider` 在启动时被正确初始化
- [ ] `HikariDataSourceProvider` 成功创建 HikariCP 连接池
- [ ] 日志中显示 "HikariCP DataSource initialized successfully"

### 3. 功能验证

- [ ] 可以通过 `DataSourceProvider.getConnection()` 获取连接
- [ ] 连接池正常工作（可以通过健康检查验证）
- [ ] 支持动态切换数据源
- [ ] 旧数据源在切换时正确关闭

### 4. 错误处理验证

- [ ] 如果数据源未初始化，调用 `getConnection()` 会抛出 `IllegalStateException`
- [ ] 切换数据源时，如果新数据源创建失败，旧数据源仍然可用
- [ ] 连接池异常会被正确记录

## 常见问题

### Q: 数据源初始化失败怎么办？

A: 检查以下几点：
1. 确认 `ServerConfiguration` 中的 `DataSourceConfig` 配置正确
2. 确认数据库驱动已添加到 classpath
3. 检查数据库连接URL、用户名、密码是否正确
4. 查看日志中的错误信息

### Q: 如何查看连接池状态？

A: 使用 `DataSourceHealthChecker.getDataSourceInfo()` 方法，它会返回连接池的详细信息，包括活跃连接数、空闲连接数等。

### Q: 切换数据源会影响正在执行的查询吗？

A: 不会。切换数据源只会影响**新的**连接请求。已经获取的连接会继续使用旧的数据源，直到连接关闭。

## 性能建议

1. **连接池大小**: 根据应用负载调整 `maximumPoolSize` 和 `minimumIdle`
2. **连接超时**: `connectionTimeout` 建议设置为 30 秒
3. **空闲超时**: `idleTimeout` 建议设置为 10 分钟
4. **最大生命周期**: `maxLifetime` 建议设置为 30 分钟

## 相关文件

- `core/src/main/java/com/dtc/core/persistence/DataSourceConfig.java`
- `core/src/main/java/com/dtc/core/persistence/impl/HikariDataSourceProvider.java`
- `core/src/main/java/com/dtc/core/persistence/impl/DynamicDataSourceProvider.java`
- `core/src/main/java/com/dtc/core/persistence/impl/DataSourceInitializer.java`
- `core/src/main/java/com/dtc/core/persistence/impl/DataSourceHealthChecker.java`
- `core/src/main/java/com/dtc/core/bootstrap/config/ServerConfiguration.java`
- `core/src/main/java/com/dtc/core/bootstrap/ioc/PersistenceModule.java`

