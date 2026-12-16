package com.dtc.core.messaging;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.ChannelAttributes;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.queue.DisruptorQueue;
import com.dtc.core.queue.ShardedDisruptorQueue;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.util.Attribute;
import io.netty.util.ReferenceCounted;
import io.netty.util.ReferenceCountUtil;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 网络消息分片保序队列。
 * <p>内部基于 {@link ShardedDisruptorQueue}，固定按物理连接标识（{@link ChannelAttributes#CLIENT_ID}
 * → {@code channel.id().asLongText()} → {@link NetworkMessageEvent#getClientId()}）锁定分片路由，
 * 避免连接认证前后切换路由键引发在途包跨分片乱序；当队列未启动或满载拒绝时立即释放消息持有的堆外内存。
 */
@Singleton
public class NetworkMessageQueue {

    private static final Logger log = LoggerFactory.getLogger(NetworkMessageQueue.class);

    private final NetworkMessageConsumer messageConsumer;
    private final ShardedDisruptorQueue<NetworkMessageEvent> shardedQueue;

    @Inject
    public NetworkMessageQueue(@NotNull NetworkMessageConsumer messageConsumer) {
        this(messageConsumer, ShardedDisruptorQueue.defaultShardCount(),
                ShardedDisruptorQueue.DEFAULT_SHARD_BUFFER_SIZE);
    }

    public NetworkMessageQueue(
            @NotNull NetworkMessageConsumer messageConsumer,
            int shardCount,
            int bufferSizePerShard) {
        this.messageConsumer = messageConsumer;
        this.shardedQueue = new ShardedDisruptorQueue<>(shardCount, bufferSizePerShard);
        initializeQueue();
    }

    private void initializeQueue() {
        try {
            shardedQueue.addConsumer(messageConsumer);
            log.info("Network message sharded queue initialized (shards={}, bufferPerShard={})",
                    shardedQueue.getShardCount(), shardedQueue.getBufferSizePerShard());
        } catch (Exception e) {
            log.error("Failed to initialize network message queue", e);
            throw new RuntimeException("Failed to initialize network message queue", e);
        }
    }

    /**
     * 启动消息队列。
     */
    public void start() {
        try {
            shardedQueue.start();
            log.info("Network message queue started successfully");
        } catch (Exception e) {
            log.error("Failed to start network message queue", e);
            throw new RuntimeException("Failed to start network message queue", e);
        }
    }

    /**
     * 停止消息队列。
     */
    public void stop() {
        try {
            shardedQueue.shutdown();
            log.info("Network message queue stopped successfully");
        } catch (Exception e) {
            log.error("Failed to stop network message queue", e);
        }
    }

    /**
     * 兼容 {@link DisruptorQueue#shutdown()} 语义。
     */
    public void shutdown() {
        stop();
    }

    /**
     * 按连接/用户分片键发布网络消息事件；若队列拒绝或未启动，立即安全释放引用计数对象防堆外内存泄漏。
     */
    public boolean publish(@NotNull NetworkMessageEvent event) {
        return publish(resolveRoutingKey(event), event);
    }

    /**
     * 指定显式分片路由键发布网络消息事件。
     */
    public boolean publish(@Nullable String routingKey, @NotNull NetworkMessageEvent event) {
        boolean success = false;
        try {
            success = shardedQueue.publish(routingKey, event);
            if (success) {
                log.debug("Published network message: {} (routingKey={})", event.getEventId(), routingKey);
            } else {
                log.warn("Failed to publish network message: {} (routingKey={})", event.getEventId(), routingKey);
            }
            return success;
        } catch (Exception e) {
            log.error("Failed to publish network message: {}", event.getEventId(), e);
            return false;
        } finally {
            if (!success && event != null) {
                Object msg = event.getMessage();
                if (msg instanceof ReferenceCounted rc && rc.refCnt() > 0) {
                    ReferenceCountUtil.safeRelease(rc);
                }
            }
        }
    }

    @Nullable
    static String resolveRoutingKey(@NotNull NetworkMessageEvent event) {
        ChannelHandlerContext ctx = event.getChannelContext();
        if (ctx != null) {
            Channel channel = ctx.channel();
            if (channel != null) {
                Attribute<String> clientAttr = channel.attr(ChannelAttributes.CLIENT_ID);
                if (clientAttr != null) {
                    String chanClientId = clientAttr.get();
                    if (chanClientId != null && !chanClientId.isEmpty()) {
                        return chanClientId;
                    }
                }
                io.netty.channel.ChannelId channelId = channel.id();
                if (channelId != null) {
                    String longText = channelId.asLongText();
                    if (longText != null && !longText.isEmpty()) {
                        return longText;
                    }
                }
            }
        }
        String eventClientId = event.getClientId();
        return (eventClientId != null && !eventClientId.isEmpty()) ? eventClientId : null;
    }

    public boolean isStarted() {
        return shardedQueue.isStarted();
    }

    @NotNull
    public DisruptorQueue.QueueStatus getStatus() {
        return shardedQueue.getStatus();
    }

    @NotNull
    public ShardedDisruptorQueue<NetworkMessageEvent> getShardedQueue() {
        return shardedQueue;
    }

    public int getShardCount() {
        return shardedQueue.getShardCount();
    }

    @NotNull
    public Set<String> getSupportedProtocols() {
        return new HashSet<>(Arrays.asList(
                "HTTP", "HTTPS", "WebSocket", "WS", "WSS", "MQTT", "TCP", "UDP", "Custom"));
    }

    public boolean supportsProtocol(@NotNull String protocolType) {
        return getSupportedProtocols().contains(protocolType);
    }
}
