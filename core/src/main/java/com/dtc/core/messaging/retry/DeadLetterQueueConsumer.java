package com.dtc.core.messaging.retry;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.messaging.NetworkMessageEvent;
import jakarta.inject.Singleton;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 死信队列消费者
 * 
 * 自动消费死信队列中的消息，支持以下触发方式：
 * 1. 定时轮询（默认每5秒检查一次）
 * 2. 手动触发
 * 3. 事件驱动（当消息进入DLQ时立即处理）
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class DeadLetterQueueConsumer {
    
    private static final Logger log = LoggerFactory.getLogger(DeadLetterQueueConsumer.class);
    
    private final DeadLetterQueue deadLetterQueue;
    private final ScheduledExecutorService executor;
    private final AtomicBoolean running = new AtomicBoolean(false);
    
    // 配置参数
    private final long pollIntervalMs; // 轮询间隔（毫秒）
    private final boolean autoStart;   // 是否自动启动
    
    // 死信消息处理器（可选）
    private Consumer<DeadLetterQueue.DeadLetterMessage> dlqHandler;
    
    public DeadLetterQueueConsumer(@NotNull DeadLetterQueue deadLetterQueue) {
        this(deadLetterQueue, 5000, true); // 默认5秒轮询，自动启动
    }
    
    public DeadLetterQueueConsumer(@NotNull DeadLetterQueue deadLetterQueue, 
                                   long pollIntervalMs, 
                                   boolean autoStart) {
        this.deadLetterQueue = deadLetterQueue;
        this.pollIntervalMs = pollIntervalMs;
        this.autoStart = autoStart;
        this.executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "DLQ-Consumer-Thread");
            t.setDaemon(true);
            return t;
        });
        
        if (autoStart) {
            start();
        }
    }
    
    /**
     * 设置死信消息处理器
     * 
     * @param handler 处理器函数，接收死信消息并处理
     */
    public void setHandler(Consumer<DeadLetterQueue.DeadLetterMessage> handler) {
        this.dlqHandler = handler;
    }
    
    /**
     * 启动死信队列消费者
     */
    public void start() {
        if (running.compareAndSet(false, true)) {
            log.info("Starting DLQ consumer with poll interval: {}ms", pollIntervalMs);
            
            // 定时轮询死信队列
            executor.scheduleWithFixedDelay(
                this::processDLQMessages,
                0, // 立即开始
                pollIntervalMs,
                TimeUnit.MILLISECONDS
            );
        }
    }
    
    /**
     * 停止死信队列消费者
     */
    public void stop() {
        if (running.compareAndSet(true, false)) {
            log.info("Stopping DLQ consumer");
            executor.shutdown();
            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
    
    /**
     * 处理死信队列中的消息
     * 每次处理一批消息（最多10条），避免阻塞
     */
    private void processDLQMessages() {
        if (!running.get()) {
            return;
        }
        
        int processed = 0;
        int batchSize = 10; // 每批处理10条消息
        
        while (processed < batchSize && running.get()) {
            DeadLetterQueue.DeadLetterMessage dlqMessage = deadLetterQueue.poll();
            if (dlqMessage == null) {
                // 队列为空，退出
                break;
            }
            
            try {
                processMessage(dlqMessage);
                processed++;
            } catch (Exception e) {
                log.error("Failed to process DLQ message: {}", dlqMessage.getEvent().getEventId(), e);
                // 处理失败的消息可以重新放回队列，或者记录到日志/数据库
                // 这里选择记录错误，避免无限循环
            }
        }
        
        if (processed > 0) {
            log.debug("Processed {} messages from DLQ", processed);
        }
    }
    
    /**
     * 处理单条死信消息
     */
    private void processMessage(@NotNull DeadLetterQueue.DeadLetterMessage dlqMessage) {
        NetworkMessageEvent event = dlqMessage.getEvent();
        String reason = dlqMessage.getReason();
        int retryCount = dlqMessage.getRetryCount();
        long age = System.currentTimeMillis() - dlqMessage.getTimestamp();
        
        log.warn("Processing DLQ message: eventId={}, reason={}, retryCount={}, age={}ms", 
                event.getEventId(), reason, retryCount, age);
        
        // 如果有自定义处理器，使用它处理
        if (dlqHandler != null) {
            try {
                dlqHandler.accept(dlqMessage);
                log.info("DLQ message processed by custom handler: {}", event.getEventId());
            } catch (Exception e) {
                log.error("Custom DLQ handler failed for message: {}", event.getEventId(), e);
                // 默认处理：记录日志
                defaultProcess(dlqMessage);
            }
        } else {
            // 默认处理：记录日志
            defaultProcess(dlqMessage);
        }
    }
    
    /**
     * 默认处理方式：记录日志
     * 实际应用中，可以：
     * 1. 保存到数据库
     * 2. 发送告警通知
     * 3. 重新尝试处理（如果问题已修复）
     * 4. 发送到外部监控系统
     */
    private void defaultProcess(@NotNull DeadLetterQueue.DeadLetterMessage dlqMessage) {
        NetworkMessageEvent event = dlqMessage.getEvent();
        log.error("DLQ Message Details - eventId: {}, protocol: {}, reason: {}, retryCount: {}, timestamp: {}", 
                event.getEventId(),
                event.getProtocolType(),
                dlqMessage.getReason(),
                dlqMessage.getRetryCount(),
                dlqMessage.getTimestamp());
        
        // TODO: 可以在这里添加更多处理逻辑，如：
        // - 保存到数据库
        // - 发送告警
        // - 通知管理员
    }
    
    /**
     * 手动触发处理（立即处理一次）
     */
    public void processNow() {
        processDLQMessages();
    }
    
    /**
     * 检查是否正在运行
     */
    public boolean isRunning() {
        return running.get();
    }
    
    /**
     * 获取当前DLQ大小
     */
    public int getDLQSize() {
        return deadLetterQueue.size();
    }
}
