package com.dtc.core.messaging;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.messaging.handler.CustomMessageHandler;
import com.dtc.core.messaging.handler.MqttMessageHandler;
import com.dtc.core.messaging.handler.TcpMessageHandler;
import com.dtc.core.messaging.handler.UdpMessageHandler;
import com.dtc.core.messaging.handler.WebSocketMessageHandler;
import com.dtc.core.messaging.retry.DeadLetterQueue;
import com.dtc.core.messaging.retry.DeadLetterQueueConsumer;
import com.dtc.core.messaging.retry.RetryConfig;
import com.dtc.core.metrics.MetricsRegistry;
import com.dtc.core.queue.QueueConsumer;
import com.dtc.core.statistics.StatisticsCollector;

import io.netty.util.ReferenceCounted;
import io.netty.util.ReferenceCountUtil;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 网络消息消费者。
 * <p>从 {@link com.dtc.core.queue.ShardedDisruptorQueue} 消费 {@link NetworkMessageEvent} 并分发给各协议处理器。
 * <p>默认 {@code retryOnByteBufEnabled = false}：对不可重放且受引用计数管理的
 * {@link ReferenceCounted}（{@code ByteBuf} / {@code WebSocketFrame} / {@code DatagramPacket}）异常直接释放缓冲并送入
 * {@link DeadLetterQueue}，禁止异步延迟重放破坏同玩家保序与读空缓冲；可重放的非 {@code ByteBuf} 事件仍按 {@link RetryConfig} 退避重试。
 */
@Singleton
public class NetworkMessageConsumer implements QueueConsumer<NetworkMessageEvent> {

    private static final Logger log = LoggerFactory.getLogger(NetworkMessageConsumer.class);

    private final StatisticsCollector statisticsCollector;
    private final Map<String, Consumer<NetworkMessageEvent>> protocolHandlers = new ConcurrentHashMap<>();

    private final WebSocketMessageHandler webSocketMessageHandler;
    private final MqttMessageHandler mqttMessageHandler;
    private final TcpMessageHandler tcpMessageHandler;
    private final UdpMessageHandler udpMessageHandler;
    private final CustomMessageHandler customMessageHandler;

    private final RetryConfig retryConfig;
    private final DeadLetterQueue deadLetterQueue;
    private final ScheduledExecutorService retryExecutor;
    private final DeadLetterQueueConsumer dlqConsumer;
    private final Map<String, RetryTask> retryTasks = new ConcurrentHashMap<>();

    /**
     * 默认关闭针对 ByteBuf / ReferenceCounted 的异步重试，防止乱序及已释放 ByteBuf 二次读取。
     */
    private volatile boolean retryOnByteBufEnabled = false;
    private volatile @Nullable MetricsRegistry metricsRegistry;

    @Inject
    public NetworkMessageConsumer(@NotNull StatisticsCollector statisticsCollector,
            @NotNull WebSocketMessageHandler webSocketMessageHandler,
            @NotNull MqttMessageHandler mqttMessageHandler,
            @NotNull TcpMessageHandler tcpMessageHandler,
            @NotNull UdpMessageHandler udpMessageHandler,
            @NotNull CustomMessageHandler customMessageHandler) {
        this.statisticsCollector = statisticsCollector;
        this.webSocketMessageHandler = webSocketMessageHandler;
        this.mqttMessageHandler = mqttMessageHandler;
        this.tcpMessageHandler = tcpMessageHandler;
        this.udpMessageHandler = udpMessageHandler;
        this.customMessageHandler = customMessageHandler;

        this.retryConfig = new RetryConfig();
        this.deadLetterQueue = new DeadLetterQueue();
        this.retryExecutor = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "MessageRetry-Thread");
            t.setDaemon(true);
            return t;
        });

        this.dlqConsumer = new DeadLetterQueueConsumer(
                deadLetterQueue,
                5000,
                true);

        registerProtocolHandlers();
    }

    private void registerProtocolHandlers() {
        protocolHandlers.put("WebSocket", webSocketMessageHandler::handleMessage);
        protocolHandlers.put("WS", webSocketMessageHandler::handleMessage);
        protocolHandlers.put("WSS", webSocketMessageHandler::handleMessage);
        protocolHandlers.put("MQTT", mqttMessageHandler::handleMessage);
        protocolHandlers.put("TCP", tcpMessageHandler::handleMessage);
        protocolHandlers.put("tcp", tcpMessageHandler::handleMessage);
        protocolHandlers.put("UDP", udpMessageHandler::handleMessage);
        protocolHandlers.put("Custom", customMessageHandler::handleMessage);
        protocolHandlers.put("UNKNOWN", customMessageHandler::handleMessage);
        protocolHandlers.put("unknown", customMessageHandler::handleMessage);
    }

    public boolean isRetryOnByteBufEnabled() {
        return retryOnByteBufEnabled;
    }

    public void setRetryOnByteBufEnabled(boolean retryOnByteBufEnabled) {
        this.retryOnByteBufEnabled = retryOnByteBufEnabled;
    }

    @com.google.inject.Inject(optional = true)
    public void setMetricsRegistry(@Nullable MetricsRegistry metricsRegistry) {
        this.metricsRegistry = metricsRegistry;
    }

    @Override
    public void consume(@NotNull NetworkMessageEvent event, long sequence, boolean endOfBatch) {
        if (event == null || !event.isValid()) {
            if (event != null) {
                releaseIfReferenceCounted(event.getMessage());
            }
            log.warn("Invalid event received, skipping");
            return;
        }

        processMessageWithRetry(event, 0);
    }

    private void processMessageWithRetry(@NotNull NetworkMessageEvent event, int retryCount) {
        try {
            String protocolType = event.getProtocolType();
            if (protocolType == null || protocolType.isEmpty()) {
                log.warn("Event has no protocol type, skipping: {}", event.getEventId());
                releaseIfReferenceCounted(event.getMessage());
                sendToDLQ(event, "No protocol type", retryCount);
                return;
            }

            Consumer<NetworkMessageEvent> handler = resolveProtocolHandler(protocolType);
            if (handler == null) {
                log.warn("No handler found for protocol: {}", protocolType);
                releaseIfReferenceCounted(event.getMessage());
                sendToDLQ(event, "No handler for protocol: " + protocolType, retryCount);
                return;
            }

            statisticsCollector.onRequestStart();

            long startNanos = System.nanoTime();
            handler.accept(event);
            long elapsedNanos = System.nanoTime() - startNanos;
            long processingTime = elapsedNanos / 1_000_000L;
            statisticsCollector.onRequestComplete(processingTime);
            MetricsRegistry mr = this.metricsRegistry;
            if (mr != null) {
                mr.recordTimer("dtc.message.process.duration", elapsedNanos, "protocol", protocolType);
                mr.incrementCounter("dtc.message.processed", 1L);
            }

            cancelRetryTask(event.getEventId());

        } catch (Exception e) {
            log.error("Error processing message event: {} (retry: {}/{})",
                    event.getEventId(), retryCount, retryConfig.getMaxRetries(), e);
            statisticsCollector.onRequestError();

            boolean nonReplayableBuffer = (event.getMessage() instanceof ReferenceCounted) && !retryOnByteBufEnabled;
            if (!nonReplayableBuffer && retryCount < retryConfig.getMaxRetries()) {
                scheduleRetry(event, retryCount + 1);
            } else {
                releaseIfReferenceCounted(event.getMessage());
                String reason = nonReplayableBuffer
                        ? "Non-replayable buffer failure: " + e.getMessage()
                        : "Max retries exceeded: " + e.getMessage();
                sendToDLQ(event, reason, retryCount);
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

    private void scheduleRetry(@NotNull NetworkMessageEvent event, int retryCount) {
        long delayMs = retryConfig.calculateDelay(retryCount);

        log.debug("Scheduling retry {} for event: {} after {}ms",
                retryCount, event.getEventId(), delayMs);

        RetryTask retryTask = new RetryTask(event, retryCount);
        retryTasks.put(event.getEventId(), retryTask);

        retryExecutor.schedule(() -> {
            try {
                if (retryTasks.containsKey(event.getEventId())) {
                    processMessageWithRetry(event, retryCount);
                }
            } finally {
                retryTasks.remove(event.getEventId());
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    private void cancelRetryTask(String eventId) {
        retryTasks.remove(eventId);
    }

    private void sendToDLQ(@NotNull NetworkMessageEvent event, String reason, int retryCount) {
        deadLetterQueue.add(event, reason, retryCount);
        log.warn("Message sent to DLQ: eventId={}, reason={}, retryCount={}",
                event.getEventId(), reason, retryCount);
    }

    private static void releaseIfReferenceCounted(@Nullable Object msg) {
        if (msg instanceof ReferenceCounted rc && rc.refCnt() > 0) {
            ReferenceCountUtil.safeRelease(rc);
        }
    }

    private static class RetryTask {
        @SuppressWarnings("unused")
        private final NetworkMessageEvent event;
        @SuppressWarnings("unused")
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

    public DeadLetterQueue getDeadLetterQueue() {
        return deadLetterQueue;
    }

    public RetryConfig getRetryConfig() {
        return retryConfig;
    }

    public DeadLetterQueueConsumer getDlqConsumer() {
        return dlqConsumer;
    }

    public void shutdown() {
        if (dlqConsumer != null) {
            dlqConsumer.stop();
        }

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
