package com.dtc.core.queue;

import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.lmax.disruptor.EventFactory;
import com.lmax.disruptor.EventHandler;
import com.lmax.disruptor.InsufficientCapacityException;
import com.lmax.disruptor.RingBuffer;
import com.lmax.disruptor.YieldingWaitStrategy;
import com.lmax.disruptor.dsl.Disruptor;
import com.lmax.disruptor.dsl.ProducerType;

import io.netty.util.concurrent.FastThreadLocalThread;
import jakarta.inject.Singleton;

/**
 * Disruptor 4.0 高性能无锁环形队列实现。
 * <p>改进项：
 * <ol>
 *   <li>适配 Disruptor 4.0 {@link ThreadFactory} 构造器；</li>
 *   <li>彻底消除 {@code publish()} 中的 {@code Thread.sleep}，改为 {@link Thread#onSpinWait()} 短自旋后快速失败，绝不阻塞 Netty IO 线程；</li>
 *   <li>在 {@link QueueEventHandler#onEvent} 的 {@code finally} 中强制执行 {@link QueueEvent#clear()}，防止环形槽位常驻持有消费完的消息与 {@code ByteBuf}。</li>
 * </ol>
 */
@Singleton
public class DisruptorQueue<T> {

    private static final Logger log = LoggerFactory.getLogger(DisruptorQueue.class);
    public static final int DEFAULT_BUFFER_SIZE = 65536;
    private static final long DEFAULT_PUBLISH_TIMEOUT_MS = 100;
    private static final int DEFAULT_MAX_RETRIES = 3;
    private static final AtomicInteger WORKER_SEQ = new AtomicInteger(0);

    private final Disruptor<QueueEvent<T>> disruptor;
    private final RingBuffer<QueueEvent<T>> ringBuffer;
    private final AtomicBoolean started = new AtomicBoolean(false);

    // 背压监控指标
    private final AtomicLong rejectedCount = new AtomicLong(0);
    private final AtomicLong timeoutCount = new AtomicLong(0);
    private final AtomicLong successCount = new AtomicLong(0);

    // 配置参数
    private final long publishTimeoutMs;
    private final int maxRetries;
    private final RejectPolicy rejectPolicy;

    /**
     * 拒绝策略枚举。
     */
    public enum RejectPolicy {
        BLOCK,      // 阻塞等待
        FAIL_FAST,  // 快速失败
        RETRY,      // 无休眠短自旋重试后快速失败
        DROP        // 丢弃消息
    }

    public DisruptorQueue() {
        this(DEFAULT_BUFFER_SIZE, DEFAULT_PUBLISH_TIMEOUT_MS, DEFAULT_MAX_RETRIES, RejectPolicy.RETRY);
    }

    public DisruptorQueue(int bufferSize) {
        this(bufferSize, DEFAULT_PUBLISH_TIMEOUT_MS, DEFAULT_MAX_RETRIES, RejectPolicy.RETRY);
    }

    public DisruptorQueue(int bufferSize, long publishTimeoutMs, int maxRetries, @NotNull RejectPolicy rejectPolicy) {
        this(bufferSize, publishTimeoutMs, maxRetries, rejectPolicy, defaultThreadFactory("DisruptorQueue-Worker"));
    }

    public DisruptorQueue(
            int bufferSize,
            long publishTimeoutMs,
            int maxRetries,
            @NotNull RejectPolicy rejectPolicy,
            @NotNull ThreadFactory threadFactory) {
        this.publishTimeoutMs = publishTimeoutMs;
        this.maxRetries = Math.max(1, maxRetries);
        this.rejectPolicy = rejectPolicy;

        int normalizedSize = normalizePowerOfTwo(bufferSize);
        QueueEventFactory<T> eventFactory = new QueueEventFactory<>();

        this.disruptor = new Disruptor<>(
                eventFactory,
                normalizedSize,
                threadFactory,
                ProducerType.MULTI,
                new YieldingWaitStrategy());

        this.ringBuffer = disruptor.getRingBuffer();
    }

    @NotNull
    static ThreadFactory defaultThreadFactory(@NotNull String prefix) {
        return r -> {
            Thread t = new Thread(r, prefix + "-" + WORKER_SEQ.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
    }

    public static int normalizePowerOfTwo(int requestedSize) {
        if (requestedSize <= 2) {
            return 2;
        }
        if (Integer.bitCount(requestedSize) == 1) {
            return requestedSize;
        }
        int highest = Integer.highestOneBit(requestedSize);
        int next = highest << 1;
        return next > 0 ? next : highest;
    }

    /**
     * 启动队列。
     */
    public void start() {
        if (started.compareAndSet(false, true)) {
            disruptor.start();
            log.info("Disruptor queue started with buffer size: {}", ringBuffer.getBufferSize());
        }
    }

    /**
     * 停止队列。
     */
    public void shutdown() {
        if (started.compareAndSet(true, false)) {
            disruptor.shutdown();
            log.info("Disruptor queue shutdown");
        }
    }

    public boolean isStarted() {
        return started.get();
    }

    /**
     * 发布消息到队列（带背压处理）。
     */
    public boolean publish(@NotNull T data) {
        return publish(data, publishTimeoutMs);
    }

    /**
     * 发布消息到队列（无休眠背压处理）。
     */
    public boolean publish(@NotNull T data, long timeoutMs) {
        if (!started.get()) {
            log.warn("Queue is not started, cannot publish message");
            return false;
        }

        long startNanos = System.nanoTime();
        long timeoutNanos = Math.max(0L, timeoutMs) * 1_000_000L;
        int retries = 0;
        int nonIoSpins = 0;

        while (retries < maxRetries) {
            try {
                long sequence = ringBuffer.tryNext();
                try {
                    QueueEvent<T> event = ringBuffer.get(sequence);
                    event.setData(data);
                    event.setTimestamp(System.currentTimeMillis());
                } finally {
                    ringBuffer.publish(sequence);
                }
                successCount.incrementAndGet();
                return true;

            } catch (InsufficientCapacityException e) {
                long elapsedNanos = System.nanoTime() - startNanos;
                if (timeoutNanos > 0 && elapsedNanos >= timeoutNanos) {
                    timeoutCount.incrementAndGet();
                    return handleReject("Timeout after " + (elapsedNanos / 1_000_000L) + "ms");
                }

                switch (rejectPolicy) {
                    case BLOCK -> {
                        try {
                            long sequence = ringBuffer.next();
                            try {
                                QueueEvent<T> event = ringBuffer.get(sequence);
                                event.setData(data);
                                event.setTimestamp(System.currentTimeMillis());
                            } finally {
                                ringBuffer.publish(sequence);
                            }
                            successCount.incrementAndGet();
                            return true;
                        } catch (Exception ex) {
                            log.error("Failed to publish message (blocking mode)", ex);
                            return false;
                        }
                    }
                    case FAIL_FAST -> {
                        rejectedCount.incrementAndGet();
                        log.warn("Queue is full, rejecting message (fail-fast policy)");
                        return false;
                    }
                    case RETRY -> {
                        boolean isNettyIoThread = Thread.currentThread() instanceof FastThreadLocalThread;
                        if (isNettyIoThread || timeoutNanos <= 0) {
                            retries++;
                            if (retries < maxRetries) {
                                Thread.onSpinWait();
                            }
                        } else {
                            // 非 Netty IO 线程：在 timeoutMs 窗口内让出时间片自旋等待消费者推进，避免突发压测无谓丢包
                            nonIoSpins++;
                            if ((nonIoSpins & 0x3F) == 0) {
                                Thread.yield();
                            } else {
                                Thread.onSpinWait();
                            }
                            if ((System.nanoTime() - startNanos) >= timeoutNanos) {
                                timeoutCount.incrementAndGet();
                                return handleReject("Timeout after " + timeoutMs + "ms");
                            }
                        }
                    }
                    case DROP -> {
                        rejectedCount.incrementAndGet();
                        log.warn("Queue is full, dropping message (drop policy)");
                        return false;
                    }
                }
            } catch (Exception e) {
                log.error("Failed to publish message to queue", e);
                return false;
            }
        }

        rejectedCount.incrementAndGet();
        log.warn("Failed to publish message after {} spin retries", maxRetries);
        return false;
    }

    private boolean handleReject(String reason) {
        rejectedCount.incrementAndGet();
        log.warn("Message rejected: {}. Policy: {}", reason, rejectPolicy);
        return false;
    }

    /**
     * 添加单消息消费者。
     */
    public void addConsumer(@NotNull QueueConsumer<T> consumer) {
        @SuppressWarnings("unchecked")
        QueueEventHandler<T>[] handlers = new QueueEventHandler[] { new QueueEventHandler<>(consumer) };
        disruptor.handleEventsWith(handlers);
        log.info("Added consumer: {}", consumer.getClass().getSimpleName());
    }

    /**
     * 添加多个消息消费者（广播模式）。
     */
    @SafeVarargs
    public final void addConsumers(@NotNull QueueConsumer<T>... consumers) {
        @SuppressWarnings("unchecked")
        QueueEventHandler<T>[] handlers = (QueueEventHandler<T>[]) new QueueEventHandler[consumers.length];
        for (int i = 0; i < consumers.length; i++) {
            handlers[i] = new QueueEventHandler<>(consumers[i]);
        }
        disruptor.handleEventsWith(handlers);
        log.info("Added {} consumers for parallel processing", consumers.length);
    }

    /**
     * 只读窥探指定序列号对应槽位的数据引用（用于单测断言消费后槽位引用已清空为 {@code null}）。
     */
    @Nullable
    public T peekSlotData(long sequence) {
        return ringBuffer.get(sequence).getData();
    }

    @NotNull
    public QueueStatus getStatus() {
        return new QueueStatus(
                started.get(),
                ringBuffer.getBufferSize(),
                ringBuffer.remainingCapacity(),
                ringBuffer.getCursor(),
                successCount.get(),
                rejectedCount.get(),
                timeoutCount.get());
    }

    /**
     * 队列事件槽位载体。
     */
    public static class QueueEvent<T> {
        private T data;
        private long timestamp;

        public T getData() {
            return data;
        }

        public void setData(T data) {
            this.data = data;
        }

        public long getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(long timestamp) {
            this.timestamp = timestamp;
        }

        /**
         * 清空槽位引用，确保已消费对象立即可被 GC 回收。
         */
        public void clear() {
            this.data = null;
            this.timestamp = 0L;
        }
    }

    public static class QueueEventFactory<T> implements EventFactory<QueueEvent<T>> {
        @Override
        public QueueEvent<T> newInstance() {
            return new QueueEvent<>();
        }
    }

    public static class QueueEventHandler<T> implements EventHandler<QueueEvent<T>> {
        private final QueueConsumer<T> consumer;

        public QueueEventHandler(@NotNull QueueConsumer<T> consumer) {
            this.consumer = consumer;
        }

        @Override
        public void onEvent(QueueEvent<T> event, long sequence, boolean endOfBatch) {
            try {
                T payload = event.getData();
                if (payload != null) {
                    consumer.consume(payload, sequence, endOfBatch);
                }
            } catch (Exception e) {
                log.error("Error processing queue event at sequence {}", sequence, e);
            } finally {
                event.clear();
            }
        }
    }

    public static class QueueStatus {
        private final boolean started;
        private final int bufferSize;
        private final long remainingCapacity;
        private final long cursor;
        private final long successCount;
        private final long rejectedCount;
        private final long timeoutCount;

        public QueueStatus(boolean started, int bufferSize, long remainingCapacity,
                long cursor, long successCount, long rejectedCount, long timeoutCount) {
            this.started = started;
            this.bufferSize = bufferSize;
            this.remainingCapacity = remainingCapacity;
            this.cursor = cursor;
            this.successCount = successCount;
            this.rejectedCount = rejectedCount;
            this.timeoutCount = timeoutCount;
        }

        public boolean isStarted() {
            return started;
        }

        public int getBufferSize() {
            return bufferSize;
        }

        public long getRemainingCapacity() {
            return remainingCapacity;
        }

        public long getCursor() {
            return cursor;
        }

        public long getSuccessCount() {
            return successCount;
        }

        public long getRejectedCount() {
            return rejectedCount;
        }

        public long getTimeoutCount() {
            return timeoutCount;
        }

        public double getUsageRate() {
            return bufferSize > 0 ? 1.0 - ((double) remainingCapacity / bufferSize) : 0.0;
        }

        public double getRejectRate() {
            long total = successCount + rejectedCount;
            return total > 0 ? (double) rejectedCount / total : 0.0;
        }

        @Override
        public String toString() {
            return String.format(
                    "QueueStatus{started=%s, bufferSize=%d, remaining=%d, cursor=%d, "
                            + "success=%d, rejected=%d, timeout=%d, usageRate=%.2f%%, rejectRate=%.2f%%}",
                    started, bufferSize, remainingCapacity, cursor,
                    successCount, rejectedCount, timeoutCount,
                    getUsageRate() * 100, getRejectRate() * 100);
        }
    }
}
