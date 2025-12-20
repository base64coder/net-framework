package com.dtc.core.queue;

import com.dtc.api.annotations.NotNull;
import com.lmax.disruptor.*;
import com.lmax.disruptor.dsl.Disruptor;
import com.lmax.disruptor.dsl.ProducerType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Singleton;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Disruptor 队列实现（修复版）
 * 基于高性能无锁队列Disruptor实现，提供高吞吐量的消息处理
 * 添加背压处理和拒绝策略
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class DisruptorQueue<T> {

    private static final Logger log = LoggerFactory.getLogger(DisruptorQueue.class);
    private static final int DEFAULT_BUFFER_SIZE = 1024 * 1024; // 1M
    private static final long DEFAULT_PUBLISH_TIMEOUT_MS = 100; // 100ms超时
    private static final int DEFAULT_MAX_RETRIES = 3; // 最大重试次数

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
     * 拒绝策略枚举
     */
    public enum RejectPolicy {
        BLOCK,      // 阻塞等待（默认，兼容旧行为）
        FAIL_FAST,  // 快速失败
        RETRY,      // 重试
        DROP        // 丢弃消息
    }

    public DisruptorQueue() {
        this(DEFAULT_BUFFER_SIZE, DEFAULT_PUBLISH_TIMEOUT_MS, DEFAULT_MAX_RETRIES, RejectPolicy.RETRY);
    }

    public DisruptorQueue(int bufferSize) {
        this(bufferSize, DEFAULT_PUBLISH_TIMEOUT_MS, DEFAULT_MAX_RETRIES, RejectPolicy.RETRY);
    }

    public DisruptorQueue(int bufferSize, long publishTimeoutMs, int maxRetries, RejectPolicy rejectPolicy) {
        this.publishTimeoutMs = publishTimeoutMs;
        this.maxRetries = maxRetries;
        this.rejectPolicy = rejectPolicy;

        // 创建事件工厂
        QueueEventFactory<T> eventFactory = new QueueEventFactory<>();

        // 创建线程池
        Executor executor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "DisruptorQueue-Worker");
            t.setDaemon(true);
            return t;
        });

        // 创建 Disruptor
        this.disruptor = new Disruptor<QueueEvent<T>>(eventFactory, bufferSize, executor, ProducerType.MULTI,
                new YieldingWaitStrategy());

        // 获取 RingBuffer
        this.ringBuffer = disruptor.getRingBuffer();
    }

    /**
     * 启动队列
     */
    public void start() {
        if (started.compareAndSet(false, true)) {
            disruptor.start();
            log.info("Disruptor queue started with buffer size: {}", ringBuffer.getBufferSize());
        }
    }

    /**
     * 停止队列
     */
    public void shutdown() {
        if (started.compareAndSet(true, false)) {
            disruptor.shutdown();
            log.info("Disruptor queue shutdown");
        }
    }

    /**
     * 发布消息到队列（带背压处理）
     *
     * @param data 要发布的数据
     * @return 是否发布成功
     */
    public boolean publish(@NotNull T data) {
        return publish(data, publishTimeoutMs);
    }

    /**
     * 发布消息到队列（带超时）
     *
     * @param data 要发布的数据
     * @param timeoutMs 超时时间（毫秒）
     * @return 是否发布成功
     */
    public boolean publish(@NotNull T data, long timeoutMs) {
        if (!started.get()) {
            log.warn("Queue is not started, cannot publish message");
            return false;
        }

        long startTime = System.currentTimeMillis();
        int retries = 0;

        while (retries < maxRetries) {
            try {
                // 尝试获取序列号（非阻塞）
                // tryNext() 在容量不足时会抛出 InsufficientCapacityException
                long sequence = ringBuffer.tryNext();

                // 成功获取序列号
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
                // Disruptor抛出容量不足异常，队列已满
                long elapsed = System.currentTimeMillis() - startTime;
                if (elapsed >= timeoutMs) {
                    timeoutCount.incrementAndGet();
                    return handleReject(data, "Timeout after " + elapsed + "ms");
                }

                // 根据拒绝策略处理
                switch (rejectPolicy) {
                    case BLOCK:
                        // 阻塞等待（兼容旧行为）
                        try {
                            long sequence = ringBuffer.next();
                            QueueEvent<T> event = ringBuffer.get(sequence);
                            event.setData(data);
                            event.setTimestamp(System.currentTimeMillis());
                            ringBuffer.publish(sequence);
                            successCount.incrementAndGet();
                            return true;
                        } catch (Exception ex) {
                            log.error("Failed to publish message (blocking mode)", ex);
                            return false;
                        }

                    case FAIL_FAST:
                        rejectedCount.incrementAndGet();
                        log.warn("Queue is full, rejecting message (fail-fast policy)");
                        return false;

                    case RETRY:
                        // 短暂休眠后重试
                        retries++;
                        if (retries < maxRetries) {
                            try {
                                Thread.sleep(1); // 1ms后重试
                            } catch (InterruptedException ie) {
                                Thread.currentThread().interrupt();
                                return false;
                            }
                        }
                        break;

                    case DROP:
                        rejectedCount.incrementAndGet();
                        log.warn("Queue is full, dropping message (drop policy)");
                        return false;
                }
            } catch (Exception e) {
                log.error("Failed to publish message to queue", e);
                return false;
            }
        }

        // 重试次数用尽
        rejectedCount.incrementAndGet();
        log.warn("Failed to publish message after {} retries", maxRetries);
        return false;
    }

    /**
     * 处理拒绝策略
     */
    private boolean handleReject(@NotNull T data, String reason) {
        rejectedCount.incrementAndGet();
        log.warn("Message rejected: {}. Policy: {}", reason, rejectPolicy);

        switch (rejectPolicy) {
            case FAIL_FAST:
            case DROP:
                return false;
            case RETRY:
                // 如果还有重试机会，返回false让调用者决定
                return false;
            case BLOCK:
                // 不应该到这里
                return false;
            default:
                return false;
        }
    }

    /**
     * 添加消息消费者
     * 
     * @param consumer 消息消费者
     */
    public void addConsumer(@NotNull QueueConsumer<T> consumer) {
        @SuppressWarnings("unchecked")
        QueueEventHandler<T>[] handlers = new QueueEventHandler[] { new QueueEventHandler<>(consumer) };
        disruptor.handleEventsWith(handlers);
        log.info("Added consumer: {}", consumer.getClass().getSimpleName());
    }

    /**
     * 添加多个消息消费者，用于并行处理
     * 
     * @param consumers 消息消费者数组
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
     * 获取队列状态（包含背压指标）
     */
    @NotNull
    public QueueStatus getStatus() {
        return new QueueStatus(
            started.get(),
            ringBuffer.getBufferSize(),
            ringBuffer.remainingCapacity(),
            ringBuffer.getCursor(),
            successCount.get(),
            rejectedCount.get(),
            timeoutCount.get()
        );
    }

    /**
     * 队列事件数据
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
    }

    /**
     * 队列事件工厂
     */
    public static class QueueEventFactory<T> implements EventFactory<QueueEvent<T>> {
        @Override
        public QueueEvent<T> newInstance() {
            return new QueueEvent<>();
        }
    }

    /**
     * 队列事件处理器
     */
    public static class QueueEventHandler<T> implements EventHandler<QueueEvent<T>> {
        private final QueueConsumer<T> consumer;

        public QueueEventHandler(@NotNull QueueConsumer<T> consumer) {
            this.consumer = consumer;
        }

        @Override
        public void onEvent(QueueEvent<T> event, long sequence, boolean endOfBatch) throws Exception {
            try {
                consumer.consume(event.getData(), sequence, endOfBatch);
            } catch (Exception e) {
                log.error("Error processing queue event", e);
                // 可以通过路由管理器实现错误处理逻辑
            }
        }
    }

    /**
     * 队列状态（扩展版）
     */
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

        /**
         * 计算队列使用率
         */
        public double getUsageRate() {
            return 1.0 - ((double) remainingCapacity / bufferSize);
        }

        /**
         * 计算拒绝率
         */
        public double getRejectRate() {
            long total = successCount + rejectedCount;
            return total > 0 ? (double) rejectedCount / total : 0.0;
        }

        @Override
        public String toString() {
            return String.format(
                "QueueStatus{started=%s, bufferSize=%d, remaining=%d, cursor=%d, " +
                "success=%d, rejected=%d, timeout=%d, usageRate=%.2f%%, rejectRate=%.2f%%}",
                started, bufferSize, remainingCapacity, cursor,
                successCount, rejectedCount, timeoutCount,
                getUsageRate() * 100, getRejectRate() * 100
            );
        }
    }
}
