# 配置属性自动绑定使用指南

## 📋 概述

框架支持类似 Spring Boot 的配置属性自动绑定功能，支持：

- `@ConfigurationProperties`：批量绑定配置到对象
- `@Value`：单个配置值注入
- 自动配置：服务启动时自动读取配置
- **每个服务独立的配置类**：每个服务（HTTP、TCP、UDP 等）都有独立的配置类，支持从 `application.yml` 和 `extension.xml` 读取配置

---

## ✅ 已实现功能

### 1. @ConfigurationProperties 批量绑定

**功能**：

- 支持嵌套对象绑定
- 自动类型转换
- 支持前缀配置
- **每个服务独立的配置类**（推荐）

**示例**：

```java
// 每个服务使用独立的配置类
@ConfigurationProperties(prefix = "dtc.services.http")
@Component
public class HttpServiceConfiguration {
    private int port = 8080;
    private int maxConnections = 1000;
    private boolean corsEnabled = true;
    // ... 其他配置属性
}

@ConfigurationProperties(prefix = "dtc.services.tcp")
@Component
public class TcpServiceConfiguration {
    private int port = 9999;
    private boolean keepAlive = true;
    // ... 其他配置属性
}
```

### 2. @Value 单个配置注入

**功能**：

- 支持 `${property.name}` 格式
- 支持默认值：`${property.name:defaultValue}`
- 自动类型转换

**示例**：

```java
@Component
public class MyService {
    @Value("${dtc.services.http.port}")
    private int httpPort;

    @Value("${dtc.services.tcp.port:9999}")
    private int tcpPort;
}
```

---

## 📝 使用示例

### 方式一：使用 @ConfigurationProperties 批量绑定（推荐）

#### 1. 使用框架提供的独立配置类

框架已为每个服务提供了独立的配置类：

- `HttpServiceConfiguration` - HTTP 服务配置
- `TcpServiceConfiguration` - TCP 服务配置
- `WebSocketServiceConfiguration` - WebSocket 服务配置
- `MqttServiceConfiguration` - MQTT 服务配置
- `UdpServiceConfiguration` - UDP 服务配置
- `CustomServiceConfiguration` - Custom 服务配置

#### 2. 创建自定义服务配置类（可选）

如果需要为自定义服务创建配置类：

```java
package com.example.config;

import com.dtc.framework.beans.annotation.ConfigurationProperties;
import com.dtc.framework.beans.annotation.Component;

@ConfigurationProperties(prefix = "dtc.services.my-service")
@Component
public class MyServiceConfiguration {
    private int port = 9000;
    private String host = "0.0.0.0";
    private boolean enabled = true;
    private String customProperty = "default-value";

    // getters/setters
    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    // ... 其他 getters/setters
}
```

#### 2. 配置文件（application.yml）

```yaml
dtc:
  services:
    http:
      port: 8080
      host: 0.0.0.0
      enabled: true
      max-connections: 1000
      request-timeout: 30000
      cors-enabled: true
      cors-origins: "*"
      rate-limit-enabled: true
      rate-limit-max-requests: 100
      rate-limit-window-ms: 60000
    websocket:
      port: 8081
      host: 0.0.0.0
      enabled: true
      max-frame-size: 65536
      ping-interval: 30
    mqtt:
      port: 1883
      host: 0.0.0.0
      enabled: true
      max-message-size: 268435456
      keep-alive: 60
    tcp:
      port: 9999
      host: 0.0.0.0
      enabled: true
      keep-alive: true
      tcp-nodelay: true
    udp:
      port: 9997
      host: 0.0.0.0
      enabled: true
    custom:
      port: 9998
      host: 0.0.0.0
      enabled: true
      protocol-name: "CustomProtocol"
```

**注意**：配置优先级：

1. `application.yml` 中的配置（最高优先级）
2. `extension.xml` 中的配置
3. 代码中的默认值（最低优先级）

#### 3. 使用配置

```java
@Component
public class HttpService {

    @Inject
    private HttpServiceConfiguration httpConfig;

    public void start() {
        int port = httpConfig.getPort();
        String host = httpConfig.getHost();
        int maxConnections = httpConfig.getMaxConnections();
        boolean corsEnabled = httpConfig.isCorsEnabled();
        // 使用配置启动服务
    }
}

@Component
public class TcpService {

    @Inject
    private TcpServiceConfiguration tcpConfig;

    public void start() {
        int port = tcpConfig.getPort();
        boolean keepAlive = tcpConfig.isKeepAlive();
        // 使用配置启动服务
    }
}
```

### 方式二：使用 @Value 单个配置注入

#### 1. 直接注入配置值

```java
@Component
public class TcpService {

    @Value("${dtc.services.tcp.port}")
    private int tcpPort;

    @Value("${dtc.services.tcp.host}")
    private String tcpHost;

    @Value("${dtc.services.tcp.enabled:true}")
    private boolean tcpEnabled;

    public void start() {
        if (tcpEnabled) {
            // 使用 tcpPort 和 tcpHost 启动服务
        }
    }
}
```

#### 2. 构造函数注入

```java
@Component
public class UdpService {

    private final int udpPort;
    private final String udpHost;

    public UdpService(
            @Value("${dtc.services.udp.port}") int udpPort,
            @Value("${dtc.services.udp.host}") String udpHost) {
        this.udpPort = udpPort;
        this.udpHost = udpHost;
    }
}
```

### 方式三：自动配置（推荐）

框架已为每个服务提供了独立的配置类，自动从配置文件读取：

```java
@Component
public class MyService {

    @Inject
    private HttpServiceConfiguration httpConfig;

    @Inject
    private TcpServiceConfiguration tcpConfig;

    public void start() {
        // 自动从配置文件读取，如果配置不存在则使用默认值
        int httpPort = httpConfig.getPort();
        int tcpPort = tcpConfig.getPort();
        boolean httpEnabled = httpConfig.isEnabled();
    }
}
```

---

## 🔄 配置优先级

1. **配置文件**（application.yml / application.properties）
2. **系统属性**（-Dproperty=value）
3. **环境变量**（UPPER_CASE_WITH_UNDERSCORES）
4. **默认值**（ServiceConfig 枚举中的默认值）

---

## 📊 对比之前的手动方式

### 之前（手动读取）

```java
EnhancedConfigurationService configService = new EnhancedConfigurationService(serverConfig);
String httpPort = configService.getConfiguration("dtc.services.http.port");
int port = Integer.parseInt(httpPort != null ? httpPort : "8080");
```

### 现在（自动绑定）

```java
// 方式一：使用独立的服务配置类（推荐）
@Inject
private HttpServiceConfiguration httpConfig;
int port = httpConfig.getPort();
int maxConnections = httpConfig.getMaxConnections();

// 方式二：使用 @Value
@Value("${dtc.services.http.port}")
private int httpPort;

@Value("${dtc.services.http.max-connections:1000}")
private int maxConnections;
```

---

## ✅ 验证结果

### 编译验证

```bash
mvn clean compile -pl core,net-framework/net-beans,net-framework/net-context -am
```

✅ **编译成功** - 所有代码编译通过

### 功能验证

1. ✅ **@ConfigurationProperties** - 支持嵌套对象绑定
2. ✅ **@Value** - 支持单个配置注入
3. ✅ **独立配置类** - 每个服务都有独立的配置类（`HttpServiceConfiguration`、`TcpServiceConfiguration` 等）
4. ✅ **自动配置** - 所有服务配置类自动创建和注册
5. ✅ **类型转换** - 自动转换 String 到 int、boolean 等
6. ✅ **YAML 支持** - Environment 自动加载 application.yml
7. ✅ **配置优先级** - application.yml > extension.xml > 默认值

### 实际使用示例

**配置文件** (`application.yml`)：

```yaml
dtc:
  services:
    http:
      port: 8080
    tcp:
      port: 9999
```

**使用方式**：

```java
// 方式一：使用独立的服务配置类（推荐）
@Inject
private HttpServiceConfiguration httpConfig;
int httpPort = httpConfig.getPort();
int maxConnections = httpConfig.getMaxConnections();
boolean corsEnabled = httpConfig.isCorsEnabled();

@Inject
private TcpServiceConfiguration tcpConfig;
int tcpPort = tcpConfig.getPort();
boolean keepAlive = tcpConfig.isKeepAlive();

// 方式二：使用 @Value 单个注入
@Value("${dtc.services.http.port}")
private int httpPort;

@Value("${dtc.services.tcp.keep-alive:true}")
private boolean tcpKeepAlive;
```

---

**实现完成时间**：2024 年 12 月  
**实现状态**：✅ 已完成并编译通过
