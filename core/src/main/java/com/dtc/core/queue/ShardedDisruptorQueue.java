package com.dtc.core.queue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * 分片无锁保序 Disruptor 队列引擎。
 * <p>内部维护 {@code shardCount} 个相互独立的单线程消费者 {@link DisruptorQueue} 分片环：
 * <ul>
 *   <li>不同玩家/连接的消息并行分布在多个分片核上无锁消费；</li>
 *   <li>同一 {@code routingKey}（玩家 {@code uid} 或连接 {@code clientId}）通过
 *       {@code Math.floorMod(routingKey.hashCode(), shardCount)} 100% 固定路由到同一个单消费者分片环，
 *       保证同一玩家/连接的包严格按入队顺序串行处理，零乱序、零并发竞态。</li>
 * </ul>
 */
public class ShardedDisruptorQueue<T> {

    private static final Logger log = LoggerFactory.getLogger(ShardedDisruptorQueue.class);

    public static final int DEFAULT_BUFFER_SIZE_PER_SHARD = 32768;
    public static final int DEFAULT_SHARD_BUFFER_SIZE = DEFAULT_BUFFER_SIZE_PER_SHARD;

    private final int shardCount;
    private final int bufferSizePerShard;
    private final List<DisruptorQueue<T>> shards;
    private final AtomicBoolean started = new AtomicBoolean(false);
    private final AtomicLong nullKeyCounter = new AtomicLong(0);

    public ShardedDisruptorQueue() {
        this(defaultShardCount(), DEFAULT_SHARD_BUFFER_SIZE);
    }

    public ShardedDisruptorQueue(int shardCount, int bufferSizePerShard) {
        this(shardCount, bufferSizePerShard, 100L, 3, DisruptorQueue.RejectPolicy.RETRY);
    }

    public ShardedDisruptorQueue(
            int shardCount,
            int bufferSizePerShard,
            long publishTimeoutMs,
            int maxRetries,
            @NotNull DisruptorQueue.RejectPolicy rejectPolicy) {
        if (shardCount < 1) {
            throw new IllegalArgumentException("shardCount must be >= 1, got " + shardCount);
        }
        this.shardCount = shardCount;
        this.bufferSizePerShard = DisruptorQueue.normalizePowerOfTwo(bufferSizePerShard);

        List<DisruptorQueue<T>> list = new ArrayList<>(this.shardCount);
        for (int i = 0; i < this.shardCount; i++) {
            final int shardIdx = i;
            ThreadFactory shardThreadFactory = r -> {
                Thread t = new Thread(r, "disruptor-shard-" + shardIdx);
                t.setDaemon(true);
                return t;
            };
            list.add(new DisruptorQueue<>(
                    this.bufferSizePerShard,
                    publishTimeoutMs,
                    maxRetries,
                    rejectPolicy,
                    shardThreadFactory));
        }
        this.shards = Collections.unmodifiableList(list);
    }

    public static int defaultShardCount() {
        return Math.max(2, Runtime.getRuntime().availableProcessors());
    }

    /**
     * 为每个分片环注册单线程消费者实例。
     */
    public void addConsumer(@NotNull QueueConsumer<T> consumer) {
        for (DisruptorQueue<T> shard : shards) {
            shard.addConsumer(consumer);
        }
        log.info("Registered consumer {} across {} Disruptor shards (bufferPerShard={})",
                consumer.getClass().getSimpleName(), shardCount, bufferSizePerShard);
    }

    /**
     * 启动全部分片环。
     */
    public void start() {
        if (started.compareAndSet(false, true)) {
            for (DisruptorQueue<T> shard : shards) {
                shard.start();
            }
            log.info("ShardedDisruptorQueue started: shards={}, bufferPerShard={}, totalCapacity={}",
                    shardCount, bufferSizePerShard, (long) shardCount * bufferSizePerShard);
        }
    }

    /**
     * 停止全部分片环。
     */
    public void shutdown() {
        if (started.compareAndSet(true, false)) {
            for (DisruptorQueue<T> shard : shards) {
                shard.shutdown();
            }
            log.info("ShardedDisruptorQueue shutdown ({} shards)", shardCount);
        }
    }

    public boolean isStarted() {
        return started.get();
    }

    public int getShardCount() {
        return shardCount;
    }

    public int getBufferSizePerShard() {
        return bufferSizePerShard;
    }

    @NotNull
    public DisruptorQueue<T> getShard(int index) {
        return shards.get(index);
    }

    @NotNull
    public List<DisruptorQueue<T>> getShards() {
        return shards;
    }

    /**
     * 计算路由键所属分片下标。
     */
    public int shardIndexFor(@Nullable String routingKey) {
        if (routingKey == null || routingKey.isEmpty()) {
            return 0;
        }
        return Math.floorMod(routingKey.hashCode(), shardCount);
    }

    /**
     * 按 {@code routingKey} 路由至固定分片环发布消息；当 {@code routingKey} 为空（如无连接合成压测事件）时无锁轮询各分片。
     */
    public boolean publish(@Nullable String routingKey, @NotNull T data) {
        if (!started.get()) {
            log.warn("ShardedDisruptorQueue is not started, cannot publish message");
            return false;
        }
        int idx;
        if (routingKey == null || routingKey.isEmpty()) {
            idx = Math.floorMod(nullKeyCounter.getAndIncrement(), shardCount);
        } else {
            idx = shardIndexFor(routingKey);
        }
        return shards.get(idx).publish(data);
    }

    /**
     * 汇总全部分片的背压与容量状态指标。
     */
    @NotNull
    public DisruptorQueue.QueueStatus getStatus() {
        boolean allStarted = started.get();
        int totalBufferSize = 0;
        long totalRemaining = 0L;
        long totalCursor = 0L;
        long totalSuccess = 0L;
        long totalRejected = 0L;
        long totalTimeout = 0L;

        for (DisruptorQueue<T> shard : shards) {
            DisruptorQueue.QueueStatus s = shard.getStatus();
            allStarted = allStarted && s.isStarted();
            totalBufferSize += s.getBufferSize();
            totalRemaining += s.getRemainingCapacity();
            if (s.getCursor() > 0) {
                totalCursor += s.getCursor();
            }
            totalSuccess += s.getSuccessCount();
            totalRejected += s.getRejectedCount();
            totalTimeout += s.getTimeoutCount();
        }

        return new DisruptorQueue.QueueStatus(
                allStarted,
                totalBufferSize,
                totalRemaining,
                totalCursor,
                totalSuccess,
                totalRejected,
                totalTimeout);
    }
}
