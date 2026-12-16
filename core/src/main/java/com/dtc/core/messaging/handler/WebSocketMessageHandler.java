package com.dtc.core.messaging.handler;

import java.nio.charset.StandardCharsets;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.api.spi.GatewayBinaryDispatcher;
import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.network.exception.ApiException;
import com.dtc.core.network.exception.NetworkMessageExceptionSupport;
import com.dtc.core.network.netty.ChannelExceptions;

import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketFrame;
import io.netty.util.ReferenceCounted;
import io.netty.util.ReferenceCountUtil;

/**
 * WebSocket 消息处理器。
 * <p>支持文本帧注解路由、{@link BinaryWebSocketFrame} 经 {@link GatewayBinaryDispatcher} 二进制网关快路径分流，
 * 并在 {@code finally} 中严格释放入站 {@link WebSocketFrame} 引用计数。
 */
@Singleton
public class WebSocketMessageHandler {

    private static final Logger log = LoggerFactory.getLogger(WebSocketMessageHandler.class);

    private final MessageHandlerRegistry messageHandlerRegistry;
    private final NetworkMessageExceptionSupport exceptionSupport;
    private volatile @Nullable GatewayBinaryDispatcher binaryDispatcher;

    @Inject
    public WebSocketMessageHandler(
            @Nullable MessageHandlerRegistry messageHandlerRegistry,
            @NotNull NetworkMessageExceptionSupport exceptionSupport) {
        this.messageHandlerRegistry = messageHandlerRegistry;
        this.exceptionSupport = exceptionSupport;
    }

    @com.google.inject.Inject(optional = true)
    public void setBinaryDispatcher(@Nullable GatewayBinaryDispatcher binaryDispatcher) {
        this.binaryDispatcher = binaryDispatcher;
    }

    @Nullable
    public GatewayBinaryDispatcher getBinaryDispatcher() {
        return binaryDispatcher;
    }

    /**
     * 处理 WebSocket 消息。
     */
    public void handleMessage(@NotNull NetworkMessageEvent event) {
        log.debug("Processing WebSocket message: {}", event.getEventId());
        Object message = event.getMessage();

        try {
            ChannelHandlerContext ctx = event.getChannelContext();
            if (ctx == null) {
                log.warn("WebSocket event missing channel context: {}", event.getEventId());
                return;
            }

            if (message instanceof WebSocketFrame webSocketFrame) {
                if (webSocketFrame.refCnt() > 0) {
                    log.debug("Processing WebSocket frame: {}", webSocketFrame.getClass().getSimpleName());
                    if (webSocketFrame instanceof TextWebSocketFrame textFrame) {
                        handleTextFrame(ctx, textFrame);
                    } else {
                        handleOtherFrame(ctx, webSocketFrame);
                    }
                }
            } else {
                log.warn("Unexpected message type in WebSocket handler: {}",
                        message != null ? message.getClass().getSimpleName() : "null");
            }

        } catch (Exception e) {
            log.error("Error processing WebSocket message: {}", event.getEventId(), e);
            handleError(event, e);
        } finally {
            releaseQuietly(message);
        }
    }

    private void handleTextFrame(@NotNull ChannelHandlerContext ctx, @NotNull TextWebSocketFrame textFrame) {
        String text = textFrame.text();
        log.debug("Received WebSocket text message: {}", text);

        try {
            if (messageHandlerRegistry != null) {
                MessageHandlerRegistry.HandlerMethod handler =
                        messageHandlerRegistry.findHandler("WebSocket", text.trim());

                if (handler != null) {
                    try {
                        Object result = handler.invoke(ctx, text);
                        if (result == null && handler.getMethod().getReturnType() == void.class) {
                            return;
                        }
                        if (result instanceof String response) {
                            ctx.writeAndFlush(new TextWebSocketFrame(response));
                        }
                        return;
                    } catch (Exception e) {
                        Throwable cause = ChannelExceptions.rootCause(e);
                        if (cause instanceof ApiException) {
                            log.debug("WebSocket handler business exception: {}", cause.getMessage());
                        } else {
                            log.error("Failed to invoke WebSocket handler", e);
                        }
                        sendErrorResponse(ctx, cause);
                        return;
                    }
                }
            }

            log.debug("No annotation-driven handler found for WebSocket message: {}, using default handler", text);
            String response = processWebSocketMessage(text);
            ctx.writeAndFlush(new TextWebSocketFrame(response));
            log.debug("WebSocket text message processed successfully");

        } catch (Exception e) {
            log.error("Error processing WebSocket text frame", e);
            sendErrorResponse(ctx, e);
        }
    }

    /**
     * 处理其他类型的帧（含 {@link BinaryWebSocketFrame} 二进制网关帧分流）。
     */
    private void handleOtherFrame(@NotNull ChannelHandlerContext ctx, @NotNull WebSocketFrame frame) {
        log.debug("Processing WebSocket frame type: {}", frame.getClass().getSimpleName());
        if (frame instanceof BinaryWebSocketFrame binaryFrame) {
            GatewayBinaryDispatcher dispatcher = this.binaryDispatcher;
            if (dispatcher != null) {
                try {
                    dispatcher.tryDispatch(ctx, "WEBSOCKET", binaryFrame.content());
                } catch (Exception e) {
                    log.error("Error dispatching BinaryWebSocketFrame", e);
                    sendErrorResponse(ctx, e);
                }
            }
        }
    }

    @NotNull
    private String processWebSocketMessage(@NotNull String message) {
        try {
            return "Echo: " + message;
        } catch (Exception e) {
            log.error("Error processing WebSocket message", e);
            return "Error: " + e.getMessage();
        }
    }

    private void sendErrorResponse(@NotNull ChannelHandlerContext ctx, @NotNull Throwable error) {
        try {
            byte[] payload = exceptionSupport.toErrorPayload("WEBSOCKET", error);
            ctx.writeAndFlush(new TextWebSocketFrame(new String(payload, StandardCharsets.UTF_8)));
        } catch (Exception e) {
            log.error("Failed to send error response to WebSocket client: {}", ctx.channel().remoteAddress(), e);
        }
    }

    private void handleError(@NotNull NetworkMessageEvent event, @NotNull Exception error) {
        log.error("Error handling WebSocket message: {}", event.getEventId(), error);
        try {
            ChannelHandlerContext ctx = event.getChannelContext();
            if (ctx != null && ctx.channel().isActive()) {
                sendErrorResponse(ctx, error);
            }
        } catch (Exception e) {
            log.error("Failed to send error response to WebSocket client", e);
        }
    }

    private static void releaseQuietly(@Nullable Object resource) {
        if (resource instanceof ReferenceCounted rc && rc.refCnt() > 0) {
            ReferenceCountUtil.safeRelease(rc);
        }
    }
}
