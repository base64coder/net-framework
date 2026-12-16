package com.dtc.core.network.netty;

import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.ChannelAttributes;
import com.dtc.api.ProtocolExtension;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.messaging.NetworkMessageHandler;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import io.netty.util.ReferenceCounted;
import io.netty.util.ReferenceCountUtil;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Netty 服务器入站处理器。
 * <p>修复项：
 * <ol>
 *   <li>使用全局静态 {@link #GLOBAL_CONNECTION_SEQ} 生成唯一连接标识并绑定至 {@link ChannelAttributes#CLIENT_ID}，
 *       确保 {@code channelActive} 与 {@code channelInactive} 传递同一个 {@code clientId}，根除连接表覆盖与泄漏；</li>
 *   <li>当 {@code protocolExtension != null} 时仅交由扩展处理消息（不重复落入 {@code handleRawData}），
 *       无扩展分支与异常分支严格执行 {@link ReferenceCountUtil#safeRelease(Object)} 防止堆外内存泄漏；</li>
 *   <li>响应 {@link IdleStateEvent} 读空闲超时优雅关闭半开僵死连接。</li>
 * </ol>
 */
@Singleton
public class NettyServerHandler extends ChannelInboundHandlerAdapter {

    private static final Logger log = LoggerFactory.getLogger(NettyServerHandler.class);
    private static final AtomicLong GLOBAL_CONNECTION_SEQ = new AtomicLong(0);

    private final @NotNull NetworkMessageHandler messageHandler;
    private final @Nullable ProtocolExtension protocolExtension;

    @Inject
    public NettyServerHandler(@NotNull NetworkMessageHandler messageHandler) {
        this.messageHandler = messageHandler;
        this.protocolExtension = null;
    }

    public NettyServerHandler(@NotNull NetworkMessageHandler messageHandler,
            @Nullable ProtocolExtension protocolExtension) {
        this.messageHandler = messageHandler;
        this.protocolExtension = protocolExtension;
    }

    @Override
    public void channelActive(@NotNull ChannelHandlerContext ctx) {
        String existingId = ctx.channel().attr(ChannelAttributes.CLIENT_ID).get();
        String clientId = (existingId != null && !existingId.isEmpty())
                ? existingId
                : "conn-" + GLOBAL_CONNECTION_SEQ.incrementAndGet() + "-" + ctx.channel().id().asShortText();
        ctx.channel().attr(ChannelAttributes.CLIENT_ID).set(clientId);

        log.info("Client connected: {} (ID: {})", ctx.channel().remoteAddress(), clientId);

        if (protocolExtension != null) {
            try {
                protocolExtension.onConnect(ctx, clientId);
                log.debug("Protocol extension {} handled connection for {}", protocolExtension.getProtocolName(),
                        clientId);
            } catch (Exception e) {
                log.error("Protocol extension failed to handle connection for {}", clientId, e);
            }
        }
    }

    @Override
    public void channelInactive(@NotNull ChannelHandlerContext ctx) {
        String clientId = ctx.channel().attr(ChannelAttributes.CLIENT_ID).getAndSet(null);
        if (clientId == null || clientId.isEmpty()) {
            clientId = "conn-unknown-" + ctx.channel().id().asShortText();
        }
        ctx.channel().attr(ChannelAttributes.USER_ID).set(null);
        ctx.channel().attr(ChannelAttributes.SESSION_ID).set(null);

        log.info("Client disconnected: {} (ID: {})", ctx.channel().remoteAddress(), clientId);

        if (protocolExtension != null) {
            try {
                protocolExtension.onDisconnect(ctx, clientId);
                log.debug("Protocol extension {} handled disconnection for {}", protocolExtension.getProtocolName(),
                        clientId);
            } catch (Exception e) {
                log.error("Protocol extension failed to handle disconnection for {}", clientId, e);
            }
        }
    }

    @Override
    public void channelRead(@NotNull ChannelHandlerContext ctx, @NotNull Object msg) {
        if (protocolExtension != null) {
            try {
                protocolExtension.onMessage(ctx, msg);
                log.debug("Protocol extension {} handled message", protocolExtension.getProtocolName());
            } catch (Exception e) {
                safeReleaseIfNeeded(msg);
                log.error("Protocol extension failed to handle message from {}", ctx.channel().remoteAddress(), e);
                try {
                    protocolExtension.onException(ctx, e);
                } catch (Exception ex) {
                    log.error("Protocol extension failed to handle exception", ex);
                }
            }
            return;
        }

        try {
            if (msg instanceof byte[] rawBytes) {
                boolean success = messageHandler.handleRawData(rawBytes);
                if (!success) {
                    log.warn("Failed to process raw byte[] message");
                }
            } else if (msg instanceof ByteBuf byteBuf) {
                byte[] rawBytes = new byte[byteBuf.readableBytes()];
                byteBuf.readBytes(rawBytes);
                boolean success = messageHandler.handleRawData(rawBytes);
                if (!success) {
                    log.warn("Failed to process raw ByteBuf message");
                }
            } else {
                log.debug("Processing non-byte message without protocolExtension: {}",
                        msg.getClass().getSimpleName());
            }
        } catch (Exception e) {
            log.error("Error processing message from {}", ctx.channel().remoteAddress(), e);
        } finally {
            safeReleaseIfNeeded(msg);
        }
    }

    @Override
    public void userEventTriggered(@NotNull ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent idleEvent) {
            if (idleEvent.state() == IdleState.READER_IDLE || idleEvent.state() == IdleState.ALL_IDLE) {
                log.debug("Idle timeout ({}) on channel {}, closing connection",
                        idleEvent.state(), ctx.channel().remoteAddress());
                ctx.close();
                return;
            }
        }
        super.userEventTriggered(ctx, evt);
    }

    @Override
    public void exceptionCaught(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause) {
        if (ChannelExceptions.isBenignClientDisconnect(cause)) {
            log.debug("Client disconnected abruptly: {}", ctx.channel().remoteAddress());
        } else {
            log.error("Exception in channel from {}", ctx.channel().remoteAddress(), cause);
        }

        if (protocolExtension != null) {
            try {
                protocolExtension.onException(ctx, cause);
            } catch (Exception e) {
                log.error("Protocol extension failed to handle exception", e);
            }
        }

        ctx.close();
    }

    private static void safeReleaseIfNeeded(@Nullable Object msg) {
        if (msg instanceof ReferenceCounted rc && rc.refCnt() > 0) {
            ReferenceCountUtil.safeRelease(rc);
        }
    }
}
