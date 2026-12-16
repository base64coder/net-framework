package com.dtc.core.messaging.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.network.exception.ApiException;
import com.dtc.core.network.exception.NetworkMessageExceptionSupport;
import com.dtc.core.network.netty.ChannelExceptions;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt3Disconnect;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * MQTT 消息处理器
 * 负责处理 MQTT 协议类型的消息
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class MqttMessageHandler {

    private static final Logger log = LoggerFactory.getLogger(MqttMessageHandler.class);

    private final MessageHandlerRegistry messageHandlerRegistry;
    private final NetworkMessageExceptionSupport exceptionSupport;

    @Inject
    public MqttMessageHandler(
            @Nullable MessageHandlerRegistry messageHandlerRegistry,
            @NotNull NetworkMessageExceptionSupport exceptionSupport) {
        this.messageHandlerRegistry = messageHandlerRegistry;
        this.exceptionSupport = exceptionSupport;
    }

    /**
     * 处理 MQTT 消息
     */
    public void handleMessage(@NotNull NetworkMessageEvent event) {
        log.debug("🔍 Processing MQTT message: {}", event.getEventId());
        Object message = event.getMessage();

        try {
            ChannelHandlerContext ctx = event.getChannelContext();

            log.debug("Processing MQTT message: {}", message != null ? message.getClass().getSimpleName() : "null");

            // 处理不同类型的MQTT消息
            if (message instanceof ByteBuf byteBuf) {
                if (byteBuf.refCnt() > 0) {
                    handleByteBufMessage(ctx, byteBuf);
                }
            } else if (message instanceof byte[]) {
                handleByteArrayMessage(ctx, (byte[]) message);
            } else {
                log.warn("⚠️  Unexpected message type in MQTT handler: {}",
                        message != null ? message.getClass().getSimpleName() : "null");
            }

        } catch (Exception e) {
            log.error("❌ Error processing MQTT message: {}", event.getEventId(), e);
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
            // 读取消息长度
            int messageLength = message.readableBytes();
            log.debug("Processing MQTT ByteBuf message: {} bytes", messageLength);
            
            // 解析MQTT消息类型
            if (messageLength > 0) {
                byte firstByte = message.getByte(0);
                int messageType = (firstByte >> 4) & 0x0F;
                
                log.debug("MQTT message type: {}", getMqttMessageTypeName(messageType));
                
                // 根据消息类型处理
                switch (messageType) {
                    case 1: // CONNECT
                        handleConnectMessage(ctx, message);
                        break;
                    case 2: // CONNACK
                        handleConnAckMessage(ctx, message);
                        break;
                    case 3: // PUBLISH
                        handlePublishMessage(ctx, message);
                        break;
                    case 4: // PUBACK
                        handlePubAckMessage(ctx, message);
                        break;
                    case 8: // SUBSCRIBE
                        handleSubscribeMessage(ctx, message);
                        break;
                    case 9: // SUBACK
                        handleSubAckMessage(ctx, message);
                        break;
                    case 10: // UNSUBSCRIBE
                        handleUnsubscribeMessage(ctx, message);
                        break;
                    case 12: // PINGREQ
                        handlePingReqMessage(ctx, message);
                        break;
                    case 13: // PINGRESP
                        handlePingRespMessage(ctx, message);
                        break;
                    case 14: // DISCONNECT
                        handleDisconnectMessage(ctx, message);
                        break;
                    default:
                        log.warn("⚠️  Unknown MQTT message type: {}", messageType);
                        break;
                }
            }
            
        } catch (Exception e) {
            log.error("❌ Error processing MQTT ByteBuf message", e);
            sendErrorResponse(ctx, e);
        }
    }

    /**
     * 处理字节数组消息
     */
    private void handleByteArrayMessage(@NotNull ChannelHandlerContext ctx, @NotNull byte[] message) {
        try {
            log.debug("Processing MQTT byte array message: {} bytes", message.length);
            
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
            log.error("❌ Error processing MQTT byte array message", e);
            sendErrorResponse(ctx, e);
        }
    }

    // ========== MQTT消息类型处理方法 ==========

    private void handleConnectMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf message) {
        log.debug("Processing MQTT CONNECT message");
        com.dtc.core.network.mqtt.message.MqttMessage mqttMessage =
                com.dtc.core.network.mqtt.codec.Mqtt3Decoder.decode(message);
        if (mqttMessage instanceof com.dtc.core.network.mqtt.message.connect.Mqtt3Connect connect) {
            log.info("Decoded CONNECT message: {}", connect.getClientIdentifier());
            Mqtt3ConnAck connAck = new Mqtt3ConnAck(
                    connect.getProtocolVersion(),
                    false,
                    MqttConnAckReturnCode.ACCEPTED);
            ctx.writeAndFlush(Unpooled.wrappedBuffer(connAck.encode()));
        }
    }

    private void handleConnAckMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf message) {
        log.debug("Processing MQTT CONNACK message");
        // 处理MQTT连接确认
    }

    /**
     * 处理MQTT发布消息
     * 尝试使用注解驱动的处理器，如果未找到则使用默认处理器
     */
    private void handlePublishMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf message) {
        log.debug("Processing MQTT PUBLISH message");

        try {
            com.dtc.core.network.mqtt.message.MqttMessage decoded =
                    com.dtc.core.network.mqtt.codec.Mqtt3Decoder.decode(message);
            if (decoded instanceof Mqtt3Publish publish) {
                String topic = publish.getTopic();
                String payload = new String(publish.getPayload(), java.nio.charset.StandardCharsets.UTF_8);

                if (messageHandlerRegistry != null) {
                    MessageHandlerRegistry.HandlerMethod handler =
                            messageHandlerRegistry.findMqttHandler("PUBLISH", topic);
                    if (handler != null) {
                        try {
                            Object result = handler.invoke(ctx, topic, payload);
                            if (result == null && handler.getMethod().getReturnType() == void.class) {
                                return;
                            }
                            if (result instanceof String response) {
                                log.debug("MQTT PUBLISH handler response: {}", response);
                            }
                            return;
                        } catch (Exception e) {
                            Throwable cause = ChannelExceptions.rootCause(e);
                            if (cause instanceof ApiException) {
                                log.debug("MQTT handler business exception: {}", cause.getMessage());
                            } else {
                                log.error("Failed to invoke MQTT handler", e);
                            }
                            sendErrorResponse(ctx, cause);
                            return;
                        }
                    }
                }
            }
            log.debug("No annotation-driven handler found for MQTT PUBLISH message, using default handler");
        } catch (Exception e) {
            log.error("Error processing MQTT PUBLISH message", e);
            sendErrorResponse(ctx, e);
        }
    }

    private void handlePubAckMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf message) {
        log.debug("Processing MQTT PUBACK message");
        // 处理MQTT发布确认
    }

    private void handleSubscribeMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf message) {
        log.debug("Processing MQTT SUBSCRIBE message");
        // 处理MQTT订阅请求
    }

    private void handleSubAckMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf message) {
        log.debug("Processing MQTT SUBACK message");
        // 处理MQTT订阅确认
    }

    private void handleUnsubscribeMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf message) {
        log.debug("Processing MQTT UNSUBSCRIBE message");
        // 处理MQTT取消订阅
    }

    private void handlePingReqMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf message) {
        log.debug("Processing MQTT PINGREQ message");
        // 发送 PINGRESP 响应
        com.dtc.core.network.mqtt.message.ping.Mqtt3PingResp pingResp = 
            new com.dtc.core.network.mqtt.message.ping.Mqtt3PingResp();
        ctx.writeAndFlush(io.netty.buffer.Unpooled.wrappedBuffer(pingResp.encode()));
    }

    private void handlePingRespMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf message) {
        log.debug("Processing MQTT PINGRESP message");
        // 处理MQTT心跳响应
    }

    private void handleDisconnectMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf message) {
        log.debug("Processing MQTT DISCONNECT message");
        // 处理MQTT断开连接
    }

    /**
     * 获取MQTT消息类型名称
     */
    @NotNull
    private String getMqttMessageTypeName(int messageType) {
        switch (messageType) {
            case 1: return "CONNECT";
            case 2: return "CONNACK";
            case 3: return "PUBLISH";
            case 4: return "PUBACK";
            case 5: return "PUBREC";
            case 6: return "PUBREL";
            case 7: return "PUBCOMP";
            case 8: return "SUBSCRIBE";
            case 9: return "SUBACK";
            case 10: return "UNSUBSCRIBE";
            case 11: return "UNSUBACK";
            case 12: return "PINGREQ";
            case 13: return "PINGRESP";
            case 14: return "DISCONNECT";
            default: return "UNKNOWN";
        }
    }

    /**
     * 发送错误响应：向客户端写出 MQTT DISCONNECT（0xE0 0x00），错误详情仅记入日志。
     * MQTT 为二进制协议，不得在通道上写入任意 JSON 载荷。
     */
    private void sendErrorResponse(@NotNull ChannelHandlerContext ctx, @NotNull Throwable error) {
        try {
            byte[] errorDetail = exceptionSupport.toErrorPayload("MQTT", error);
            log.error(
                    "MQTT error, sending DISCONNECT to {}: {}",
                    ctx.channel().remoteAddress(),
                    new String(errorDetail, java.nio.charset.StandardCharsets.UTF_8));
            byte[] disconnect = new Mqtt3Disconnect().encode();
            ctx.writeAndFlush(Unpooled.wrappedBuffer(disconnect));
        } catch (Exception e) {
            log.error("❌ Failed to send error response to MQTT client: {}", ctx.channel().remoteAddress(), e);
        }
    }

    private void handleError(@NotNull NetworkMessageEvent event, @NotNull Exception error) {
        log.error("🔴 Error handling MQTT message: {}", event.getEventId(), error);
        try {
            ChannelHandlerContext ctx = event.getChannelContext();
            if (ctx != null && ctx.channel().isActive()) {
                sendErrorResponse(ctx, error);
            }
        } catch (Exception e) {
            log.error("❌ Failed to send error response to MQTT client", e);
        }
    }
}
