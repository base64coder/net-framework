# 端口配置指南

## 问题描述

在启动网络服务时遇到端口冲突错误：

```
java.net.BindException: Address already in use: bind
```

这是因为多个扩展配置了相同的端口号。

## 端口分配方案

### 标准端口分配

| 扩展类型 | 端口号 | 协议 | 说明 |
|---------|--------|------|------|
| HTTP | 8080 | HTTP/HTTPS | RESTful API 服务 |
| WebSocket | 8081 | WebSocket | 实时双向通信 |
| MQTT | 1883 | MQTT | 消息队列遥测传输 |
| TCP | 9999 | TCP | 自定义 TCP 协议 |
| Custom | 9998 | Custom | 自定义协议扩展 |

### 端口配置详情

#### 1. HTTP 扩展 (端口 8080)
```java
@Override
public int getDefaultPort() {
    return 8080;
}
```

**用途**: RESTful API 服务
**协议**: HTTP/HTTPS
**访问方式**: `http://localhost:8080/api/...`

#### 2. WebSocket 扩展 (端口 8081)
```java
@Override
public int getDefaultPort() {
    return 8081;
}
```

**用途**: 实时双向通信
**协议**: WebSocket
**访问方式**: `ws://localhost:8081/websocket`

#### 3. MQTT 扩展 (端口 1883)
```java
@Override
public int getDefaultPort() {
    return 1883;
}
```

**用途**: 消息队列遥测传输
**协议**: MQTT
**访问方式**: `mqtt://localhost:1883`

#### 4. TCP 扩展 (端口 9999)
```java
@Override
public int getDefaultPort() {
    return 9999;
}
```

**用途**: 自定义 TCP 协议
**协议**: TCP + gRPC
**访问方式**: `tcp://localhost:9999`

#### 5. Custom 扩展 (端口 9998)
```java
@Override
public int getDefaultPort() {
    return 9998;
}
```

**用途**: 自定义协议扩展
**协议**: 用户定义
**访问方式**: `tcp://localhost:9998`

## 端口冲突解决

### 问题原因
多个扩展配置了相同的端口号，导致启动时端口被占用。

### 解决方案
1. **重新分配端口**: 为每个扩展分配唯一的端口号
2. **端口检查**: 在启动前检查端口是否可用
3. **动态端口**: 支持动态端口分配

### 修复后的端口分配

```java
// HTTP 扩展 - 端口 8080
public int getDefaultPort() {
    return 8080;
}

// WebSocket 扩展 - 端口 8081 (从 8080 修改)
public int getDefaultPort() {
    return 8081;
}

// MQTT 扩展 - 端口 1883 (标准 MQTT 端口)
public int getDefaultPort() {
    return 1883;
}

// TCP 扩展 - 端口 9999
public int getDefaultPort() {
    return 9999;
}

// Custom 扩展 - 端口 9998 (从 9999 修改)
public int getDefaultPort() {
    return 9998;
}
```

## 配置验证

### 1. 检查端口占用
```bash
# Windows
netstat -an | findstr :8080
netstat -an | findstr :8081
netstat -an | findstr :1883
netstat -an | findstr :9999
netstat -an | findstr :9998

# Linux/Mac
netstat -an | grep :8080
netstat -an | grep :8081
netstat -an | grep :1883
netstat -an | grep :9999
netstat -an | grep :9998
```

### 2. 测试端口连接
```bash
# 测试 HTTP 服务
curl http://localhost:8080/api/health

# 测试 WebSocket 服务
wscat -c ws://localhost:8081/websocket

# 测试 MQTT 服务
mosquitto_pub -h localhost -p 1883 -t test -m "hello"

# 测试 TCP 服务
telnet localhost 9999

# 测试 Custom 服务
telnet localhost 9998
```

## 动态端口配置

### 1. 环境变量配置
```bash
# 设置环境变量
export HTTP_PORT=8080
export WEBSOCKET_PORT=8081
export MQTT_PORT=1883
export TCP_PORT=9999
export CUSTOM_PORT=9998
```

### 2. 配置文件配置
```properties
# application.properties
http.port=8080
websocket.port=8081
mqtt.port=1883
tcp.port=9999
custom.port=9998
```

### 3. 命令行参数配置
```bash
java -jar network-service-template.jar --http.port=8080 --websocket.port=8081
```

## 端口管理最佳实践

### 1. 端口范围规划
- **HTTP 服务**: 8000-8099
- **WebSocket 服务**: 8100-8199
- **MQTT 服务**: 1800-1899
- **TCP 服务**: 9000-9099
- **Custom 服务**: 9100-9199

### 2. 端口冲突检测
```java
public boolean isPortAvailable(int port) {
    try (ServerSocket serverSocket = new ServerSocket(port)) {
        return true;
    } catch (IOException e) {
        return false;
    }
}
```

### 3. 动态端口分配
```java
public int findAvailablePort(int startPort, int endPort) {
    for (int port = startPort; port <= endPort; port++) {
        if (isPortAvailable(port)) {
            return port;
        }
    }
    throw new RuntimeException("No available port found in range " + startPort + "-" + endPort);
}
```

## 故障排除

### 常见问题

1. **端口被占用**
   - 检查是否有其他进程占用端口
   - 使用 `netstat` 或 `lsof` 命令查看端口占用情况
   - 修改配置使用其他端口

2. **权限不足**
   - 某些端口（如 80、443）需要管理员权限
   - 使用非特权端口（> 1024）

3. **防火墙阻止**
   - 检查防火墙设置
   - 开放相应端口

### 调试技巧

```bash
# 查看所有监听的端口
netstat -tulpn | grep LISTEN

# 查看特定端口的使用情况
lsof -i :8080

# 测试端口连通性
telnet localhost 8080
```

## 总结

通过重新分配端口号，解决了端口冲突问题：

- ✅ HTTP 扩展: 8080 端口
- ✅ WebSocket 扩展: 8081 端口 (从 8080 修改)
- ✅ MQTT 扩展: 1883 端口
- ✅ TCP 扩展: 9999 端口
- ✅ Custom 扩展: 9998 端口 (从 9999 修改)

现在每个扩展都有唯一的端口，不会再出现端口冲突问题。
