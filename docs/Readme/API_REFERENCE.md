# API 参考文档

## 核心接口

### ExtensionMain

扩展主接口，定义扩展的基本生命周期。

```java
public interface ExtensionMain {
    /**
     * 扩展启动
     * @param input 启动输入参数
     * @param output 启动输出参数
     */
    void extensionStart(@NotNull ExtensionStartInput input, @NotNull ExtensionStartOutput output);
    
    /**
     * 扩展停止
     * @param input 停止输入参数
     * @param output 停止输出参数
     */
    void extensionStop(@NotNull ExtensionStopInput input, @NotNull ExtensionStopOutput output);
}
```

### ProtocolExtension

协议扩展接口，定义网络协议处理逻辑。

```java
public interface ProtocolExtension {
    /**
     * 获取协议名称
     * @return 协议名称
     */
    @NotNull String getProtocolName();
    
    /**
     * 获取协议版本
     * @return 协议版本
     */
    @NotNull String getProtocolVersion();
    
    /**
     * 获取默认端口
     * @return 默认端口
     */
    int getDefaultPort();
    
    /**
     * 客户端连接事件
     * @param ctx 通道上下文
     * @param clientId 客户端ID
     */
    void onConnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId);
    
    /**
     * 客户端断开连接事件
     * @param ctx 通道上下文
     * @param clientId 客户端ID
     */
    void onDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId);
    
    /**
     * 消息处理事件
     * @param ctx 通道上下文
     * @param message 消息对象
     */
    void onMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message);
    
    /**
     * 异常处理事件
     * @param ctx 通道上下文
     * @param cause 异常原因
     */
    void onException(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause);
    
    /**
     * 获取消息处理器
     * @return 消息处理器实例
     */
    @Nullable MessageHandler getMessageHandler();
}
```

### NetworkExtension

网络扩展接口，定义扩展的基本信息和管理功能。

```java
public interface NetworkExtension {
    /**
     * 获取扩展ID
     * @return 扩展唯一标识
     */
    @NotNull String getId();
    
    /**
     * 获取扩展名称
     * @return 扩展显示名称
     */
    @NotNull String getName();
    
    /**
     * 获取扩展版本
     * @return 扩展版本号
     */
    @NotNull String getVersion();
    
    /**
     * 获取扩展作者
     * @return 扩展作者信息
     */
    @NotNull String getAuthor();
    
    /**
     * 获取扩展优先级
     * @return 扩展优先级（数值越小优先级越高）
     */
    int getPriority();
    
    /**
     * 获取启动优先级
     * @return 启动优先级（数值越小越先启动）
     */
    int getStartPriority();
    
    /**
     * 获取扩展元数据
     * @return 扩展元数据对象
     */
    @NotNull ExtensionMetadata getMetadata();
    
    /**
     * 获取扩展文件夹路径
     * @return 扩展文件夹路径
     */
    @NotNull Path getExtensionFolderPath();
    
    /**
     * 获取扩展类加载器
     * @return 扩展类加载器
     */
    @Nullable ClassLoader getExtensionClassloader();
    
    /**
     * 启动扩展
     */
    void start();
    
    /**
     * 停止扩展
     */
    void stop();
    
    /**
     * 检查扩展是否启用
     * @return 是否启用
     */
    boolean isEnabled();
    
    /**
     * 设置扩展启用状态
     * @param enabled 是否启用
     */
    void setEnabled(boolean enabled);
    
    /**
     * 检查扩展是否已启动
     * @return 是否已启动
     */
    boolean isStarted();
    
    /**
     * 检查扩展是否已停止
     * @return 是否已停止
     */
    boolean isStopped();
    
    /**
     * 清理扩展资源
     * @param disable 是否禁用扩展
     */
    void cleanup(boolean disable);
}
```

### GracefulShutdownExtension

优雅关闭扩展接口，定义扩展的优雅关闭功能。

```java
public interface GracefulShutdownExtension {
    /**
     * 准备关闭扩展
     * @throws Exception 准备关闭时的异常
     */
    void prepareForShutdown() throws Exception;
    
    /**
     * 检查是否可以安全关闭
     * @return 是否可以安全关闭
     */
    boolean canShutdownSafely();
    
    /**
     * 获取活跃请求数量
     * @return 活跃请求数量
     */
    int getActiveRequestCount();
    
    /**
     * 等待请求完成
     * @param timeoutMs 超时时间（毫秒）
     * @return 是否在超时前完成
     */
    boolean waitForRequestsToComplete(long timeoutMs);
}
```

### StatisticsAware (统一统计基类)

统一统计基类，为所有扩展提供统计功能。

```java
public abstract class StatisticsAware {
    /**
     * 获取待处理请求数量
     * @return 待处理请求数量
     */
    int getPendingRequestCount();
    
    /**
     * 获取活跃请求数量
     * @return 活跃请求数量
     */
    int getActiveRequestCount();
    
    /**
     * 获取总处理请求数量
     * @return 总处理请求数量
     */
    long getTotalProcessedRequests();
    
    /**
     * 获取错误请求数量
     * @return 错误请求数量
     */
    long getErrorRequestCount();
    
    /**
     * 获取平均处理时间
     * @return 平均处理时间（毫秒）
     */
    double getAverageProcessingTime();
    
    /**
     * 重置统计信息
     */
    void resetStatistics();
}
```

## 核心类

### ExtensionManager

扩展管理器，负责扩展的生命周期管理。

```java
public class ExtensionManager {
    /**
     * 启动扩展
     * @param extensionId 扩展ID
     * @return 启动结果
     */
    public CompletableFuture<Void> startExtension(@NotNull String extensionId);
    
    /**
     * 停止扩展
     * @param extensionId 扩展ID
     * @return 停止结果
     */
    public CompletableFuture<Void> stopExtension(@NotNull String extensionId);
    
    /**
     * 检查扩展是否已启动
     * @param extensionId 扩展ID
     * @return 是否已启动
     */
    public boolean isExtensionStarted(@NotNull String extensionId);
    
    /**
     * 获取所有扩展
     * @return 扩展映射
     */
    public Map<String, NetworkExtension> getAllExtensions();
}
```

### ExtensionLifecycleHandler

扩展生命周期处理器，处理扩展的生命周期事件。

```java
public class ExtensionLifecycleHandler {
    /**
     * 处理扩展启用事件
     * @param event 扩展事件
     */
    public void handleExtensionEnable(@NotNull ExtensionEvent event);
    
    /**
     * 处理扩展禁用事件
     * @param event 扩展事件
     */
    public void handleExtensionDisable(@NotNull ExtensionEvent event);
    
    /**
     * 处理扩展更新事件
     * @param event 扩展事件
     */
    public void handleExtensionUpdate(@NotNull ExtensionEvent event);
    
    /**
     * 处理扩展移除事件
     * @param event 扩展事件
     */
    public void handleExtensionRemove(@NotNull ExtensionEvent event);
}
```

### ExtensionShutdownManager

扩展关闭管理器，提供统一的优雅关闭策略。

```java
public class ExtensionShutdownManager {
    /**
     * 优雅关闭所有扩展
     * @param timeoutMs 超时时间
     * @return 关闭结果
     */
    public CompletableFuture<Void> gracefulShutdownAllExtensions(long timeoutMs);
    
    /**
     * 优雅关闭指定扩展
     * @param extensionId 扩展ID
     * @param timeoutMs 超时时间
     * @return 关闭结果
     */
    public CompletableFuture<Void> gracefulShutdownExtension(@NotNull String extensionId, long timeoutMs);
    
    /**
     * 获取关闭状态
     * @return 关闭状态信息
     */
    public ShutdownStatus getShutdownStatus();
}
```

## HTTP 扩展

### HttpExtension

HTTP 扩展实现，支持 RESTful API 和中间件。

```java
@Singleton
public class HttpExtension implements ExtensionMain, ProtocolExtension, NetworkExtension,
        GracefulShutdownExtension {
    
    private final HttpServer httpServer;
    private final HttpRequestHandler requestHandler;
    private final HttpResponseHandler responseHandler;
    private final HttpRouteManager routeManager;
    private final HttpMiddlewareManager middlewareManager;
    
    @Inject
    public HttpExtension(@NotNull HttpServer httpServer,
                        @NotNull HttpRequestHandler requestHandler,
                        @NotNull HttpResponseHandler responseHandler,
                        @NotNull HttpRouteManager routeManager,
                        @NotNull HttpMiddlewareManager middlewareManager);
}
```

### HttpRequestEx

HTTP 请求对象，扩展了标准 HTTP 请求功能。

```java
public class HttpRequestEx {
    private final HttpMethod method;
    private final String uri;
    private final Map<String, String> headers;
    private final String body;
    private final Map<String, String> queryParams;
    
    // 构造方法和访问器
    public HttpMethod getMethod();
    public String getUri();
    public Map<String, String> getHeaders();
    public String getBody();
    public Map<String, String> getQueryParams();
}
```

### HttpResponseEx

HTTP 响应对象，扩展了标准 HTTP 响应功能。

```java
public class HttpResponseEx {
    private final int status;
    private final Map<String, String> headers;
    private final String body;
    
    // 构造方法和访问器
    public int getStatus();
    public Map<String, String> getHeaders();
    public String getBody();
    
    // 构建器模式
    public static Builder builder();
    public static class Builder {
        public Builder status(int status);
        public Builder header(String name, String value);
        public Builder body(String body);
        public HttpResponseEx build();
    }
}
```

### HttpRouteHandler

HTTP 路由处理器接口。

```java
public interface HttpRouteHandler {
    /**
     * 处理 HTTP 请求
     * @param request HTTP 请求
     * @return HTTP 响应
     */
    HttpResponseEx handle(@NotNull HttpRequestEx request);
}
```

### HttpMiddleware

HTTP 中间件接口。

```java
public interface HttpMiddleware {
    /**
     * 处理请求
     * @param request HTTP 请求
     * @param response HTTP 响应
     * @param next 下一个中间件
     * @return 处理后的响应
     */
    HttpResponseEx handle(@NotNull HttpRequestEx request, 
                         @NotNull HttpResponseEx response, 
                         @NotNull HttpMiddlewareChain next);
}
```

## MQTT 扩展

### MqttExtension

MQTT 扩展实现，支持消息发布/订阅模式。

```java
@Singleton
public class MqttExtension implements ExtensionMain, ProtocolExtension, NetworkExtension,
        GracefulShutdownExtension {
    
    private final MqttServer mqttServer;
    private final MqttMessageHandler messageHandler;
    private final MqttConnectionManager connectionManager;
    
    @Inject
    public MqttExtension(@NotNull MqttServer mqttServer,
                        @NotNull MqttMessageHandler messageHandler,
                        @NotNull MqttConnectionManager connectionManager);
}
```

### MqttServer

MQTT 服务器实现。

```java
@Singleton
public class MqttServer {
    private volatile boolean started = false;
    private int port = 1883;
    private String host = "0.0.0.0";
    
    public void start();
    public void stop();
    public boolean isStarted();
    public int getPort();
    public void setPort(int port);
    public String getHost();
    public void setHost(@NotNull String host);
}
```

### MqttMessageHandler

MQTT 消息处理器。

```java
@Singleton
public class MqttMessageHandler {
    public void handleConnect(@NotNull ChannelHandlerContext ctx, @NotNull Object message);
    public void handlePublish(@NotNull ChannelHandlerContext ctx, @NotNull Object message);
    public void handleSubscribe(@NotNull ChannelHandlerContext ctx, @NotNull Object message);
    public void handleUnsubscribe(@NotNull ChannelHandlerContext ctx, @NotNull Object message);
    public void handlePing(@NotNull ChannelHandlerContext ctx, @NotNull Object message);
    public void handleDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull Object message);
    public void sendMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message);
    public void broadcastMessage(@NotNull Object message);
}
```

### MqttConnectionManager

MQTT 连接管理器。

```java
@Singleton
public class MqttConnectionManager {
    public void addConnection(@NotNull String clientId, @NotNull ChannelHandlerContext ctx);
    public void removeConnection(@NotNull String clientId);
    public ChannelHandlerContext getConnection(@NotNull String clientId);
    public boolean isConnected(@NotNull String clientId);
    public int getActiveConnectionCount();
    public Set<String> getActiveClientIds();
    public void setClientSession(@NotNull String clientId, @NotNull String sessionData);
    public String getClientSession(@NotNull String clientId);
    public void closeAllConnections();
    public void gracefulCloseAllConnections();
}
```

## TCP 扩展

### TcpExtension

TCP 扩展实现，支持 gRPC + Protobuf 协议。

```java
@Singleton
public class TcpExtension implements ExtensionMain, ProtocolExtension, NetworkExtension,
        GracefulShutdownExtension {
    
    private final TcpServer tcpServer;
    private final TcpMessageHandler messageHandler;
    private final TcpConnectionManager connectionManager;
    private final TcpProtocolHandler protocolHandler;
    
    @Inject
    public TcpExtension(@NotNull TcpServer tcpServer,
                       @NotNull TcpMessageHandler messageHandler,
                       @NotNull TcpConnectionManager connectionManager,
                       @NotNull TcpProtocolHandler protocolHandler);
}
```

### TcpProtocolHandler

TCP 协议处理器抽象类。

```java
@Singleton
public abstract class TcpProtocolHandler {
    public abstract void handleConnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId);
    public abstract void handleDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId);
    public abstract void handleMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message);
    public abstract void handleException(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause);
    public abstract String getProtocolName();
    public abstract String getProtocolVersion();
    public abstract boolean supports(@NotNull Class<?> messageType);
}
```

### GrpcTcpProtocolHandler

gRPC TCP 协议处理器实现。

```java
@Singleton
public class GrpcTcpProtocolHandler extends TcpProtocolHandler {
    private final ConcurrentHashMap<String, ChannelHandlerContext> grpcConnections = new ConcurrentHashMap<>();
    
    @Override
    public void handleConnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId);
    @Override
    public void handleDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId);
    @Override
    public void handleMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message);
    @Override
    public void handleException(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause);
    @Override
    public String getProtocolName();
    @Override
    public String getProtocolVersion();
    @Override
    public boolean supports(@NotNull Class<?> messageType);
    
    public int getActiveGrpcConnectionCount();
    public void closeAllGrpcConnections();
}
```

## WebSocket 扩展

### WebSocketExtension

WebSocket 扩展实现，支持实时双向通信。

```java
@Singleton
public class WebSocketExtension implements ExtensionMain, ProtocolExtension, NetworkExtension,
        GracefulShutdownExtension {
    
    private final WebSocketServer webSocketServer;
    private final WebSocketMessageHandler messageHandler;
    private final WebSocketConnectionManager connectionManager;
    
    @Inject
    public WebSocketExtension(@NotNull WebSocketServer webSocketServer,
                            @NotNull WebSocketMessageHandler messageHandler,
                            @NotNull WebSocketConnectionManager connectionManager);
}
```

### WebSocketServer

WebSocket 服务器实现。

```java
@Singleton
public class WebSocketServer {
    private volatile boolean started = false;
    private int port = 8080;
    private String host = "0.0.0.0";
    private String path = "/websocket";
    
    public void start();
    public void stop();
    public boolean isStarted();
    public int getPort();
    public void setPort(int port);
    public String getHost();
    public void setHost(@NotNull String host);
    public String getPath();
    public void setPath(@NotNull String path);
}
```

### WebSocketMessageHandler

WebSocket 消息处理器。

```java
@Singleton
public class WebSocketMessageHandler {
    public void handleMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message);
    public void sendTextMessage(@NotNull ChannelHandlerContext ctx, @NotNull String message);
    public void sendBinaryMessage(@NotNull ChannelHandlerContext ctx, @NotNull byte[] data);
    public void broadcastMessage(@NotNull String message);
}
```

### WebSocketConnectionManager

WebSocket 连接管理器。

```java
@Singleton
public class WebSocketConnectionManager {
    public void addConnection(@NotNull String clientId, @NotNull ChannelHandlerContext ctx);
    public void removeConnection(@NotNull String clientId);
    public ChannelHandlerContext getConnection(@NotNull String clientId);
    public boolean isConnected(@NotNull String clientId);
    public int getActiveConnectionCount();
    public Set<String> getActiveClientIds();
    public void setConnectionState(@NotNull String clientId, @NotNull String state);
    public String getConnectionState(@NotNull String clientId);
    public void closeAllConnections();
    public void gracefulCloseAllConnections();
}
```

## 自定义扩展

### CustomProtocolExtension

自定义协议扩展实现，支持用户定义的协议和编解码器。

```java
@Singleton
public class CustomProtocolExtension implements ExtensionMain, ProtocolExtension, NetworkExtension,
        GracefulShutdownExtension {
    
    private final CustomServer customServer;
    private final CustomMessageHandler messageHandler;
    private final CustomConnectionManager connectionManager;
    private final CustomCodec customCodec;
    
    @Inject
    public CustomProtocolExtension(@NotNull CustomServer customServer,
                                  @NotNull CustomMessageHandler messageHandler,
                                  @NotNull CustomConnectionManager connectionManager,
                                  @NotNull CustomCodec customCodec);
}
```

### CustomCodec

自定义编解码器抽象类。

```java
@Singleton
public abstract class CustomCodec {
    public abstract void decode(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf in, 
                               @NotNull java.util.List<Object> out) throws Exception;
    public abstract void encode(@NotNull ChannelHandlerContext ctx, @NotNull Object msg, 
                               @NotNull ByteBuf out) throws Exception;
    public abstract String getCodecName();
    public abstract String getCodecVersion();
    public abstract boolean supports(@NotNull Class<?> messageType);
}
```

### DefaultCustomCodec

默认自定义编解码器实现。

```java
@Singleton
public class DefaultCustomCodec extends CustomCodec {
    @Override
    public void decode(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf in, 
                      @NotNull java.util.List<Object> out) throws Exception;
    @Override
    public void encode(@NotNull ChannelHandlerContext ctx, @NotNull Object msg, 
                      @NotNull ByteBuf out) throws Exception;
    @Override
    public String getCodecName();
    @Override
    public String getCodecVersion();
    @Override
    public boolean supports(@NotNull Class<?> messageType);
}
```

## 工具类

### ByteBuddyFactory

ByteBuddy 工厂类，用于创建动态代理。

```java
public class ByteBuddyFactory {
    public static <T> T getOrCreateInstance(Class<T> originalClass, 
                                          ClassLoader classLoader, 
                                          String extensionId, 
                                          Object... args);
    public static <T> Class<? extends T> createEnhancedClass(Class<T> originalClass,
                                                           ClassLoader classLoader,
                                                           String extensionId);
    public static void clearCache();
    public static void clearCacheForClass(String className);
    public static CacheStats getCacheStats();
}
```

### ExtensionCreationManager

扩展创建管理器。

```java
public class ExtensionCreationManager {
    public <T> T createEnhancedExtension(Class<T> extensionClass,
                                           ClassLoader classLoader,
                                           String extensionId,
                                           Object... dependencies);
    public <T> T createExtensionWrapper(Class<T> extensionClass, String extensionId);
}
```

### ExtensionMethodInterceptor

扩展方法拦截器。

```java
public class ExtensionMethodInterceptor {
    public ExtensionMethodInterceptor(Class<?> originalClass, String extensionId);
    public Object intercept(@NotNull Object instance,
                          @NotNull Method method,
                          @NotNull Object[] args,
                          @NotNull MethodCallable callable) throws Exception;
}
```

## 配置类

### ServerConfiguration

服务器配置类。

```java
public class ServerConfiguration {
    private int httpPort = 8080;
    private int mqttPort = 1883;
    private int tcpPort = 9999;
    private int websocketPort = 8080;
    private int customPort = 9999;
    private String host = "0.0.0.0";
    
    // getters and setters
}
```

### ExtensionMetadata

扩展元数据类。

```java
public class ExtensionMetadata {
    private String id;
    private String name;
    private String version;
    private String author;
    private String description;
    private int priority;
    private int startPriority;
    private String mainClass;
    
    public static Builder builder();
    public static class Builder {
        public Builder id(String id);
        public Builder name(String name);
        public Builder version(String version);
        public Builder author(String author);
        public Builder description(String description);
        public Builder priority(int priority);
        public Builder startPriority(int startPriority);
        public Builder mainClass(String mainClass);
        public ExtensionMetadata build();
    }
}
```

## 异常类

### ExtensionException

扩展异常基类。

```java
public class ExtensionException extends Exception {
    public ExtensionException(String message);
    public ExtensionException(String message, Throwable cause);
}
```

### ExtensionStartupException

扩展启动异常。

```java
public class ExtensionStartupException extends ExtensionException {
    public ExtensionStartupException(String message);
    public ExtensionStartupException(String message, Throwable cause);
}
```

### ExtensionShutdownException

扩展关闭异常。

```java
public class ExtensionShutdownException extends ExtensionException {
    public ExtensionShutdownException(String message);
    public ExtensionShutdownException(String message, Throwable cause);
}
```

---

**注意**: 本文档提供了完整的 API 参考，包括所有接口、类和方法。具体实现细节请参考源代码。
