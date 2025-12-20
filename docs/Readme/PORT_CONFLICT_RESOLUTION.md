# 端口冲突问题解决方案

## 🔍 **问题描述**

在启动网络服务时遇到 `java.net.BindException: Address already in use: bind` 错误，导致应用程序无法正常启动。

## 🎯 **问题根源**

经过分析发现，端口冲突的根本原因是：

1. **HTTP 扩展双重启动**：
   - `HttpExtension.extensionStart()` 方法中调用了 `httpServer.start()`
   - `NettyServer` 也会为 HTTP 扩展启动服务器
   - 两者都尝试绑定到 8080 端口，造成冲突

2. **端口配置冲突**：
   - HTTP 扩展：8080 端口
   - WebSocket 扩展：8080 端口（与 HTTP 冲突）
   - TCP 扩展：9999 端口
   - Custom 扩展：9999 端口（与 TCP 冲突）

## 🔧 **解决方案**

### 1. **修复 HTTP 扩展双重启动问题**

**问题**：HTTP 扩展在 `extensionStart()` 方法中自己启动服务器，同时 NettyServer 也会启动服务器。

**解决方案**：注释掉 HTTP 扩展中的服务器启动代码，让 NettyServer 统一管理。

```java
// 修改前
public void extensionStart(@NotNull ExtensionStartInput input, @NotNull ExtensionStartOutput output) {
    // ...
    httpServer.start(); // 这里会造成端口冲突
    // ...
}

// 修改后
public void extensionStart(@NotNull ExtensionStartInput input, @NotNull ExtensionStartOutput output) {
    // ...
    // 注意：HTTP 服务器由 NettyServer 统一管理，不需要在这里启动
    // httpServer.start(); // 注释掉，避免端口冲突
    // ...
}
```

### 2. **修复端口配置冲突**

**问题**：多个扩展使用相同的端口。

**解决方案**：重新分配端口，确保每个扩展使用唯一的端口。

| 扩展类型 | 原端口 | 新端口 | 状态 |
|---------|--------|--------|------|
| HTTP | 8080 | 8080 | ✅ 保持不变 |
| WebSocket | 8080 | 8081 | ✅ 已修改 |
| MQTT | 1883 | 1883 | ✅ 保持不变 |
| TCP | 9999 | 9999 | ✅ 保持不变 |
| Custom | 9999 | 9998 | ✅ 已修改 |

### 3. **修改的文件**

#### `extensions/http-extension/src/main/java/com/dtc/http/HttpExtension.java`
- 注释掉 `extensionStart()` 中的 `httpServer.start()` 调用
- 注释掉 `extensionStop()` 中的 `httpServer.stop()` 调用
- 注释掉 `stop()` 中的 `httpServer.stop()` 调用

#### `extensions/websocket-extension/src/main/java/com/dtc/ws/WebSocketExtension.java`
- 修改 `getDefaultPort()` 从 8080 改为 8081

#### `extensions/custom-extension/src/main/java/com/dtc/custom/CustomProtocolExtension.java`
- 修改 `getDefaultPort()` 从 9999 改为 9998

## 🎯 **最终端口配置**

```
HTTP Extension:     8080  ✅
WebSocket Extension: 8081  ✅
MQTT Extension:     1883  ✅
TCP Extension:      9999  ✅
Custom Extension:   9998  ✅
```

## 🚀 **验证步骤**

1. **重新编译项目**：
   ```bash
   mvn clean compile
   ```

2. **启动应用程序**：
   ```bash
   java -cp "..." com.dtc.core.NetworkService
   ```

3. **检查端口占用**：
   ```bash
   netstat -ano | findstr ":808"
   netstat -ano | findstr ":999"
   ```

4. **验证服务启动**：
   - 查看日志确认所有扩展都成功启动
   - 确认没有端口冲突错误

## 📝 **注意事项**

1. **统一管理**：所有网络服务器的启动和停止都由 `NettyServer` 统一管理
2. **扩展职责**：扩展只负责业务逻辑，不直接管理网络服务器
3. **端口分配**：确保每个扩展使用唯一的端口，避免冲突
4. **优雅关闭**：扩展停止时不需要手动停止服务器，由 NettyServer 统一处理

## 🎉 **预期结果**

修复后，应用程序应该能够：
- ✅ 成功启动所有扩展
- ✅ 没有端口冲突错误
- ✅ 所有服务正常运行
- ✅ 优雅关闭功能正常

---

**修复时间**：2024年12月
**修复人员**：Network Service Template Team
**状态**：✅ 已解决
