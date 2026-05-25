package com.dtc.core.messaging;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.messaging.handler.CustomMessageHandler;
import com.dtc.core.messaging.handler.HttpMessageHandler;
import com.dtc.core.messaging.handler.MqttMessageHandler;
import com.dtc.core.messaging.handler.TcpMessageHandler;
import com.dtc.core.messaging.handler.UdpMessageHandler;
import com.dtc.core.messaging.handler.WebSocketMessageHandler;
import com.dtc.core.messaging.retry.DeadLetterQueue;
import com.dtc.core.messaging.retry.RetryConfig;
import com.dtc.core.queue.QueueConsumer;
import com.dtc.core.statistics.StatisticsCollector;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 网络消息消费者
 * 从DisruptorQueue消费NetworkMessageEvent并分发给协议处理器
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class NetworkMessageConsumer implements QueueConsumer<NetworkMessageEvent> {

    private static final Logger log = LoggerFactory.getLogger(NetworkMessageConsumer.class);

    private final StatisticsCollector statisticsCollector;
    private final Map<String, Consumer<NetworkMessageEvent>> protocolHandlers = new ConcurrentHashMap<>();

    // 注入的协议处理器
    private final HttpMessageHandler httpMessageHandler;
    private final WebSocketMessageHandler webSocketMessageHandler;
    private final MqttMessageHandler mqttMessageHandler;
    private final TcpMessageHandler tcpMessageHandler;
    private final UdpMessageHandler udpMessageHandler;
    private final CustomMessageHandler customMessageHandler;
    
    // ✅ 重试机制和死信队列
    private final RetryConfig retryConfig;
    private final DeadLetterQueue deadLetterQueue;
    private final ScheduledExecutorService retryExecutor;
    
    // ✅ 死信队列消费者（可选）
    private com.dtc.core.messaging.retry.DeadLetterQueueConsumer dlqConsumer;
    
    // 重试任务跟踪（用于取消已成功的重试）
    private final Map<String, RetryTask> retryTasks = new ConcurrentHashMap<>();

    @Inject
    public NetworkMessageConsumer(@NotNull StatisticsCollector statisticsCollector,
            @NotNull HttpMessageHandler httpMessageHandler,
            @NotNull WebSocketMessageHandler webSocketMessageHandler,
            @NotNull MqttMessageHandler mqttMessageHandler,
            @NotNull TcpMessageHandler tcpMessageHandler,
            @NotNull UdpMessageHandler udpMessageHandler,
            @NotNull CustomMessageHandler customMessageHandler) {
        this.statisticsCollector = statisticsCollector;
        this.httpMessageHandler = httpMessageHandler;
        this.webSocketMessageHandler = webSocketMessageHandler;
        this.mqttMessageHandler = mqttMessageHandler;
        this.tcpMessageHandler = tcpMessageHandler;
        this.udpMessageHandler = udpMessageHandler;
        this.customMessageHandler = customMessageHandler;
        
        // ✅ 初始化重试配置和死信队列
        this.retryConfig = new RetryConfig(); // 使用默认配置
        this.deadLetterQueue = new DeadLetterQueue();
        this.retryExecutor = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "MessageRetry-Thread");
            t.setDaemon(true);
            return t;
        });
        
        // ✅ 初始化死信队列消费者（自动启动，每5秒轮询一次）
        this.dlqConsumer = new com.dtc.core.messaging.retry.DeadLetterQueueConsumer(
                deadLetterQueue, 
                5000, // 5秒轮询间隔
                true  // 自动启动
        );

        // 注册协议处理器
        registerProtocolHandlers();
    }

    /**
     * 注册协议处理器
     */
    private void registerProtocolHandlers() {
        protocolHandlers.put("HTTP", httpMessageHandler::handleMessage);
        protocolHandlers.put("HTTPS", httpMessageHandler::handleMessage);
        protocolHandlers.put("WebSocket", webSocketMessageHandler::handleMessage);
        protocolHandlers.put("WS", webSocketMessageHandler::handleMessage);
        protocolHandlers.put("WSS", webSocketMessageHandler::handleMessage);
        protocolHandlers.put("MQTT", mqttMessageHandler::handleMessage);
        protocolHandlers.put("TCP", tcpMessageHandler::handleMessage);
        protocolHandlers.put("tcp", tcpMessageHandler::handleMessage);
        protocolHandlers.put("UDP", udpMessageHandler::handleMessage);
        protocolHandlers.put("Custom", customMessageHandler::handleMessage);
        // NetworkMessageHandler 在协议未知时使用 UNKNOWN，回落到 Custom 通用处理而非死信
        protocolHandlers.put("UNKNOWN", customMessageHandler::handleMessage);
        protocolHandlers.put("unknown", customMessageHandler::handleMessage);
    }

    @Override
    public void consume(@NotNull NetworkMessageEvent event, long sequence, boolean endOfBatch) {
        if (event == null || !event.isValid()) {
            log.warn("Invalid event received, skipping");
            return;
        }

        // ✅ 处理消息（带重试机制）
        processMessageWithRetry(event, 0);
    }
    
    /**
     * ✅ 处理消息（带重试机制）
     * 
     * @param event 消息事件
     * @param retryCount 当前重试次数
     */
    private void processMessageWithRetry(@NotNull NetworkMessageEvent event, int retryCount) {
        try {
            String protocolType = event.getProtocolType();
            if (protocolType == null || protocolType.isEmpty()) {
                log.warn("Event has no protocol type, skipping: {}", event.getEventId());
                sendToDLQ(event, "No protocol type", retryCount);
                return;
            }

            Consumer<NetworkMessageEvent> handler = resolveProtocolHandler(protocolType);
            if (handler == null) {
                log.warn("No handler found for protocol: {}", protocolType);
                sendToDLQ(event, "No handler for protocol: " + protocolType, retryCount);
                return;
            }

            // 更新统计信息
            statisticsCollector.onRequestStart();

            // 处理消息
            long startTime = System.currentTimeMillis();
            handler.accept(event);
            long processingTime = System.currentTimeMillis() - startTime;
            statisticsCollector.onRequestComplete(processingTime);
            
            // ✅ 处理成功，取消可能存在的重试任务
            cancelRetryTask(event.getEventId());

        } catch (Exception e) {
            log.error("Error processing message event: {} (retry: {}/{})", 
                    event.getEventId(), retryCount, retryConfig.getMaxRetries(), e);
            statisticsCollector.onRequestError();
            
            // ✅ 重试机制
            if (retryCount < retryConfig.getMaxRetries()) {
                scheduleRetry(event, retryCount + 1);
            } else {
                // ✅ 重试次数用尽，发送到死信队列
                sendToDLQ(event, "Max retries exceeded: " + e.getMessage(), retryCount);
            }
        }
    }
    
    @Nullable
    private Consumer<NetworkMessageEvent> resolveProtocolHandler(@NotNull String protocolType) {
        Consumer<NetworkMessageEvent> handler = protocolHandlers.get(protocolType);
        if (handler != null) {
            return handler;
        }
        for (Map.Entry<String, Consumer<NetworkMessageEvent>> entry : protocolHandlers.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(protocolType)) {
                return entry.getValue();
            }
        }
        return null;
    }

    /**
     * ✅ 安排重试（指数退避）
     */
    private void scheduleRetry(@NotNull NetworkMessageEvent event, int retryCount) {
        long delayMs = retryConfig.calculateDelay(retryCount);
        
        log.debug("Scheduling retry {} for event: {} after {}ms", 
                retryCount, event.getEventId(), delayMs);
        
        // 创建重试任务
        RetryTask retryTask = new RetryTask(event, retryCount);
        retryTasks.put(event.getEventId(), retryTask);
        
        // 使用 ScheduledExecutorService 延迟执行
        retryExecutor.schedule(() -> {
            try {
                // 检查任务是否已被取消
                if (retryTasks.containsKey(event.getEventId())) {
                    processMessageWithRetry(event, retryCount);
                }
            } finally {
                // 清理任务
                retryTasks.remove(event.getEventId());
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }
    
    /**
     * ✅ 取消重试任务
     */
    private void cancelRetryTask(String eventId) {
        retryTasks.remove(eventId);
    }
    
    /**
     * ✅ 发送消息到死信队列
     */
    private void sendToDLQ(@NotNull NetworkMessageEvent event, String reason, int retryCount) {
        deadLetterQueue.add(event, reason, retryCount);
        log.warn("Message sent to DLQ: eventId={}, reason={}, retryCount={}", 
                event.getEventId(), reason, retryCount);
    }
    
    /**
     * 重试任务
     */
    private static class RetryTask {
        private final NetworkMessageEvent event;
        private final int retryCount;
        
        public RetryTask(NetworkMessageEvent event, int retryCount) {
            this.event = event;
            this.retryCount = retryCount;
        }
    }

    public void onError(Throwable error) {
        log.error("Error in NetworkMessageConsumer", error);
        if (statisticsCollector != null) {
            statisticsCollector.onRequestError();
        }
    }
    
    /**
     * ✅ 获取死信队列
     */
    public DeadLetterQueue getDeadLetterQueue() {
        return deadLetterQueue;
    }
    
    /**
     * ✅ 获取重试配置
     */
    public RetryConfig getRetryConfig() {
        return retryConfig;
    }
    
    /**
     * ✅ 获取死信队列消费者
     */
    public com.dtc.core.messaging.retry.DeadLetterQueueConsumer getDlqConsumer() {
        return dlqConsumer;
    }
    
    /**
     * ✅ 关闭资源
     */
    public void shutdown() {
        // 停止死信队列消费者
        if (dlqConsumer != null) {
            dlqConsumer.stop();
        }
        
        // 停止重试执行器
        if (retryExecutor != null && !retryExecutor.isShutdown()) {
            retryExecutor.shutdown();
            try {
                if (!retryExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    retryExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                retryExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
