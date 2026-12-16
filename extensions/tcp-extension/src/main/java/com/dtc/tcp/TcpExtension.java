package com.dtc.tcp;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.ChannelAttributes;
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
import com.dtc.core.extensions.GracefulShutdownExtension;
import com.dtc.core.extensions.NetworkExtension;
import com.dtc.core.extensions.model.ExtensionMetadata;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.messaging.NetworkMessageQueue;
import com.dtc.core.network.tcp.TcpConnectionManager;
import com.dtc.core.network.tcp.TcpMessageHelper;
import com.dtc.core.network.tcp.TcpProtocolHandler;
import com.dtc.core.network.tcp.TcpServer;
import com.dtc.core.statistics.StatisticsAware;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.util.ReferenceCounted;
import io.netty.util.ReferenceCountUtil;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * TCP 协议扩展
 * 实现 TCP 协议扩展的功能和逻辑
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class TcpExtension extends StatisticsAware implements ExtensionMain, ProtocolExtension, NetworkExtension,
        GracefulShutdownExtension {

    private static final Logger log = LoggerFactory.getLogger(TcpExtension.class);

    private final TcpServer tcpServer;
    private final TcpMessageHelper messageHelper;
    private final TcpConnectionManager connectionManager;
    private final TcpProtocolHandler protocolHandler;
    private final NetworkMessageQueue messageQueue;

    private volatile boolean started = false;
    private volatile boolean enabled = true;
    private volatile boolean shutdownPrepared = false;

    // 活跃连接
    private final ConcurrentHashMap<String, ChannelHandlerContext> activeConnections = new ConcurrentHashMap<>();

    @Inject
    public TcpExtension(@NotNull TcpServer tcpServer,
            @NotNull TcpMessageHelper messageHelper,
            @NotNull TcpConnectionManager connectionManager,
            @NotNull TcpProtocolHandler protocolHandler,
            @NotNull NetworkMessageQueue messageQueue,
            @NotNull com.dtc.core.statistics.StatisticsCollector statisticsCollector) {
        super(statisticsCollector);
        this.tcpServer = tcpServer;
        this.messageHelper = messageHelper;
        this.connectionManager = connectionManager;
        this.protocolHandler = protocolHandler;
        this.messageQueue = messageQueue;
    }

    @Override
    public void extensionStart(@NotNull ExtensionStartInput input, @NotNull ExtensionStartOutput output) {
        log.info("Starting TCP Extension v{}", input.getExtensionVersion());

        try {
            // 初始化 TCP 协议处理器
            initializeTcpHandler();

            started = true;
            log.info("TCP Extension started successfully");
        } catch (Exception e) {
            log.error("Failed to start TCP Extension", e);
            output.preventStartup("Failed to initialize TCP handler: " + e.getMessage());
        }
    }

    @Override
    public void extensionStop(@NotNull ExtensionStopInput input, @NotNull ExtensionStopOutput output) {
        log.info("Stopping TCP Extension v{}", input.getExtensionVersion());

        try {
            // 清理 TCP 协议扩展资源
            cleanupTcpHandler();

            started = false;
            log.info("TCP Extension stopped successfully");
        } catch (Exception e) {
            log.error("Failed to stop TCP Extension", e);
            output.preventStop("Failed to cleanup TCP handler: " + e.getMessage());
        }
    }

    @Override
    @NotNull
    public String getProtocolName() {
        return ServiceConfig.TCP.getServiceName();
    }

    @Override
    @NotNull
    public String getProtocolVersion() {
        return "RFC 793";
    }

    @Override
    public int getDefaultPort() {
        return ServiceConfig.TCP.getDefaultPort();
    }

    @Override
    public void onConnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
        log.info("TCP client connected: {} from {}", clientId, ctx.channel().remoteAddress());

        ctx.channel().attr(ChannelAttributes.CLIENT_ID).setIfAbsent(clientId);

        // 保存活跃连接到连接映射
        activeConnections.put(clientId, ctx);
        connectionManager.addConnection(clientId, ctx);

        protocolHandler.handleConnect(ctx, clientId);
    }

    @Override
    public void onDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
        log.info("TCP client disconnected: {}", clientId);

        // 移除活跃连接
        activeConnections.remove(clientId);
        connectionManager.removeConnection(clientId);

        // 通过协议处理器处理断开连接
        protocolHandler.handleDisconnect(ctx, clientId);
    }

    @Override
    public void onMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        log.debug("TCP message received from client: {}", ctx.channel().remoteAddress());

        boolean handedToQueue = false;
        try {
            // 处理 TCP 消息 - 通过 Disruptor 异步处理
            if (message != null) {
                // 创建网络消息事件
                NetworkMessageEvent event = createNetworkMessageEvent(ctx, message);

                // 发布到 Disruptor 队列进行异步处理（publish 返回 false 时队列内部已释放 message）
                handedToQueue = true;
                boolean published = messageQueue.publish(event);
                if (published) {
                    log.debug("TCP message published to Disruptor queue: {}", event.getEventId());
                } else {
                    log.error("Failed to publish TCP message to Disruptor queue");
                    messageHelper.sendErrorResponse(ctx,
                            new IllegalStateException("Service temporarily unavailable"));
                }
            } else {
                log.warn("Received null message in TCP extension");
            }
        } catch (Exception e) {
            log.error("Error handling TCP message from client: {}", ctx.channel().remoteAddress(), e);
            messageHelper.sendErrorResponse(ctx, e);
        } finally {
            if (!handedToQueue && message instanceof ReferenceCounted rc && rc.refCnt() > 0) {
                ReferenceCountUtil.safeRelease(rc);
            }
        }
    }

    @Override
    public void onException(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause) {
        if (com.dtc.core.network.netty.ChannelExceptions.isBenignClientDisconnect(cause)) {
            log.debug("TCP client disconnected: {}", ctx.channel().remoteAddress());
        } else {
            log.error("TCP protocol error from client: {}", ctx.channel().remoteAddress(), cause);
        }

        // 通过协议处理器处理异常
        protocolHandler.handleException(ctx, cause);
    }

    @Override
    @Nullable
    public MessageHandler getMessageHandler() {
        return null;
    }

    /**
     * 初始化 TCP 协议处理器
     */
    private void initializeTcpHandler() {
        log.info("Initializing TCP protocol handler...");
        // 初始化 TCP 协议扩展相关资源
        // 例如设置缓冲区大小、超时时间等
    }

    /**
     * 清理 TCP 协议处理器
     */
    private void cleanupTcpHandler() {
        log.info("Cleaning up TCP protocol handler...");
        // 清理 TCP 协议扩展相关资源
        // 例如关闭连接、清理缓存等
    }

    // NetworkExtension 接口实现
    @Override
    @NotNull
    public String getId() {
        return "tcp-extension";
    }

    @Override
    @NotNull
    public String getName() {
        return "TCP Protocol Extension";
    }

    @Override
    @NotNull
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    @Nullable
    public String getAuthor() {
        return "Network Service Template";
    }

    @Override
    public int getPriority() {
        return 70;
    }

    @Override
    public int getStartPriority() {
        return 1000;
    }

    @Override
    @NotNull
    public ExtensionMetadata getMetadata() {
        return ExtensionMetadata.builder()
                .id(getId())
                .name(getName())
                .version(getVersion())
                .author(getAuthor())
                .priority(getPriority())
                .startPriority(getStartPriority())
                .build();
    }

    @Override
    @NotNull
    public Path getExtensionFolderPath() {
        return Paths.get("extensions", getId());
    }

    @Override
    @Nullable
    public ClassLoader getExtensionClassloader() {
        return this.getClass().getClassLoader();
    }

    @Override
    public void start() throws Exception {
        if (!started) {
            log.info("Starting TCP extension...");
            started = true;
            log.info("TCP extension started successfully");
        }
    }

    @Override
    public void stop() throws Exception {
        if (started) {
            log.info("Stopping TCP extension...");
            started = false;
            log.info("TCP extension stopped successfully");
        }
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        log.info("TCP extension {} {}", getId(), enabled ? "enabled" : "disabled");
    }

    @Override
    public boolean isStarted() {
        return started;
    }

    @Override
    public boolean isStopped() {
        return !started;
    }

    @Override
    public void cleanup(boolean disable) {
        log.info("Cleaning up TCP extension: {} (disable: {})", getId(), disable);
        if (disable) {
            setEnabled(false);
        }
    }

    // ========== GracefulShutdownExtension 接口实现 ==========

    @Override
    public void prepareForShutdown() throws Exception {
        log.info("Preparing TCP extension for shutdown...");
        shutdownPrepared = true;

        // 停止接收新的 TCP 连接
        // 这里可以关闭连接、移除路由等操作
        log.info("TCP extension prepared for shutdown");
    }

    @Override
    public boolean canShutdownSafely() {
        return getActiveRequestCount() == 0 && activeConnections.isEmpty();
    }

    @Override
    public long getActiveRequestCount() {
        return super.getActiveRequestCount();
    }

    @Override
    public boolean waitForRequestsToComplete(long timeoutMs) {
        long startTime = System.currentTimeMillis();

        while (getActiveRequestCount() > 0 && (System.currentTimeMillis() - startTime) < timeoutMs) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }

        return getActiveRequestCount() == 0;
    }

    // ========== 连接管理方法（继承自StatisticsAware基类） ==========

    /**
     * 获取活跃连接数量
     */
    public int getActiveConnectionCount() {
        return activeConnections.size();
    }

    /**
     * 获取所有活跃连接
     */
    public ConcurrentHashMap<String, ChannelHandlerContext> getActiveConnectionsMap() {
        return new ConcurrentHashMap<>(activeConnections);
    }

    /**
     * 优雅关闭所有连接
     */
    public void gracefulCloseAllConnections() {
        log.info("Gracefully closing {} active TCP connections", activeConnections.size());

        for (String clientId : activeConnections.keySet()) {
            try {
                ChannelHandlerContext ctx = activeConnections.get(clientId);
                if (ctx != null && ctx.channel().isActive()) {
                    // 发送关闭通知
                    sendShutdownNotification(ctx, clientId);
                    // 关闭连接
                    ctx.close();
                }
            } catch (Exception e) {
                log.warn("Failed to close connection for client: {}", clientId, e);
            }
        }

        activeConnections.clear();
        log.info("All TCP connections closed gracefully");
    }

    /**
     * 发送关闭通知
     */
    private void sendShutdownNotification(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
        try {
            messageHelper.sendDataResponse(ctx, "Server is shutting down. Connection will be closed.");
            log.debug("Sent shutdown notification to client: {}", clientId);
        } catch (Exception e) {
            log.warn("Failed to send shutdown notification to client: {}", clientId, e);
        }
    }

    // ========== 辅助方法 ==========

    /**
     * 创建网络消息事件
     */
    @NotNull
    private NetworkMessageEvent createNetworkMessageEvent(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        String clientId = ctx.channel().attr(ChannelAttributes.CLIENT_ID).get();
        if (clientId == null || clientId.isBlank()) {
            clientId = ctx.channel().id().asShortText();
        }

        // 计算消息大小
        int messageSize = 0;
        if (message instanceof ByteBuf) {
            messageSize = ((ByteBuf) message).readableBytes();
        } else if (message instanceof byte[]) {
            messageSize = ((byte[]) message).length;
        }

        String remoteAddress = ctx.channel().remoteAddress() != null
                ? ctx.channel().remoteAddress().toString()
                : "unknown";

        return NetworkMessageEvent.builder()
                .protocolType(ServiceConfig.TCP.getServiceName())
                .clientId(clientId)
                .message(message)
                .channelContext(ctx)
                .sourceAddress(remoteAddress)
                .messageSize(messageSize)
                .messageType("TCP_MESSAGE")
                .isRequest(true)
                .priority(4) // TCP 消息优先级
                .build();
    }

}
