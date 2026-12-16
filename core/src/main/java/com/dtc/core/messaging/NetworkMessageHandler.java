package com.dtc.core.messaging;

import java.util.concurrent.atomic.AtomicLong;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.serialization.ProtobufSerializer;
import com.google.protobuf.Message;

/**
 * 网络消息处理器
 * 处理网络消息的接收和转发，将消息封装为事件并放入队列
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class NetworkMessageHandler {

    private static final Logger log = LoggerFactory.getLogger(NetworkMessageHandler.class);

    private final @NotNull ProtobufSerializer serializer;
    private final @NotNull NetworkMessageQueue messageQueue;
    private final @NotNull AtomicLong receivedCount = new AtomicLong(0);
    private final @NotNull AtomicLong forwardedCount = new AtomicLong(0);

    @Inject
    public NetworkMessageHandler(@NotNull ProtobufSerializer serializer, @NotNull NetworkMessageQueue messageQueue) {
        this.serializer = serializer;
        this.messageQueue = messageQueue;
    }

    /**
     * 处理 Protobuf 消息（协议类型未知时使用 {@code UNKNOWN}，勿假定 TCP）。
     */
    public boolean handleMessage(@NotNull Message message) {
        return handleMessage(message, null);
    }

    /**
     * 处理 Protobuf 消息并发布到队列。
     *
     * @param message      Protobuf 消息体
     * @param protocolType 来源协议（如 TCP、HTTP）；为 null 或空时使用 {@code UNKNOWN}
     * @return 是否入队成功
     */
    public boolean handleMessage(@NotNull Message message, @Nullable String protocolType) {
        try {
            receivedCount.incrementAndGet();

            log.debug("Handling message: {} (size: {} bytes)", message.getClass().getSimpleName(),
                    message.getSerializedSize());

            String protocol = resolveProtocolType(protocolType);

            NetworkMessageEvent event = NetworkMessageEvent.builder()
                    .protocolType(protocol)
                    .message(message)
                    .messageType(message.getClass().getSimpleName())
                    .messageSize(message.getSerializedSize())
                    .build();

            boolean success = messageQueue.publish(event);

            if (success) {
                forwardedCount.incrementAndGet();
                log.debug("Message forwarded to queue: {}", message.getClass().getSimpleName());
            } else {
                log.warn("Failed to forward message to queue: {}", message.getClass().getSimpleName());
            }

            return success;
        } catch (Exception e) {
            log.error("Error handling message: {}", message.getClass().getSimpleName(), e);
            return false;
        }
    }

    @NotNull
    private static String resolveProtocolType(@Nullable String protocolType) {
        if (protocolType == null || protocolType.isBlank()) {
            return "UNKNOWN";
        }
        return protocolType;
    }

    /**
     * 处理原始字节数据
     * 
     * @param data 原始字节数据
     * @return 是否处理成功
     */
    public boolean handleRawData(@NotNull byte[] data) {
        try {
            receivedCount.incrementAndGet();

            log.debug("Handling raw data: {} bytes", data.length);

            // 创建网络消息事件并放入队列
            NetworkMessageEvent event = NetworkMessageEvent.builder()
                    .protocolType("Custom")
                    .message(data)
                    .messageType("RawData")
                    .messageSize(data.length)
                    .build();

            boolean success = messageQueue.publish(event);

            if (success) {
                forwardedCount.incrementAndGet();
                log.debug("Raw data forwarded to queue: {} bytes", data.length);
            } else {
                log.warn("Failed to forward raw data to queue: {} bytes", data.length);
            }

            return success;
        } catch (Exception e) {
            log.error("Error handling raw data: {} bytes", data.length, e);
            return false;
        }
    }

    /**
     * 获取处理器统计信息
     */
    @NotNull
    public HandlerStats getStats() {
        return new HandlerStats(receivedCount.get(), forwardedCount.get());
    }

    /**
     * 处理器统计信息类
     */
    public static class HandlerStats {
        private final long receivedCount;
        private final long forwardedCount;

        public HandlerStats(long receivedCount, long forwardedCount) {
            this.receivedCount = receivedCount;
            this.forwardedCount = forwardedCount;
        }

        public long getReceivedCount() {
            return receivedCount;
        }

        public long getForwardedCount() {
            return forwardedCount;
        }

        @Override
        public String toString() {
            return String.format("HandlerStats{received=%d, forwarded=%d}", receivedCount, forwardedCount);
        }
    }
}
