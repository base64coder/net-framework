package com.dtc.core.messaging.retry;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.messaging.NetworkMessageEvent;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 死信队列（Dead Letter Queue, DLQ）
 * 
 * 用于存储无法处理的消息，避免消息丢失
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class DeadLetterQueue {
    
    private static final Logger log = LoggerFactory.getLogger(DeadLetterQueue.class);
    
    private final BlockingQueue<DeadLetterMessage> dlq;
    private final AtomicLong totalRejectedCount = new AtomicLong(0);
    private final int maxSize;
    
    public DeadLetterQueue() {
        this(10000); // 默认最大10000条消息
    }
    
    public DeadLetterQueue(int maxSize) {
        this.maxSize = maxSize;
        this.dlq = new LinkedBlockingQueue<>(maxSize);
    }
    
    /**
     * 将消息添加到死信队列
     * 
     * @param event 消息事件
     * @param reason 失败原因
     * @param retryCount 重试次数
     */
    public void add(@NotNull NetworkMessageEvent event, String reason, int retryCount) {
        DeadLetterMessage dlqMessage = new DeadLetterMessage(event, reason, retryCount, System.currentTimeMillis());
        
        if (dlq.offer(dlqMessage)) {
            totalRejectedCount.incrementAndGet();
            log.warn("Message sent to DLQ: eventId={}, reason={}, retryCount={}, totalDLQSize={}", 
                    event.getEventId(), reason, retryCount, dlq.size());
        } else {
            log.error("DLQ is full, message lost: eventId={}, reason={}", event.getEventId(), reason);
        }
    }
    
    /**
     * 从死信队列获取消息（阻塞）
     * 
     * @return 死信消息，如果队列为空则返回null
     */
    public DeadLetterMessage poll() {
        return dlq.poll();
    }
    
    /**
     * 获取死信队列当前大小
     */
    public int size() {
        return dlq.size();
    }
    
    /**
     * 获取总拒绝消息数
     */
    public long getTotalRejectedCount() {
        return totalRejectedCount.get();
    }
    
    /**
     * 清空死信队列
     */
    public void clear() {
        dlq.clear();
        log.info("DLQ cleared");
    }
    
    /**
     * 死信消息
     */
    public static class DeadLetterMessage {
        private final NetworkMessageEvent event;
        private final String reason;
        private final int retryCount;
        private final long timestamp;
        
        public DeadLetterMessage(NetworkMessageEvent event, String reason, int retryCount, long timestamp) {
            this.event = event;
            this.reason = reason;
            this.retryCount = retryCount;
            this.timestamp = timestamp;
        }
        
        public NetworkMessageEvent getEvent() {
            return event;
        }
        
        public String getReason() {
            return reason;
        }
        
        public int getRetryCount() {
            return retryCount;
        }
        
        public long getTimestamp() {
            return timestamp;
        }
    }
}
