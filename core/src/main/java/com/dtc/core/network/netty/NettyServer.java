package com.dtc.core.network.netty;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.ProtocolExtension;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.extensions.ExtensionManager;
import com.dtc.core.extensions.NetworkExtension;
import com.dtc.core.messaging.NetworkMessageHandler;
import com.dtc.core.network.netty.codec.CodecFactory;

import io.netty.bootstrap.Bootstrap;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.WriteBufferWaterMark;
import io.netty.channel.socket.DatagramChannel;
import io.netty.channel.socket.DatagramPacket;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import io.netty.handler.timeout.IdleStateHandler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Netty 服务器类：支持 Linux Epoll / Windows NIO 自适应、可选 TLS/WSS、IdleState 僵死连接清理、
 * 池化堆外内存分配与高低写水位保护。
 *
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class NettyServer {

    private static final Logger log = LoggerFactory.getLogger(NettyServer.class);
    private static final IdleConnectionCloser IDLE_CLOSER = new IdleConnectionCloser();

    private final @NotNull CodecFactory codecFactory;
    private final @NotNull NetworkMessageHandler messageHandler;
    private final @NotNull ExtensionManager extensionManager;
    private final @NotNull PipelineConfigurer pipelineConfigurer;
    private @NotNull NettyTransportConfig transportConfig;
    private @NotNull TransportSelector transportSelector;

    private final AtomicBoolean started = new AtomicBoolean(false);
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private final Map<Integer, Channel> serverChannels = new ConcurrentHashMap<>();
    private final Map<Integer, ProtocolExtension> portExtensions = new ConcurrentHashMap<>();

    @Inject
    public NettyServer(@NotNull CodecFactory codecFactory, @NotNull NetworkMessageHandler messageHandler,
            @NotNull ExtensionManager extensionManager, @NotNull PipelineConfigurer pipelineConfigurer) {
        this(codecFactory, messageHandler, extensionManager, pipelineConfigurer,
                new NettyTransportConfig(), new TransportSelector());
    }

    public NettyServer(@NotNull CodecFactory codecFactory, @NotNull NetworkMessageHandler messageHandler,
            @NotNull ExtensionManager extensionManager, @NotNull PipelineConfigurer pipelineConfigurer,
            @NotNull NettyTransportConfig transportConfig, @NotNull TransportSelector transportSelector) {
        this.codecFactory = codecFactory;
        this.messageHandler = messageHandler;
        this.extensionManager = extensionManager;
        this.pipelineConfigurer = pipelineConfigurer;
        this.transportConfig = transportConfig;
        this.transportSelector = transportSelector;
    }

    @com.google.inject.Inject(optional = true)
    public void setTransportConfig(@NotNull NettyTransportConfig transportConfig) {
        this.transportConfig = transportConfig;
    }

    @com.google.inject.Inject(optional = true)
    public void setTransportSelector(@NotNull TransportSelector transportSelector) {
        this.transportSelector = transportSelector;
    }

    @NotNull
    public NettyTransportConfig getTransportConfig() {
        return transportConfig;
    }

    @NotNull
    public TransportSelector getTransportSelector() {
        return transportSelector;
    }

    /**
     * 启动服务器（自适应 Epoll/NIO，按已启用协议扩展绑定 TCP/UDP 端口）。
     */
    public void start() throws Exception {
        if (started.compareAndSet(false, true)) {
            log.info("Starting Netty server with dynamic protocol support (transport={})...",
                    transportSelector.transportName());

            bossGroup = transportSelector.createBossGroup(1);
            workerGroup = transportSelector.createWorkerGroup(0);

            try {
                SslContext sslContext = transportConfig.buildSslContext();

                Map<String, NetworkExtension> extensions = extensionManager.getAllExtensions();
                log.info("Found {} registered extensions", extensions.size());

                List<ProtocolExtension> protocolExtensions = scanProtocolExtensions(extensions);
                log.info("Found {} protocol extensions", protocolExtensions.size());

                if (protocolExtensions.isEmpty()) {
                    log.warn("No enabled+started protocol extensions found; no protocol ports will be bound.");
                } else {
                    for (ProtocolExtension extension : protocolExtensions) {
                        try {
                            if (isUdpProtocol(extension)) {
                                startUdpServer(extension);
                            } else {
                                startProtocolServer(extension, sslContext);
                            }
                        } catch (Exception e) {
                            log.error("Failed to bind {} on port {} — skipping this protocol",
                                    extension.getProtocolName(), extension.getDefaultPort(), e);
                        }
                    }
                    if (serverChannels.isEmpty()) {
                        throw new IllegalStateException(
                                "No protocol ports could be bound; check port conflicts or extension configuration");
                    }
                }

                logPortBindingSummary();
                log.info("Netty server started successfully with {} active ports", serverChannels.size());

            } catch (Exception e) {
                log.error("Failed to start Netty server", e);
                shutdownEventLoopsQuietly();
                started.set(false);
                throw e;
            }
        }
    }

    /**
     * 停止服务器。
     */
    public void stop() throws Exception {
        if (started.compareAndSet(true, false)) {
            log.info("Stopping Netty server...");

            try {
                for (Map.Entry<Integer, Channel> entry : serverChannels.entrySet()) {
                    int port = entry.getKey();
                    Channel channel = entry.getValue();
                    log.info("Closing server on port {}", port);
                    channel.close().sync();
                }
                serverChannels.clear();
                portExtensions.clear();

                shutdownEventLoopsQuietly();

                log.info("Netty server stopped successfully");
            } catch (Exception e) {
                log.error("Error stopping Netty server", e);
                throw e;
            }
        }
    }

    private void shutdownEventLoopsQuietly() {
        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
        }
    }

    public boolean isStarted() {
        return started.get();
    }

    public int getActivePortCount() {
        return serverChannels.size();
    }

    @NotNull
    public List<Integer> getActivePorts() {
        return List.copyOf(serverChannels.keySet());
    }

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
            log.info("Found protocol extension: {} on port {}", name, port);
        }

        return protocolExtensions;
    }

    private static boolean isUdpProtocol(@NotNull ProtocolExtension extension) {
        return "udp".equalsIgnoreCase(extension.getProtocolName());
    }

    private void startProtocolServer(
            @NotNull ProtocolExtension extension,
            @Nullable SslContext sslContext) throws Exception {
        int port = extension.getDefaultPort();
        String protocolName = extension.getProtocolName();

        log.info("Starting {} server on port {}", protocolName, port);

        if (serverChannels.containsKey(port)) {
            log.warn("Port {} is already in use, skipping {}", port, protocolName);
            return;
        }

        startServerOnPort(port, extension, sslContext);
    }

    private void startUdpServer(@NotNull ProtocolExtension extension) throws Exception {
        int port = extension.getDefaultPort();
        log.info("Starting UDP server on port {} ({})", port, extension.getProtocolName());

        if (serverChannels.containsKey(port)) {
            log.warn("Port {} is already in use, skipping UDP", port);
            return;
        }

        Bootstrap bootstrap = new Bootstrap();
        bootstrap.group(workerGroup)
                .channel(transportSelector.datagramChannelClass())
                .option(ChannelOption.SO_REUSEADDR, true)
                .option(ChannelOption.ALLOCATOR, PooledByteBufAllocator.DEFAULT)
                .handler(new ChannelInitializer<DatagramChannel>() {
                    @Override
                    protected void initChannel(@NotNull DatagramChannel ch) {
                        if (transportConfig.isWireLogEnabled()) {
                            ch.pipeline().addLast("logging", new LoggingHandler(LogLevel.DEBUG));
                        }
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
        log.info("UDP server started successfully on port {}", port);
    }

    private void startServerOnPort(
            int port,
            @Nullable ProtocolExtension extension,
            @Nullable SslContext sslContext) throws Exception {
        int lowMark = transportConfig.getWriteBufferLowWaterMark();
        int highMark = Math.max(lowMark, transportConfig.getWriteBufferHighWaterMark());

        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup)
                .channel(transportSelector.serverSocketChannelClass())
                .option(ChannelOption.SO_BACKLOG, transportConfig.getSoBacklog())
                .option(ChannelOption.ALLOCATOR, PooledByteBufAllocator.DEFAULT)
                .childOption(ChannelOption.ALLOCATOR, PooledByteBufAllocator.DEFAULT)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                .childOption(ChannelOption.WRITE_BUFFER_WATER_MARK, new WriteBufferWaterMark(lowMark, highMark))
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(@NotNull SocketChannel ch) {
                        ChannelPipeline pipeline = ch.pipeline();

                        if (sslContext != null) {
                            pipeline.addLast("ssl", sslContext.newHandler(ch.alloc()));
                        }

                        // 仅在显式开启调试属性 dtc.netty.wireLogEnabled=true 时才挂载 Wire 日志
                        if (transportConfig.isWireLogEnabled()) {
                            pipeline.addLast("logging", new LoggingHandler(LogLevel.DEBUG));
                        }

                        int readerIdle = transportConfig.getReaderIdleSeconds();
                        int writerIdle = transportConfig.getWriterIdleSeconds();
                        int allIdle = transportConfig.getAllIdleSeconds();
                        if (readerIdle > 0 || writerIdle > 0 || allIdle > 0) {
                            pipeline.addLast("idleState",
                                    new IdleStateHandler(readerIdle, writerIdle, allIdle, TimeUnit.SECONDS));
                            pipeline.addLast("idleCloser", IDLE_CLOSER);
                        }

                        pipelineConfigurer.configurePipeline(pipeline, extension);

                        pipeline.addLast("handler", new NettyServerHandler(messageHandler, extension));
                    }
                });

        ChannelFuture future = bootstrap.bind(port).sync();
        Channel channel = future.channel();

        serverChannels.put(port, channel);
        if (extension != null) {
            portExtensions.put(port, extension);
        }

        log.info("Server started successfully on port {} with protocol {}", port,
                extension != null ? extension.getProtocolName() : "default");
    }

    @ChannelHandler.Sharable
    static final class IdleConnectionCloser extends ChannelInboundHandlerAdapter {
        @Override
        public void userEventTriggered(@NotNull ChannelHandlerContext ctx, Object evt) throws Exception {
            if (evt instanceof IdleStateEvent idleEvent) {
                if (idleEvent.state() == IdleState.READER_IDLE || idleEvent.state() == IdleState.ALL_IDLE) {
                    log.debug("Closing idle connection {} (state={})",
                            ctx.channel().remoteAddress(), idleEvent.state());
                    ctx.close();
                    return;
                }
            }
            super.userEventTriggered(ctx, evt);
        }
    }
}
