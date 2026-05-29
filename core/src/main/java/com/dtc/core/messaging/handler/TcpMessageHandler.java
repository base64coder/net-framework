package com.dtc.core.messaging.handler;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.exception.ApiException;
import com.dtc.core.network.exception.NetworkMessageExceptionSupport;
import com.dtc.core.network.netty.ChannelExceptions;
import com.dtc.core.network.response.ResponseEnvelopeSupport;
import com.dtc.core.network.tcp.TcpFraming;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;

/**
 * TCP 消息处理器：应用层帧为 [类型][数据]，长度域由 Netty Pipeline 处理。
 */
@Singleton
public class TcpMessageHandler {

    private static final Logger log = LoggerFactory.getLogger(TcpMessageHandler.class);

    private final MessageHandlerRegistry messageHandlerRegistry;
    private final NetworkMessageExceptionSupport exceptionSupport;
    private final ResponseEnvelopeSupport responseEnvelopeSupport;

    @Inject
    public TcpMessageHandler(
            @Nullable MessageHandlerRegistry messageHandlerRegistry,
            @NotNull NetworkMessageExceptionSupport exceptionSupport,
            @NotNull ResponseEnvelopeSupport responseEnvelopeSupport) {
        this.messageHandlerRegistry = messageHandlerRegistry;
        this.exceptionSupport = exceptionSupport;
        this.responseEnvelopeSupport = responseEnvelopeSupport;
    }

    public void handleMessage(@NotNull NetworkMessageEvent event) {
        log.debug("Processing TCP message: {}", event.getEventId());
        try {
            Object message = event.getMessage();
            ChannelHandlerContext ctx = event.getChannelContext();
            if (ctx == null) {
                log.warn("TCP event missing channel context: {}", event.getEventId());
                return;
            }
            if (message instanceof ByteBuf byteBuf) {
                handlePayload(ctx, byteBuf, event);
            } else if (message instanceof byte[] bytes) {
                ByteBuf buffer = ctx.alloc().buffer(bytes.length);
                try {
                    buffer.writeBytes(bytes);
                    handlePayload(ctx, buffer, event);
                } finally {
                    buffer.release();
                }
            } else {
                log.warn("Unexpected message type in TCP handler: {}",
                        message != null ? message.getClass().getSimpleName() : "null");
            }
        } catch (Exception e) {
            log.error("Error processing TCP message: {}", event.getEventId(), e);
            handleError(event, e);
        }
    }

    /** 处理载荷：Netty 长度域解码后即为 [类型][数据]。 */
    private void handlePayload(
            @NotNull ChannelHandlerContext ctx,
            @NotNull ByteBuf payload,
            @NotNull NetworkMessageEvent event) {
        try {
            if (payload.readableBytes() < 1) {
                log.warn("TCP payload too short: {} bytes", payload.readableBytes());
                return;
            }
            processTcpMessage(ctx, payload, event);
        } catch (Exception e) {
            log.error("Error processing TCP payload", e);
            sendErrorResponse(ctx, e);
        }
    }

    private void processTcpMessage(
            @NotNull ChannelHandlerContext ctx,
            @NotNull ByteBuf messageBody,
            @NotNull NetworkMessageEvent event) {
        byte messageType = messageBody.readByte();
        log.debug("TCP message type: 0x{}", Integer.toHexString(messageType & 0xFF));

        switch (messageType) {
            case TcpFraming.TYPE_HEARTBEAT -> handleHeartbeatMessage(ctx);
            case TcpFraming.TYPE_DATA -> handleDataMessage(ctx, messageBody, event);
            case TcpFraming.TYPE_CONTROL -> handleControlMessage(ctx);
            case TcpFraming.TYPE_ERROR -> handleErrorMessage(ctx, messageBody);
            default -> {
                log.warn("Unknown TCP message type: 0x{}", Integer.toHexString(messageType & 0xFF));
                handleUnknownMessage(ctx);
            }
        }
    }

    private void handleHeartbeatMessage(@NotNull ChannelHandlerContext ctx) {
        TcpFraming.writeHeartbeatAck(ctx);
        log.debug("TCP heartbeat response sent");
    }

    private void handleDataMessage(
            @NotNull ChannelHandlerContext ctx,
            @NotNull ByteBuf messageBody,
            @NotNull NetworkMessageEvent event) {
        String dataString = TcpFraming.readUtf8Body(messageBody);
        if (dataString == null) {
            dataString = "";
        }
        log.debug("TCP data message content: {}", dataString);

        RequestEntity<String> request = buildRequest(event, dataString);

        if (messageHandlerRegistry != null) {
            MessageHandlerRegistry.HandlerMethod handler =
                    messageHandlerRegistry.findHandler("TCP", dataString.trim());
            if (handler != null) {
                try {
                    Object result = handler.invoke(ctx, dataString);
                    if (result == null && handler.getMethod().getReturnType() == void.class) {
                        return;
                    }
                    sendHandlerResult(ctx, request, result);
                    return;
                } catch (Exception e) {
                    Throwable cause = ChannelExceptions.rootCause(e);
                    if (cause instanceof ApiException) {
                        log.debug("TCP handler business exception: {}", cause.getMessage());
                    } else {
                        log.error("Failed to invoke TCP handler", e);
                    }
                    sendErrorResponse(ctx, cause);
                    return;
                }
            }
        }

        log.debug("No @TcpHandler for '{}', using default echo", dataString);
        TcpFraming.writeData(ctx, "Echo: " + dataString);
    }

    private void handleControlMessage(@NotNull ChannelHandlerContext ctx) {
        TcpFraming.writeControlAck(ctx);
        log.debug("TCP control response sent");
    }

    private void handleErrorMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf messageBody) {
        String errorMessage = TcpFraming.readUtf8Body(messageBody);
        log.error("TCP error message from client: {}", errorMessage);
        TcpFraming.writeFrame(ctx, TcpFraming.TYPE_ERROR, new byte[0]);
    }

    private void handleUnknownMessage(@NotNull ChannelHandlerContext ctx) {
        TcpFraming.writeUnknownAck(ctx);
    }

    private void sendHandlerResult(
            @NotNull ChannelHandlerContext ctx,
            @NotNull RequestEntity<String> request,
            @Nullable Object result) {
        try {
            String body = serializeHandlerResult(request, result);
            TcpFraming.writeData(ctx, body != null ? body : "");
        } catch (Exception e) {
            log.error("Failed to send TCP handler result", e);
            sendErrorResponse(ctx, e);
        }
    }

    @NotNull
    private String serializeHandlerResult(
            @NotNull RequestEntity<String> request,
            @Nullable Object result) {
        if (result == null) {
            return "";
        }
        if (result instanceof ResponseEntity<?> responseEntity) {
            return bodyFromFinalized(request, toStringEntity(responseEntity));
        }
        if (result instanceof String s) {
            return s;
        }
        return bodyFromFinalized(request, toStringEntity(ResponseEntity.ok(result)));
    }

    @NotNull
    private String bodyFromFinalized(
            @NotNull RequestEntity<String> request,
            @NotNull ResponseEntity<String> candidate) {
        ResponseEntity<String> finalized = responseEnvelopeSupport.finalize(request, candidate);
        if (finalized == null) {
            finalized = candidate;
        }
        String body = finalized.getBody();
        return body != null ? body : "";
    }

    @NotNull
    private static ResponseEntity<String> toStringEntity(@NotNull ResponseEntity<?> source) {
        Object body = source.getBody();
        String text = body != null ? (body instanceof String s ? s : body.toString()) : null;
        return new ResponseEntity.Builder<String>()
                .statusCode(source.getStatusCode())
                .statusMessage(source.getStatusMessage())
                .headers(source.getHeaders())
                .businessCode(source.getBusinessCode())
                .message(source.getMessage())
                .errors(source.getErrors())
                .contentType(source.getContentType())
                .timestamp(source.getTimestamp())
                .protocol(source.getProtocol() != null ? source.getProtocol() : "TCP")
                .protocolAttributes(source.getProtocolAttributes())
                .body(text)
                .build();
    }

    @NotNull
    private RequestEntity<String> buildRequest(
            @NotNull NetworkMessageEvent event,
            @NotNull String body) {
        RequestEntity<String> base = Objects.requireNonNull(
                exceptionSupport.requestFromEvent(event),
                "requestFromEvent must not return null");
        Map<String, Object> attrs = base.getProtocolAttributes();
        return new RequestEntity.Builder<String>()
                .protocol("TCP")
                .path(base.getPath() != null ? base.getPath() : "/")
                .headers(base.getHeaders() != null ? base.getHeaders() : new HashMap<>())
                .body(body)
                .clientId(base.getClientId())
                .timestamp(base.getTimestamp() > 0 ? base.getTimestamp() : System.currentTimeMillis())
                .protocolAttributes(attrs != null ? new HashMap<>(attrs) : new HashMap<>())
                .build();
    }

    private void sendErrorResponse(@NotNull ChannelHandlerContext ctx, @NotNull Throwable error) {
        try {
            byte[] errorBytes = exceptionSupport.toErrorPayload("TCP", error);
            TcpFraming.writeError(ctx, errorBytes);
        } catch (Exception e) {
            log.error("Failed to send error response to TCP client: {}", ctx.channel().remoteAddress(), e);
        }
    }

    private void handleError(@NotNull NetworkMessageEvent event, @NotNull Exception error) {
        log.error("Error handling TCP message: {}", event.getEventId(), error);
        ChannelHandlerContext ctx = event.getChannelContext();
        if (ctx != null && ctx.channel().isActive()) {
            sendErrorResponse(ctx, error);
        }
    }
}
