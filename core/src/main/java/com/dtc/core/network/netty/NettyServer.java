package com.dtc.core.network.netty;

import com.dtc.api.ProtocolExtension;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.extensions.ExtensionManager;
import com.dtc.core.extensions.NetworkExtension;
import com.dtc.core.messaging.NetworkMessageHandler;
import com.dtc.core.network.netty.codec.CodecFactory;
import com.dtc.core.network.netty.PipelineConfigurer;
import io.netty.bootstrap.Bootstrap;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.DatagramChannel;
import io.netty.channel.socket.DatagramPacket;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioDatagramChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Netty服务器类
 * 基于Netty实现的统一网络服务器框架 支持动态协议扩展和启动停止端口和协议
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class NettyServer {

    private static final Logger log = LoggerFactory.getLogger(NettyServer.class);
    private static final int MAX_FRAME_LENGTH = 1024 * 1024; // 1MB

    private final @NotNull CodecFactory codecFactory;
    private final @NotNull NetworkMessageHandler messageHandler;
    private final @NotNull ExtensionManager extensionManager;
    private final @NotNull PipelineConfigurer pipelineConfigurer;
    private final AtomicBoolean started = new AtomicBoolean(false);
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private final Map<Integer, Channel> serverChannels = new ConcurrentHashMap<>();
    private final Map<Integer, ProtocolExtension> portExtensions = new ConcurrentHashMap<>();

    @Inject
    public NettyServer(@NotNull CodecFactory codecFactory, @NotNull NetworkMessageHandler messageHandler,
            @NotNull ExtensionManager extensionManager, @NotNull PipelineConfigurer pipelineConfigurer) {
        this.codecFactory = codecFactory;
        this.messageHandler = messageHandler;
        this.extensionManager = extensionManager;
        this.pipelineConfigurer = pipelineConfigurer;
    }

    /**
     * 启动服务器
     * 支持动态协议扩展和启动停止端口和协议
     * 
     * @throws Exception 启动异常
     */
    public void start() throws Exception {
        if (started.compareAndSet(false, true)) {
            log.info("🚀 Starting Netty server with dynamic protocol support...");

            // 创建事件循环组
            bossGroup = new NioEventLoopGroup(1);
            workerGroup = new NioEventLoopGroup();

            try {
                // 获取所有已注册的扩展
                Map<String, NetworkExtension> extensions = extensionManager.getAllExtensions();
                log.info("📦 Found {} registered extensions", extensions.size());

                // 扫描协议扩展
                List<ProtocolExtension> protocolExtensions = scanProtocolExtensions(extensions);
                log.info("🔍 Found {} protocol extensions", protocolExtensions.size());

                if (protocolExtensions.isEmpty()) {
                    log.warn("⚠️  No enabled+started protocol extensions found; no protocol ports will be bound.");
                } else {
                    // 仅为已加载且已启动的协议扩展绑定端口（TCP 与 UDP 分流）
                    for (ProtocolExtension extension : protocolExtensions) {
                        try {
                            if (isUdpProtocol(extension)) {
                                startUdpServer(extension);
                            } else {
                                startProtocolServer(extension);
                            }
                        } catch (Exception e) {
                            log.error("⚠️  Failed to bind {} on port {} — skipping this protocol",
                                    extension.getProtocolName(), extension.getDefaultPort(), e);
                        }
                    }
                    if (serverChannels.isEmpty()) {
                        throw new IllegalStateException(
                                "No protocol ports could be bound; check port conflicts or extension configuration");
                    }
                }

                logPortBindingSummary();

                log.info("✅ Netty server started successfully with {} active ports", serverChannels.size());

            } catch (Exception e) {
                log.error("❌ Failed to start Netty server", e);
                started.set(false);
                throw e;
            }
        }
    }

    /**
     * 停止服务器
     * 
     * @throws Exception 停止异常
     */
    public void stop() throws Exception {
        if (started.compareAndSet(true, false)) {
            log.info("🛑 Stopping Netty server...");

            try {
                // 关闭所有服务器通道
                for (Map.Entry<Integer, Channel> entry : serverChannels.entrySet()) {
                    int port = entry.getKey();
                    Channel channel = entry.getValue();
                    log.info("Closing server on port {}", port);
                    channel.close().sync();
                }
                serverChannels.clear();
                portExtensions.clear();

                // 关闭事件循环组
                if (workerGroup != null) {
                    workerGroup.shutdownGracefully();
                }
                if (bossGroup != null) {
                    bossGroup.shutdownGracefully();
                }

                log.info("✅ Netty server stopped successfully");
            } catch (Exception e) {
                log.error("❌ Error stopping Netty server", e);
                throw e;
            }
        }
    }

    /**
     * 是否已启动
     * 
     * @return 是否已启动
     */
    public boolean isStarted() {
        return started.get();
    }

    /**
     * 获取活动端口数量
     * 
     * @return 活动端口数量
     */
    public int getActivePortCount() {
        return serverChannels.size();
    }

    /**
     * 获取活动端口列表
     * 
     * @return 活动端口列表
     */
    @NotNull
    public List<Integer> getActivePorts() {
        return List.copyOf(serverChannels.keySet());
    }

    /**
     * 当前已绑定端口 → 协议名（与 {@link #serverChannels} / {@link #portExtensions} 一致，供状态展示与日志对齐）。
     */
    @NotNull
    public Map<Integer, String> getActivePortBindings() {
        Map<Integer, String> sorted = new TreeMap<>();
        for (Map.Entry<Integer, Channel> e : serverChannels.entrySet()) {
            int port = e.getKey();
            ProtocolExtension pe = portExtensions.get(port);
            String name = pe != null ? pe.getProtocolName() : "unknown";
            sorted.put(port, name);
        }
        return sorted;
    }

    public boolean isUdpPort(int port) {
        Channel ch = serverChannels.get(port);
        return ch instanceof DatagramChannel;
    }

    /**
     * 与 {@link #logPortBindingSummary()} 写入日志的文案一致，供控制台摘要等与日志对齐。
     */
    @NotNull
    public String formatPortBindingSummaryLine() {
        if (serverChannels.isEmpty()) {
            return "Netty 当前无已绑定协议端口（与扩展扫描结果一致）";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, String> e : getActivePortBindings().entrySet()) {
            String tr = isUdpPort(e.getKey()) ? "UDP" : "TCP";
            sb.append(tr).append(' ').append(e.getKey()).append("→").append(e.getValue()).append(", ");
        }
        if (sb.length() >= 2) {
            sb.setLength(sb.length() - 2);
        }
        return "Netty 实际绑定: " + sb;
    }

    private void logPortBindingSummary() {
        String line = formatPortBindingSummaryLine();
        if (serverChannels.isEmpty()) {
            log.warn(line);
        } else {
            log.info(line);
        }
    }

    // ========== 私有方法 ==========

    /**
     * 扫描协议扩展
     * 
     * @param extensions 所有扩展
     * @return 协议扩展列表
     */
    @NotNull
    private List<ProtocolExtension> scanProtocolExtensions(
            @NotNull Map<String, NetworkExtension> extensions) {
        List<ProtocolExtension> protocolExtensions = new ArrayList<>();

        for (NetworkExtension extension : extensions.values()) {
            if (!extension.isEnabled() || !extension.isStarted()) {
                continue;
            }
            if (!(extension instanceof ProtocolExtension protocolExtension)) {
                continue;
            }
            int port = protocolExtension.getDefaultPort();
            String name = protocolExtension.getProtocolName();
            if (port <= 0 || name == null || name.isBlank()) {
                log.debug("Skip protocol extension with invalid port/name: {} {}", name, port);
                continue;
            }
            protocolExtensions.add(protocolExtension);
            log.info("🔍 Found protocol extension: {} on port {}", name, port);
        }

        return protocolExtensions;
    }

    private static boolean isUdpProtocol(@NotNull ProtocolExtension extension) {
        return "udp".equalsIgnoreCase(extension.getProtocolName());
    }

    /**
     * 为协议扩展启动服务器
     * 
     * @param extension 协议扩展
     * @throws Exception 启动异常
     */
    private void startProtocolServer(@NotNull ProtocolExtension extension) throws Exception {
        int port = extension.getDefaultPort();
        String protocolName = extension.getProtocolName();

        log.info("🚀 Starting {} server on port {}", protocolName, port);

        // 检查端口是否已被占用
        if (serverChannels.containsKey(port)) {
            log.warn("⚠️  Port {} is already in use, skipping {}", port, protocolName);
            return;
        }

        startServerOnPort(port, extension);
    }

    /**
     * 在指定端口启动 UDP 服务器（DatagramChannel）
     */
    private void startUdpServer(@NotNull ProtocolExtension extension) throws Exception {
        int port = extension.getDefaultPort();
        log.info("🚀 Starting UDP server on port {} ({})", port, extension.getProtocolName());

        if (serverChannels.containsKey(port)) {
            log.warn("⚠️  Port {} is already in use, skipping UDP", port);
            return;
        }

        Bootstrap bootstrap = new Bootstrap();
        bootstrap.group(workerGroup)
                .channel(NioDatagramChannel.class)
                .option(ChannelOption.SO_REUSEADDR, true)
                .handler(new ChannelInitializer<NioDatagramChannel>() {
                    @Override
                    protected void initChannel(@NotNull NioDatagramChannel ch) {
                        ch.pipeline().addLast("udpInbound", new SimpleChannelInboundHandler<DatagramPacket>(true) {
                            @Override
                            protected void channelRead0(@NotNull ChannelHandlerContext ctx,
                                    @NotNull DatagramPacket msg) {
                                extension.onMessage(ctx, msg);
                            }

                            @Override
                            public void exceptionCaught(@NotNull ChannelHandlerContext ctx,
                                    @NotNull Throwable cause) {
                                extension.onException(ctx, cause);
                            }
                        });
                    }
                });

        ChannelFuture future = bootstrap.bind(port).sync();
        Channel channel = future.channel();
        serverChannels.put(port, channel);
        portExtensions.put(port, extension);
        log.info("✅ UDP server started successfully on port {}", port);
    }

    /**
     * 在指定端口启动服务器
     * 
     * @param port      端口号
     * @param extension 协议扩展，可以为null
     * @throws Exception 启动异常
     */
    private void startServerOnPort(int port, @Nullable ProtocolExtension extension) throws Exception {
        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup).channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, 128).childOption(ChannelOption.SO_KEEPALIVE, true)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(@NotNull SocketChannel ch) {
                        ChannelPipeline pipeline = ch.pipeline();

                        // 添加日志处理器
                        pipeline.addLast("logging", new LoggingHandler(LogLevel.INFO));

                        // 配置Pipeline
                        pipelineConfigurer.configurePipeline(pipeline, extension);

                        // 添加消息处理器
                        pipeline.addLast("handler", new NettyServerHandler(messageHandler, extension));
                    }
                });

        // 绑定端口并启动服务器
        ChannelFuture future = bootstrap.bind(port).sync();
        Channel channel = future.channel();

        // 记录服务器通道和协议扩展
        serverChannels.put(port, channel);
        if (extension != null) {
            portExtensions.put(port, extension);
        }

        log.info("✅ Server started successfully on port {} with protocol {}", port,
                extension != null ? extension.getProtocolName() : "default");
    }
}
