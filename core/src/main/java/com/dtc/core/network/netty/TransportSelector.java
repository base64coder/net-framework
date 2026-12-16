package com.dtc.core.network.netty;

import java.util.concurrent.ThreadFactory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;

import io.netty.channel.EventLoopGroup;
import io.netty.channel.epoll.Epoll;
import io.netty.channel.epoll.EpollDatagramChannel;
import io.netty.channel.epoll.EpollEventLoopGroup;
import io.netty.channel.epoll.EpollServerSocketChannel;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.DatagramChannel;
import io.netty.channel.socket.ServerSocketChannel;
import io.netty.channel.socket.nio.NioDatagramChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.util.concurrent.DefaultThreadFactory;
import jakarta.inject.Singleton;

/**
 * Netty 传输层自适应选择器。
 * <p>在 Linux 且 Epoll 可用并开启开关时自动采用 {@link EpollEventLoopGroup} /
 * {@link EpollServerSocketChannel} / {@link EpollDatagramChannel}；
 * 在 Windows 或 Epoll 不可用环境平滑回退到 NIO 传输实现。
 */
@Singleton
public class TransportSelector {

    private static final Logger log = LoggerFactory.getLogger(TransportSelector.class);

    public static final String EPOLL_ENABLED_PROPERTY = "dtc.netty.epollEnabled";

    private volatile boolean epollEnabled;

    public TransportSelector() {
        this(parseBooleanProperty(EPOLL_ENABLED_PROPERTY, true));
    }

    public TransportSelector(boolean epollEnabled) {
        this.epollEnabled = epollEnabled;
    }

    private static boolean parseBooleanProperty(@NotNull String key, boolean defaultValue) {
        String raw = System.getProperty(key);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        return Boolean.parseBoolean(raw.trim());
    }

    /**
     * 当前运行环境底层是否具备 Linux Epoll 原生库能力。
     */
    public static boolean isEpollAvailable() {
        try {
            return Epoll.isAvailable();
        } catch (Throwable t) {
            log.debug("Epoll availability check failed, falling back to NIO", t);
            return false;
        }
    }

    /**
     * 当前是否实际启用 Epoll 传输。
     */
    public boolean useEpoll() {
        return epollEnabled && isEpollAvailable();
    }

    public boolean isEpollEnabled() {
        return epollEnabled;
    }

    public void setEpollEnabled(boolean epollEnabled) {
        this.epollEnabled = epollEnabled;
    }

    @NotNull
    public EventLoopGroup createBossGroup(int nThreads) {
        return createEventLoopGroup(nThreads, "netty-boss");
    }

    @NotNull
    public EventLoopGroup createWorkerGroup(int nThreads) {
        return createEventLoopGroup(nThreads, "netty-worker");
    }

    @NotNull
    @SuppressWarnings("deprecation")
    public EventLoopGroup createEventLoopGroup(int nThreads, @NotNull String threadPoolName) {
        ThreadFactory threadFactory = new DefaultThreadFactory(threadPoolName, false);
        if (useEpoll()) {
            log.info("Using Linux Epoll EventLoopGroup for '{}' (threads={})", threadPoolName, nThreads);
            return new EpollEventLoopGroup(nThreads, threadFactory);
        }
        log.info("Using NIO EventLoopGroup for '{}' (threads={})", threadPoolName, nThreads);
        return new NioEventLoopGroup(nThreads, threadFactory);
    }

    @NotNull
    public Class<? extends ServerSocketChannel> serverSocketChannelClass() {
        return useEpoll() ? EpollServerSocketChannel.class : NioServerSocketChannel.class;
    }

    @NotNull
    public Class<? extends DatagramChannel> datagramChannelClass() {
        return useEpoll() ? EpollDatagramChannel.class : NioDatagramChannel.class;
    }

    @NotNull
    public String transportName() {
        return useEpoll() ? "EPOLL" : "NIO";
    }
}
