package com.dtc.core.messaging.handler;

import java.nio.charset.StandardCharsets;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.network.exception.ApiException;
import com.dtc.core.network.exception.NetworkMessageExceptionSupport;
import com.dtc.core.network.netty.ChannelExceptions;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;

/**
 * 自定义协议消息处理器
 * 专门处理自定义协议的消息
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class CustomMessageHandler {

    private static final Logger log = LoggerFactory.getLogger(CustomMessageHandler.class);

    private final MessageHandlerRegistry messageHandlerRegistry;
    private final NetworkMessageExceptionSupport exceptionSupport;

    @Inject
    public CustomMessageHandler(
            @Nullable MessageHandlerRegistry messageHandlerRegistry,
            @NotNull NetworkMessageExceptionSupport exceptionSupport) {
        this.messageHandlerRegistry = messageHandlerRegistry;
        this.exceptionSupport = exceptionSupport;
    }

    /**
     * 处理自定义协议消息
     */
    public void handleMessage(@NotNull NetworkMessageEvent event) {
        log.debug("🔍 Processing Custom message: {}", event.getEventId());
        Object message = event.getMessage();

        try {
            ChannelHandlerContext ctx = event.getChannelContext();

            log.debug("Processing Custom message: {}", message != null ? message.getClass().getSimpleName() : "null");

            // 处理不同类型的自定义消息
            if (message instanceof ByteBuf byteBuf) {
                if (byteBuf.refCnt() > 0) {
                    handleByteBufMessage(ctx, byteBuf);
                }
            } else if (message instanceof byte[]) {
                handleByteArrayMessage(ctx, (byte[]) message);
            } else if (message instanceof String) {
                handleStringMessage(ctx, (String) message);
            } else {
                log.warn("⚠️  Unexpected message type in Custom handler: {}",
                        message != null ? message.getClass().getSimpleName() : "null");
            }

        } catch (Exception e) {
            log.error("❌ Error processing Custom message: {}", event.getEventId(), e);
            handleError(event, e);
        } finally {
            if (message instanceof io.netty.util.ReferenceCounted rc && rc.refCnt() > 0) {
                io.netty.util.ReferenceCountUtil.safeRelease(rc);
            }
        }
    }

    /**
     * 处理ByteBuf消息
     */
    private void handleByteBufMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf message) {
        try {
            int messageLength = message.readableBytes();
            log.debug("Processing Custom ByteBuf message: {} bytes", messageLength);

            // 解析自定义协议消息
            CustomProtocolMessage protocolMessage = parseCustomProtocolMessage(message);
            
            // 尝试使用注解驱动的处理器
            if (messageHandlerRegistry != null) {
                // 使用消息类型作为路由
                MessageHandlerRegistry.HandlerMethod handler = 
                    messageHandlerRegistry.findHandler("Custom", protocolMessage.getType());
                
                if (handler != null) {
                    try {
                        Object result = handler.invoke(ctx, protocolMessage.getData());
                        if (result == null && handler.getMethod().getReturnType() == void.class) {
                            return;
                        }
                        if (result instanceof String response) {
                            sendCustomResponse(ctx, protocolMessage.getType(), response);
                        }
                        return;
                    } catch (Exception e) {
                        Throwable cause = ChannelExceptions.rootCause(e);
                        if (cause instanceof ApiException) {
                            log.debug("Custom handler business exception: {}", cause.getMessage());
                        } else {
                            log.error("Failed to invoke Custom handler", e);
                        }
                        sendErrorResponse(ctx, cause);
                        return;
                    }
                }
            }
            
            // 如果没有找到注解驱动的处理器，使用默认处理
            log.debug("No annotation-driven handler found for Custom message type: {}, using default handler", protocolMessage.getType());
            handleCustomProtocolMessageByType(ctx, protocolMessage);

        } catch (Exception e) {
            log.error("❌ Error processing Custom ByteBuf message", e);
            sendErrorResponse(ctx, e);
        }
    }

    /**
     * 处理字节数组消息
     */
    private void handleByteArrayMessage(@NotNull ChannelHandlerContext ctx, @NotNull byte[] message) {
        try {
            log.debug("Processing Custom byte array message: {} bytes", message.length);

            // 将字节数组转换为ByteBuf处理
            ByteBuf buffer = ctx.alloc().buffer(message.length);
            try {
                buffer.writeBytes(message);
                handleByteBufMessage(ctx, buffer);
            } finally {
                if (buffer.refCnt() > 0) {
                    io.netty.util.ReferenceCountUtil.safeRelease(buffer);
                }
            }

        } catch (Exception e) {
            log.error("❌ Error processing Custom byte array message", e);
            sendErrorResponse(ctx, e);
        }
    }

    /**
     * 处理字符串消息
     * 优先使用注解驱动的处理器，如果没有找到则使用默认处理
     */
    private void handleStringMessage(@NotNull ChannelHandlerContext ctx, @NotNull String message) {
        try {
            log.debug("Processing Custom string message: {}", message);

            CustomProtocolMessage protocolMessage = parseJsonMessage(message);

            if (messageHandlerRegistry != null) {
                MessageHandlerRegistry.HandlerMethod handler =
                        messageHandlerRegistry.findHandler("Custom", protocolMessage.getType());

                if (handler != null) {
                    try {
                        Object result = handler.invoke(ctx, protocolMessage.getData());
                        if (result == null && handler.getMethod().getReturnType() == void.class) {
                            return;
                        }
                        if (result instanceof String response) {
                            sendCustomResponse(ctx, protocolMessage.getType(), response);
                        }
                        return;
                    } catch (Exception e) {
                        Throwable cause = ChannelExceptions.rootCause(e);
                        if (cause instanceof ApiException) {
                            log.debug("Custom handler business exception: {}", cause.getMessage());
                        } else {
                            log.error("Failed to invoke Custom handler", e);
                        }
                        sendErrorResponse(ctx, cause);
                        return;
                    }
                }
            }

            log.debug("No annotation-driven handler found for Custom type: {}, using default handler",
                    protocolMessage.getType());
            handleCustomProtocolMessageByType(ctx, protocolMessage);

        } catch (Exception e) {
            log.error("❌ Error processing Custom string message", e);
            sendErrorResponse(ctx, e);
        }
    }

    /**
     * 解析自定义协议消息
     */
    @NotNull
    private CustomProtocolMessage parseCustomProtocolMessage(@NotNull ByteBuf message) {
        // 假设自定义协议格式：
        // [4字节长度][1字节类型][N字节数据]

        if (message.readableBytes() < 5) {
            throw new IllegalArgumentException("Message too short");
        }

        int length = message.readInt();
        byte type = message.readByte();

        byte[] data = new byte[length - 1];
        message.readBytes(data);

        String typeString = getCustomMessageTypeName(type);
        String dataString = new String(data, java.nio.charset.StandardCharsets.UTF_8);

        return new CustomProtocolMessage(typeString, dataString);
    }

    /**
     * 解析JSON消息
     */
    @NotNull
    private CustomProtocolMessage parseJsonMessage(@NotNull String jsonMessage) {
        String type = extractJsonStringField(jsonMessage, "type");
        String data = extractJsonStringField(jsonMessage, "data");
        if (type == null || type.isEmpty()) {
            type = "UNKNOWN";
        }
        if (data == null) {
            data = jsonMessage;
        }
        return new CustomProtocolMessage(type, data);
    }

    @Nullable
    private static String extractJsonStringField(@NotNull String json, @NotNull String field) {
        String key = "\"" + field + "\"";
        int keyIdx = json.indexOf(key);
        if (keyIdx < 0) {
            return null;
        }
        int colon = json.indexOf(':', keyIdx + key.length());
        if (colon < 0) {
            return null;
        }
        int startQuote = json.indexOf('"', colon + 1);
        if (startQuote < 0) {
            return null;
        }
        StringBuilder value = new StringBuilder();
        for (int i = startQuote + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char next = json.charAt(i + 1);
                if (next == '"' || next == '\\') {
                    value.append(next);
                    i++;
                    continue;
                }
            }
            if (c == '"') {
                break;
            }
            value.append(c);
        }
        return value.toString();
    }

    // ========== 自定义协议消息处理方法 ==========

    /**
     * 处理HELLO消息
     */
    private void handleHelloMessage(@NotNull ChannelHandlerContext ctx, @NotNull CustomProtocolMessage message) {
        log.debug("Processing Custom HELLO message: {}", message.getData());

        try {
            // 发送HELLO响应
            String response = "Hello from server!";
            sendCustomResponse(ctx, "HELLO", response);

            log.debug("✅ Custom HELLO response sent");

        } catch (Exception e) {
            log.error("❌ Error processing Custom HELLO message", e);
        }
    }

    /**
     * 处理DATA消息
     */
    private void handleDataMessage(@NotNull ChannelHandlerContext ctx, @NotNull CustomProtocolMessage message) {
        log.debug("Processing Custom DATA message: {}", message.getData());

        try {
            // 处理数据
            String processedData = "Processed: " + message.getData();
            sendCustomResponse(ctx, "DATA", processedData);

            log.debug("✅ Custom DATA response sent");

        } catch (Exception e) {
            log.error("❌ Error processing Custom DATA message", e);
        }
    }

    /**
     * 处理COMMAND消息
     */
    private void handleCommandMessage(@NotNull ChannelHandlerContext ctx, @NotNull CustomProtocolMessage message) {
        log.debug("Processing Custom COMMAND message: {}", message.getData());

        try {
            // 处理命令
            String commandResult = "Command executed: " + message.getData();
            sendCustomResponse(ctx, "RESPONSE", commandResult);

            log.debug("✅ Custom COMMAND response sent");

        } catch (Exception e) {
            log.error("❌ Error processing Custom COMMAND message", e);
        }
    }

    /**
     * 处理RESPONSE消息
     */
    private void handleResponseMessage(@NotNull ChannelHandlerContext ctx, @NotNull CustomProtocolMessage message) {
        log.debug("Processing Custom RESPONSE message: {}", message.getData());

        try {
            // 处理响应消息
            log.debug("Received response: {}", message.getData());

        } catch (Exception e) {
            log.error("❌ Error processing Custom RESPONSE message", e);
        }
    }

    /**
     * 处理未知消息
     */
    private void handleUnknownMessage(@NotNull ChannelHandlerContext ctx, @NotNull CustomProtocolMessage message) {
        log.debug("Processing Custom unknown message: {}", message.getData());

        try {
            // 发送未知消息响应
            sendCustomResponse(ctx, "ERROR", "Unknown message type: " + message.getType());

        } catch (Exception e) {
            log.error("❌ Error processing Custom unknown message", e);
        }
    }

    /**
     * 根据消息类型处理自定义协议消息（默认处理逻辑）
     */
    private void handleCustomProtocolMessageByType(@NotNull ChannelHandlerContext ctx,
            @NotNull CustomProtocolMessage message) {
        // 根据消息类型调用相应的处理方法
        switch (message.getType()) {
            case "HELLO":
                handleHelloMessage(ctx, message);
                break;
            case "DATA":
                handleDataMessage(ctx, message);
                break;
            case "COMMAND":
                handleCommandMessage(ctx, message);
                break;
            case "RESPONSE":
                handleResponseMessage(ctx, message);
                break;
            default:
                handleUnknownMessage(ctx, message);
                break;
        }
    }
    
    /**
     * 处理自定义协议消息（用于字符串消息）
     */
    private void handleCustomProtocolMessage(@NotNull ChannelHandlerContext ctx,
            @NotNull CustomProtocolMessage message) {
        handleCustomProtocolMessageByType(ctx, message);
    }

    /**
     * 发送自定义响应
     */
    private void sendCustomResponse(@NotNull ChannelHandlerContext ctx, @NotNull String type, @NotNull String data) {
        try {
            String json = "{\"type\":\"" + type + "\",\"data\":\"" + data.replace("\\", "\\\\").replace("\"", "\\\"")
                    + "\"}";
            ctx.writeAndFlush(json);
        } catch (Exception e) {
            log.error("❌ Error sending custom response", e);
        }
    }

    /**
     * 获取自定义消息类型名称
     */
    @NotNull
    private String getCustomMessageTypeName(byte type) {
        switch (type) {
            case 0x01:
                return "HELLO";
            case 0x02:
                return "DATA";
            case 0x03:
                return "COMMAND";
            case 0x04:
                return "RESPONSE";
            case 0x05:
                return "ERROR";
            default:
                return "UNKNOWN";
        }
    }

    /**
     * 获取自定义消息类型字节
     */
    private byte getCustomMessageTypeByte(@NotNull String type) {
        switch (type) {
            case "HELLO":
                return 0x01;
            case "DATA":
                return 0x02;
            case "COMMAND":
                return 0x03;
            case "RESPONSE":
                return 0x04;
            case "ERROR":
                return 0x05;
            default:
                return 0x00;
        }
    }

    /**
     * 发送错误响应
     */
    private void sendErrorResponse(@NotNull ChannelHandlerContext ctx, @NotNull Throwable error) {
        try {
            String json = new String(exceptionSupport.toErrorPayload("CUSTOM", error), StandardCharsets.UTF_8);
            sendCustomResponse(ctx, "ERROR", json);
        } catch (Exception e) {
            log.error("❌ Failed to send error response to Custom client: {}", ctx.channel().remoteAddress(), e);
        }
    }

    private void handleError(@NotNull NetworkMessageEvent event, @NotNull Exception error) {
        log.error("🔴 Error handling Custom message: {}", event.getEventId(), error);
        try {
            ChannelHandlerContext ctx = event.getChannelContext();
            if (ctx != null && ctx.channel().isActive()) {
                sendErrorResponse(ctx, error);
            }
        } catch (Exception e) {
            log.error("❌ Failed to send error response to Custom client", e);
        }
    }

    /**
     * 自定义协议消息类
     */
    private static class CustomProtocolMessage {
        private final String type;
        private final String data;

        public CustomProtocolMessage(@NotNull String type, @NotNull String data) {
            this.type = type;
            this.data = data;
        }

        @NotNull
        public String getType() {
            return type;
        }

        @NotNull
        public String getData() {
            return data;
        }
    }
}
