package com.dtc.http;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.ExtensionMain;
import com.dtc.api.MessageHandler;
import com.dtc.api.ProtocolExtension;
import com.dtc.api.ServiceConfig;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.api.parameter.ExtensionStartInput;
import com.dtc.api.parameter.ExtensionStartOutput;
import com.dtc.api.parameter.ExtensionStopInput;
import com.dtc.api.parameter.ExtensionStopOutput;
import com.dtc.core.bootstrap.config.HttpServiceConfiguration;
import com.dtc.core.extensions.GracefulShutdownExtension;
import com.dtc.core.extensions.NetworkExtension;
import com.dtc.core.extensions.model.ExtensionMetadata;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.messaging.NetworkMessageQueue;
import com.dtc.core.network.http.HttpMiddlewareManager;
import com.dtc.core.network.http.HttpRequestEx;
import com.dtc.core.network.http.HttpRequestHandler;
import com.dtc.core.network.http.HttpResponseEx;
import com.dtc.core.network.http.HttpResponseHandler;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.http.HttpRouteManager;
import com.dtc.core.network.http.HttpServer;
import com.dtc.core.network.http.middleware.AuthMiddleware;
import com.dtc.core.network.http.middleware.CorsMiddleware;
import com.dtc.core.network.http.middleware.HttpMiddleware;
import com.dtc.core.network.http.middleware.LoggingMiddleware;
import com.dtc.core.network.http.middleware.RateLimitMiddleware;
import com.dtc.core.statistics.StatisticsAware;
import com.dtc.core.statistics.StatisticsCollector;
import com.dtc.core.web.ComponentScanConfig;
import com.dtc.core.web.IoCBeanProvider;
import com.dtc.core.web.WebControllerScanner;
import com.dtc.core.web.argument.HandlerMethodArgumentResolverComposite;
import com.dtc.core.web.exception.ExceptionHandlerResolver;
import com.dtc.core.web.validation.ValidationInterceptor;
import com.dtc.framework.context.ApplicationContext;

import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * HTTP REST 协议扩展
 * 提供 HTTP 请求处理、路由管理、中间件支持等功能
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class HttpExtension extends StatisticsAware implements ExtensionMain, ProtocolExtension, NetworkExtension,
        GracefulShutdownExtension {

    private static final Logger log = LoggerFactory.getLogger(HttpExtension.class);

    @SuppressWarnings("unused") // 保留用于依赖注入，但由NettyServer统一管理
    private final HttpServer httpServer;
    private final HttpRequestHandler requestHandler;
    private final HttpResponseHandler responseHandler;
    private final HttpRouteManager routeManager;
    private final HttpMiddlewareManager middlewareManager;
    private final NetworkMessageQueue messageQueue;
    private final @Nullable ApplicationContext applicationContext;

    private volatile boolean started = false;
    private volatile boolean enabled = true;
    private volatile boolean shutdownPrepared = false;
    private volatile boolean stopped = false;

    // NetworkExtension 需要的字段
    private final String id = "http-extension";
    private final String name = "HTTP REST Protocol Extension";
    private final String version = "1.0.0";
    private final String author = "Network Service Template";
    private final int priority = 60;
    private final int startPriority = 1000;
    private final ExtensionMetadata metadata;
    private final Path extensionFolderPath;

    @Inject
    public HttpExtension(@NotNull HttpServer httpServer,
                         @NotNull HttpRequestHandler requestHandler,
                         @NotNull HttpResponseHandler responseHandler,
                         @NotNull HttpRouteManager routeManager,
                         @NotNull HttpMiddlewareManager middlewareManager,
                         @NotNull NetworkMessageQueue messageQueue,
                         @NotNull StatisticsCollector statisticsCollector,
                         @Nullable ApplicationContext applicationContext) {
        super(statisticsCollector);
        this.httpServer = httpServer;
        this.requestHandler = requestHandler;
        this.responseHandler = responseHandler;
        this.routeManager = routeManager;
        this.middlewareManager = middlewareManager;
        this.messageQueue = messageQueue;
        this.applicationContext = applicationContext;

        // 初始化 NetworkExtension 字段
        this.metadata = ExtensionMetadata.builder()
                .id(id)
                .name(name)
                .version(version)
                .author(author)
                .priority(priority)
                .startPriority(startPriority)
                .description("HTTP REST protocol extension for handling HTTP requests and responses")
                .mainClass("com.dtc.http.HttpExtension")
                .build();
        this.extensionFolderPath = Path.of("extensions/http-extension");
    }

    // ========== ExtensionMain 接口实现 ==========

    @Override
    public void extensionStart(@NotNull ExtensionStartInput input, @NotNull ExtensionStartOutput output) {
        if (!started) {
            started = true;
            log.info("Starting HTTP REST extension...");

            try {
                // 初始化中间件
                initializeMiddleware();

                // 扫描并注册注解驱动的控制器（替代硬编码路由）
                scanAndRegisterControllers();

                log.info("HTTP REST extension started successfully (server managed by NettyServer)");
            } catch (Exception e) {
                log.error("Failed to start HTTP REST extension", e);
                started = false;
                output.preventStartup("Failed to start HTTP REST extension: " + e.getMessage());
                throw new RuntimeException("Failed to start HTTP REST extension", e);
            }
        }
    }

    @Override
    public void extensionStop(@NotNull ExtensionStopInput input, @NotNull ExtensionStopOutput output) {
        if (started) {
            started = false;
            log.info("Stopping HTTP REST extension...");

            try {
                stopped = true;

                log.info("HTTP REST extension stopped successfully (server managed by NettyServer)");
            } catch (Exception e) {
                log.error("Error stopping HTTP REST extension", e);
                throw new RuntimeException("Failed to stop HTTP REST extension", e);
            }
        }
    }

    // ========== ProtocolExtension 接口实现 ==========

    @Override
    @NotNull
    public String getProtocolName() {
        return ServiceConfig.HTTP.getServiceName();
    }

    @Override
    @NotNull
    public String getProtocolVersion() {
        return "1.1";
    }

    @Override
    public int getDefaultPort() {
        return ServiceConfig.HTTP.getDefaultPort();
    }

    @Override
    public void onConnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
        log.info("HTTP client connected: {}", clientId);
        // HTTP 连接处理逻辑
    }

    @Override
    public void onDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
        log.info("HTTP client disconnected: {}", clientId);
        // HTTP 断开连接处理逻辑
    }

    @Override
    public void onMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        String clientAddress = ctx.channel() != null ? ctx.channel().remoteAddress().toString() : "unknown";
        log.debug("HTTP message received from client: {}", clientAddress);

        try {
            // 处理 HTTP 消息 - 使用 Disruptor 异步处理
            if (message instanceof FullHttpRequest) {
                FullHttpRequest nettyRequest = (FullHttpRequest) message;

                // 创建网络消息事件
                NetworkMessageEvent event = createNetworkMessageEvent(ctx, nettyRequest);

                // 发布到 Disruptor 队列进行异步处理
                boolean published = messageQueue.publish(event);
                if (published) {
                    log.debug("HTTP message published to Disruptor queue: {}", event.getEventId());
                } else {
                    log.error("Failed to publish HTTP message to Disruptor queue");
                    // 如果发布失败，发送错误响应
                    sendErrorResponse(ctx, "Service temporarily unavailable");
                }
            } else {
                log.warn("Received unexpected message type in HTTP extension: {}",
                        message.getClass().getSimpleName());
            }
        } catch (Exception e) {
            log.error("Error handling HTTP message from client: {}", clientAddress, e);
            sendErrorResponse(ctx, "Internal server error");
        }
    }

    @Override
    public void onException(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause) {
        String clientAddress = ctx.channel() != null ? ctx.channel().remoteAddress().toString() : "unknown";
        log.error("HTTP exception for client: {}", clientAddress, cause);

        try {
            // 创建错误响应
            ResponseEntity<String> errorEntity = responseHandler.createErrorResponse(500,
                    "Internal Server Error", cause.getMessage());
            // 将 ResponseEntity 转换为 HttpResponseEx
            HttpResponseEx errorResponse = HttpResponseEx.builder()
                    .statusCode(errorEntity.getStatusCode())
                    .statusMessage(errorEntity.getStatusMessage())
                    .body(errorEntity.getBody())
                    .contentType(errorEntity.getContentType())
                    .timestamp(errorEntity.getTimestamp())
                    .build();
            ctx.writeAndFlush(errorResponse);
        } catch (Exception e) {
            log.error("Failed to send error response to client: {}", clientAddress, e);
        }
    }

    @Override
    @Nullable
    public MessageHandler getMessageHandler() {
        return new HttpMessageHandler();
    }

    // ========== NetworkExtension 接口实现 ==========

    @Override
    @NotNull
    public String getId() {
        return id;
    }

    @Override
    @NotNull
    public String getName() {
        return name;
    }

    @Override
    @NotNull
    public String getVersion() {
        return version;
    }

    @Override
    @Nullable
    public String getAuthor() {
        return author;
    }

    @Override
    public int getPriority() {
        return priority;
    }

    @Override
    public int getStartPriority() {
        return startPriority;
    }

    @Override
    @NotNull
    public ExtensionMetadata getMetadata() {
        return metadata;
    }

    @Override
    @NotNull
    public Path getExtensionFolderPath() {
        return extensionFolderPath;
    }

    @Override
    @Nullable
    public ClassLoader getExtensionClassloader() {
        return this.getClass().getClassLoader();
    }

    @Override
    public void start() throws Exception {
        log.info("HttpExtension.start() method called - thread: {}", Thread.currentThread().getName());
        log.info("Current started state: {}", started);

        if (!started) {
            started = true;
            log.info("Starting HTTP REST extension...");

            try {
                // 初始化中间件
                initializeMiddleware();

                // 扫描并注册注解驱动的控制器
                scanAndRegisterControllers();
                
                log.info("HTTP REST extension initialized successfully (server managed by NettyServer)");
            } catch (Exception e) {
                log.error("Failed to initialize HTTP REST extension", e);
                started = false;
                throw e;
            }
        }
    }

    @Override
    public void stop() throws Exception {
        if (started) {
            started = false;
            log.info("Stopping HTTP REST extension...");

            try {
                stopped = true;

                log.info("HTTP REST extension stopped successfully (server managed by NettyServer)");
            } catch (Exception e) {
                log.error("Error stopping HTTP REST extension", e);
                throw e;
            }
        }
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        log.info("HTTP REST extension {} {}", enabled ? "enabled" : "disabled");
    }

    @Override
    public boolean isStarted() {
        return started;
    }

    @Override
    public boolean isStopped() {
        return stopped;
    }

    @Override
    public void cleanup(boolean disable) {
        log.info("Cleaning up HTTP REST extension (disable: {})", disable);

        try {
            if (started) {
                stop();
            }

            if (disable) {
                setEnabled(false);
            }

            // 清理资源
            routeManager.clearRoutes();
            middlewareManager.clearMiddlewares();

            log.info("HTTP REST extension cleanup completed");
        } catch (Exception e) {
            log.error("Error during HTTP REST extension cleanup", e);
        }
    }

    // ========== 私有方法 ==========

    /**
     * 初始化中间件
     * 
     * 从 IoC 容器中加载用户自定义的中间件实现类。
     * 如果用户没有提供自定义实现，则使用框架默认实现。
     */
    private void initializeMiddleware() {
        log.info("Initializing HTTP middleware...");

        if (applicationContext == null) {
            log.warn("ApplicationContext is null, cannot load custom middleware implementations");
            return;
        }

        // 1. 加载 CORS 中间件（手动创建，避免 IoC 容器构造函数解析问题）
        HttpServiceConfiguration httpConfig = null;
        
        // 尝试从 IoC 容器获取 HttpServiceConfiguration
        try {
            log.info("Attempting to get HttpServiceConfiguration from IoC container...");
            httpConfig = applicationContext.getBean(HttpServiceConfiguration.class);
            log.info("Found HttpServiceConfiguration via getBean");
        } catch (Exception e) {
            log.info("HttpServiceConfiguration not found via getBean ({}), trying getBeansOfType...", e.getClass().getSimpleName());
            try {
                // 尝试使用 getBeansOfType 方法
                java.util.Map<String, HttpServiceConfiguration> beans = 
                    applicationContext.getBeansOfType(HttpServiceConfiguration.class);
                if (beans != null && !beans.isEmpty()) {
                    httpConfig = beans.values().iterator().next();
                    log.info("Found HttpServiceConfiguration via getBeansOfType");
                } else {
                    log.info("getBeansOfType returned empty map");
                }
            } catch (Exception e2) {
                log.info("HttpServiceConfiguration not found via getBeansOfType ({}): {}", 
                    e2.getClass().getSimpleName(), e2.getMessage());
            }
        }
        
        // 如果仍然找不到，创建默认配置实例（使用父类加载器确保类型匹配）
        if (httpConfig == null) {
            log.warn("HttpServiceConfiguration not found in IoC container, creating default instance");
            try {
                // 使用父类加载器加载 HttpServiceConfiguration 类，确保类型匹配
                ClassLoader parentClassLoader = Thread.currentThread().getContextClassLoader();
                if (parentClassLoader == null) {
                    parentClassLoader = ClassLoader.getSystemClassLoader();
                }
                Class<?> httpConfigClass = Class.forName(
                    "com.dtc.core.bootstrap.config.HttpServiceConfiguration",
                    true,
                    parentClassLoader
                );
                httpConfig = (HttpServiceConfiguration) httpConfigClass.getDeclaredConstructor().newInstance();
                log.info("Created default HttpServiceConfiguration instance using parent classloader");
            } catch (Exception e) {
                log.error("Failed to create default HttpServiceConfiguration instance", e);
                // 如果连默认实例都创建失败，跳过 CORS 中间件
                return;
            }
        }
        
        // 创建 CorsMiddleware 实例（此时 httpConfig 一定不为 null）
        try {
            log.info("HttpServiceConfiguration found/created, creating CorsMiddleware instance...");
                // 使用反射创建，确保使用正确的类加载器
                // 关键：强制使用父类加载器（主类路径）加载 CorsMiddleware，避免扩展 JAR 中的旧版本
                // 扩展的类加载器的父类加载器是 Thread.currentThread().getContextClassLoader()
                // 这通常是应用主类路径，包含最新编译的 core 模块类
                ClassLoader parentClassLoader = Thread.currentThread().getContextClassLoader();
                if (parentClassLoader == null) {
                    parentClassLoader = ClassLoader.getSystemClassLoader();
                }
                
                log.debug("Using parent ClassLoader: {} to load CorsMiddleware (bypassing extension JAR)", 
                    parentClassLoader.getClass().getName());
                
                // 使用父类加载器加载 CorsMiddleware（确保使用主类路径中的最新版本）
                Class<?> corsMiddlewareClass = Class.forName(
                    "com.dtc.core.network.http.middleware.CorsMiddleware", 
                    true, 
                    parentClassLoader
                );
                log.debug("Loaded CorsMiddleware class: {} from ClassLoader: {}", 
                    corsMiddlewareClass.getName(), corsMiddlewareClass.getClassLoader());
                
                // 检查构造函数
                java.lang.reflect.Constructor<?>[] constructors = corsMiddlewareClass.getDeclaredConstructors();
                log.debug("CorsMiddleware has {} constructors", constructors.length);
                for (java.lang.reflect.Constructor<?> ctor : constructors) {
                    log.debug("Constructor: {} with {} parameters: {}", 
                        ctor, ctor.getParameterCount(), 
                        java.util.Arrays.toString(ctor.getParameterTypes()));
                }
                
                // 获取 HttpServiceConfiguration 的 Class 对象（使用父类加载器，确保类型匹配）
                Class<?> httpConfigClass = httpConfig.getClass();
                Class<?> httpConfigClassFromParent = Class.forName(
                    httpConfigClass.getName(),
                    true,
                    parentClassLoader
                );
                log.debug("HttpServiceConfiguration class from parent loader: {}", httpConfigClassFromParent);
                
                // 获取带参数的构造函数
                java.lang.reflect.Constructor<?> constructor = corsMiddlewareClass.getDeclaredConstructor(
                    httpConfigClassFromParent
                );
                constructor.setAccessible(true);
                log.debug("Found constructor: {} with parameter type: {}", 
                    constructor, constructor.getParameterTypes()[0].getName());
                
                // 创建实例（使用父类加载器加载的类）
                CorsMiddleware corsMiddleware = (CorsMiddleware) constructor.newInstance(httpConfig);
                middlewareManager.addMiddleware(corsMiddleware);
                log.info("Created CORS middleware with configuration");
        } catch (NoSuchMethodError e) {
            // 特殊处理 NoSuchMethodError，可能是类加载器问题
            log.error("NoSuchMethodError when creating CorsMiddleware - possible classloader issue. " +
                     "Please ensure CorsMiddleware class is properly compiled and @Singleton annotation is removed.", e);
            throw new RuntimeException("Failed to create CorsMiddleware due to classloader issue. " +
                                     "Please clean and rebuild the project.", e);
        } catch (Exception e) {
            log.warn("Failed to create CORS middleware: {}", e.getMessage(), e);
            // 注意：不尝试从 IoC 容器获取，因为这会触发 IoC 容器尝试创建 Bean
            // 如果 HttpServiceConfiguration 不可用，CorsMiddleware 也无法创建
            log.debug("CORS middleware will not be available", e);
        }

        // 2. 加载用户自定义的 LoggingMiddleware 实现
        loadCustomMiddleware(LoggingMiddleware.class, "LoggingMiddleware");

        // 3. 加载用户自定义的 AuthMiddleware 实现
        loadCustomMiddleware(AuthMiddleware.class, "AuthMiddleware");

        // 4. 加载用户自定义的 RateLimitMiddleware 实现
        loadCustomMiddleware(RateLimitMiddleware.class, "RateLimitMiddleware");

        log.info("HTTP middleware initialized successfully (total: {})", middlewareManager.getMiddlewareCount());
    }

    /**
     * 从 IoC 容器加载自定义中间件实现
     * 
     * @param middlewareClass 中间件类型
     * @param middlewareName 中间件名称（用于日志）
     */
    private <T extends HttpMiddleware> void loadCustomMiddleware(
            @NotNull Class<T> middlewareClass, @NotNull String middlewareName) {
        try {
            // 尝试从 IoC 容器获取所有该类型的 Bean
            java.util.Map<String, T> beans = applicationContext.getBeansOfType(middlewareClass);
            
            if (beans != null && !beans.isEmpty()) {
                // 如果找到多个实现，使用第一个（也可以根据优先级选择）
                T middleware = beans.values().iterator().next();
                middlewareManager.addMiddleware(middleware);
                log.info("Loaded custom {} implementation: {}", middlewareName, middleware.getClass().getName());
                
                // 如果有多个实现，记录警告
                if (beans.size() > 1) {
                    log.warn("Multiple {} implementations found ({}), using: {}", 
                        middlewareName, beans.size(), middleware.getClass().getName());
                }
            } else {
                log.debug("No custom {} implementation found in IoC container", middlewareName);
            }
        } catch (Exception e) {
            log.debug("Failed to load custom {} from IoC container: {}", middlewareName, e.getMessage());
        }
    }

    /**
     * 扫描并注册注解驱动的控制器
     */
    private void scanAndRegisterControllers() {
        if (applicationContext != null) {
            try {
                log.info("Scanning for @RestController annotated controllers...");

                // 获取参数解析器
                HandlerMethodArgumentResolverComposite argumentResolver =
                        applicationContext.getBean(HandlerMethodArgumentResolverComposite.class);

                // 从 @ComponentScan 注解获取扫描包配置
                ComponentScanConfig scanConfig = 
                    new ComponentScanConfig(applicationContext);
                List<String> basePackages = scanConfig.getBasePackages();
                
                // 创建Bean提供者（自动从 @ComponentScan 配置）
                IoCBeanProvider beanProvider = new IoCBeanProvider(applicationContext);

                // 创建异常处理解析器
                ExceptionHandlerResolver exceptionHandlerResolver =
                        new ExceptionHandlerResolver(beanProvider);

                // 创建验证拦截器
                ValidationInterceptor validationInterceptor =
                        new ValidationInterceptor();

                // 创建控制器扫描器
                WebControllerScanner scanner = new WebControllerScanner(
                        routeManager,
                        beanProvider,
                        argumentResolver,
                        exceptionHandlerResolver,
                        validationInterceptor
                );

                // 扫描并注册控制器（使用配置的包路径）
                // 注意：scanAndRegister 会从 beanProvider.getAllBeans() 获取所有 Bean
                // beanProvider 已经配置了所有包，所以只需要调用一次
                if (!basePackages.isEmpty()) {
                    // 使用第一个包作为参数（实际会扫描所有配置的包）
                    scanner.scanAndRegister(basePackages.get(0));
                } else {
                    log.warn("No base packages configured for controller scanning");
                }

                log.info("Controller scanning completed");
            } catch (Exception e) {
                log.warn("Failed to scan controllers, continuing with manual routes only: {}", e.getMessage());
                log.debug("Controller scanning error details", e);
            }
        } else {
            log.info("ApplicationContext not available, skipping annotation-driven controller scanning");
            log.info("Tip: To enable controller scanning, ensure ApplicationContext is available via dependency injection");
        }
    }

    // ========== 内部类 ==========

    /**
     * HTTP 消息处理器
     */
    public class HttpMessageHandler implements MessageHandler {
        @Override
        @Nullable
        public Object handleMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
            if (message instanceof HttpRequestEx) {
                HttpRequestEx httpRequest = (HttpRequestEx) message;
                try {
                    // 将 HttpRequestEx 转换为 RequestEntity
                    Map<String, Object> protocolAttributes = new HashMap<>();
                    protocolAttributes.put("method", httpRequest.getMethod());
                    protocolAttributes.put("uri", httpRequest.getUri());
                    protocolAttributes.put("queryParameters", httpRequest.getQueryParams());
                    
                    RequestEntity.Builder<String> requestBuilder = new RequestEntity.Builder<String>()
                            .protocol("HTTP")
                            .path(httpRequest.getPath())
                            .headers(httpRequest.getHeaders())
                            .body(httpRequest.getBody())
                            .contentType(httpRequest.getContentType())
                            .protocolAttributes(protocolAttributes);
                    
                    if (httpRequest.getClientId() != null) {
                        requestBuilder.clientId(httpRequest.getClientId());
                    }
                    if (httpRequest.getTimestamp() > 0) {
                        requestBuilder.timestamp(httpRequest.getTimestamp());
                    }
                    
                    RequestEntity<String> requestEntity = requestBuilder.build();
                    
                    // 处理请求
                    ResponseEntity<String> responseEntity = requestHandler.handleRequest(requestEntity);
                    
                    // 将 ResponseEntity 转换为 HttpResponseEx
                    HttpResponseEx response = HttpResponseEx.builder()
                            .statusCode(responseEntity.getStatusCode())
                            .statusMessage(responseEntity.getStatusMessage())
                            .body(responseEntity.getBody())
                            .contentType(responseEntity.getContentType())
                            .timestamp(responseEntity.getTimestamp())
                            .build();
                    
                    log.debug("HTTP request processed: {} {}", httpRequest.getMethod(), httpRequest.getPath());
                    return response;
                } catch (Exception e) {
                    log.error("Error processing HTTP request", e);
                    ResponseEntity<String> errorEntity = responseHandler.createErrorResponse(500, "Internal Server Error", e.getMessage());
                    // 将 ResponseEntity 转换为 HttpResponseEx
                    HttpResponseEx errorResponse = HttpResponseEx.builder()
                            .statusCode(errorEntity.getStatusCode())
                            .statusMessage(errorEntity.getStatusMessage())
                            .body(errorEntity.getBody())
                            .contentType(errorEntity.getContentType())
                            .timestamp(errorEntity.getTimestamp())
                            .build();
                    return errorResponse;
                }
            }
            return null;
        }

        @Override
        @Nullable
        public Object handleOutboundMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
            if (message instanceof HttpResponseEx) {
                HttpResponseEx httpResponse = (HttpResponseEx) message;
                log.debug("HTTP response being sent: {}", httpResponse.getStatusCode());
                return httpResponse;
            }
            return null;
        }

        @Override
        public boolean supports(@NotNull Class<?> messageType) {
            return HttpRequestEx.class.isAssignableFrom(messageType) ||
                    HttpResponseEx.class.isAssignableFrom(messageType);
        }
    }

    // ========== 辅助方法 ==========

    /**
     * 创建网络消息事件
     */
    @NotNull
    private NetworkMessageEvent createNetworkMessageEvent(@NotNull ChannelHandlerContext ctx,
                                                          @NotNull FullHttpRequest nettyRequest) {
        // 生成客户端ID
        String clientId = "client-" + System.currentTimeMillis();

        // 计算消息大小
        int messageSize = nettyRequest.content() != null ? nettyRequest.content().readableBytes() : 0;

        String sourceAddress = ctx.channel() != null && ctx.channel().remoteAddress() != null
                ? ctx.channel().remoteAddress().toString()
                : "unknown";

        return NetworkMessageEvent.builder()
                .protocolType("HTTP")  // 使用大写，与 NetworkMessageConsumer 注册的协议类型匹配
                .clientId(clientId)
                .message(nettyRequest)  // 直接传递 FullHttpRequest，不进行转换
                .channelContext(ctx)
                .sourceAddress(sourceAddress)
                .messageSize(messageSize)
                .messageType("HTTP_REQUEST")
                .isRequest(true)
                .priority(1) // HTTP请求优先级
                .build();
    }

    /**
     * 发送错误响应
     */
    private void sendErrorResponse(@NotNull ChannelHandlerContext ctx, @NotNull String errorMessage) {
        try {
            ResponseEntity<String> errorEntity = responseHandler.createErrorResponse(500, "Internal Server Error",
                    errorMessage);
            // 将 ResponseEntity 转换为 HttpResponseEx
            HttpResponseEx errorResponse = HttpResponseEx.builder()
                    .statusCode(errorEntity.getStatusCode())
                    .statusMessage(errorEntity.getStatusMessage())
                    .body(errorEntity.getBody())
                    .contentType(errorEntity.getContentType())
                    .timestamp(errorEntity.getTimestamp())
                    .build();
            ctx.writeAndFlush(errorResponse);
        } catch (Exception e) {
            log.error("Failed to send error response to client: {}", ctx.channel().remoteAddress(), e);
        }
    }

    /**
     * 从URI中提取路径
     */
    @NotNull
    private String extractPathFromUri(@NotNull String uri) {
        int queryIndex = uri.indexOf('?');
        return queryIndex >= 0 ? uri.substring(0, queryIndex) : uri;
    }

    /**
     * 从URI中提取查询参数
     */
    @NotNull
    private Map<String, String> extractQueryParameters(@NotNull String uri) {
        Map<String, String> queryParams = new HashMap<>();
        int queryIndex = uri.indexOf('?');
        if (queryIndex >= 0 && queryIndex < uri.length() - 1) {
            String queryString = uri.substring(queryIndex + 1);
            String[] pairs = queryString.split("&");
            for (String pair : pairs) {
                String[] keyValue = pair.split("=", 2);
                if (keyValue.length == 2) {
                    queryParams.put(keyValue[0], keyValue[1]);
                }
            }
        }
        return queryParams;
    }

    // ========== GracefulShutdownExtension 实现 ==========

    @Override
    public void prepareForShutdown() throws Exception {
        log.info("Preparing HTTP extension for shutdown...");
        shutdownPrepared = true;

        // 停止接收新的 HTTP 请求
        // 这里可以移除路由、关闭端口等
        log.info("HTTP extension prepared for shutdown");
    }

    @Override
    public boolean canShutdownSafely() {
        return super.getActiveRequestCount() == 0;
    }

    @Override
    public long getActiveRequestCount() {
        return super.getActiveRequestCount();
    }

    @Override
    public boolean waitForRequestsToComplete(long timeoutMs) {
        long startTime = System.currentTimeMillis();

        while (super.getActiveRequestCount() > 0
                && (System.currentTimeMillis() - startTime) < timeoutMs) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }

        return super.getActiveRequestCount() == 0;
    }

    // ========== 统计功能已移至StatisticsAware基类 ==========
}
