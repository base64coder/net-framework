package com.dtc.core.network.tcp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.netty.ChannelExceptions;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Singleton;

/**
 * 默认纯净 TCP 协议处理器（无隐式后台端口绑定、无 JVM ShutdownHook 副作用）。
 */
@Singleton
public class DefaultTcpProtocolHandler extends TcpProtocolHandler {

    private static final Logger log = LoggerFactory.getLogger(DefaultTcpProtocolHandler.class);

    public DefaultTcpProtocolHandler() {
        super();
    }

    @Override
    public void handleConnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
        log.debug("TCP client connected: {} ({})", clientId, ctx.channel().remoteAddress());
    }

    @Override
    public void handleDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
        log.debug("TCP client disconnected: {}", clientId);
    }

    @Override
    public void handleMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
        log.debug("TCP protocol handler observed message type: {}", message.getClass().getSimpleName());
    }

    @Override
    public void handleException(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause) {
        if (ChannelExceptions.isBenignClientDisconnect(cause)) {
            log.debug("TCP client benign disconnect: {}", ctx.channel().remoteAddress());
        } else {
            log.error("TCP protocol exception from {}", ctx.channel().remoteAddress(), cause);
        }
    }

    @Override
    @NotNull
    public String getProtocolName() {
        return "TCP";
    }

    @Override
    @NotNull
    public String getProtocolVersion() {
        return "1.0.0";
    }

    @Override
    public boolean supports(@NotNull Class<?> messageType) {
        return ByteBuf.class.isAssignableFrom(messageType)
                || byte[].class.isAssignableFrom(messageType)
                || String.class.isAssignableFrom(messageType);
    }
}
