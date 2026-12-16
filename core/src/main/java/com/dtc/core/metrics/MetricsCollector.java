package com.dtc.core.metrics;

import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.messaging.NetworkMessageQueue;
import com.dtc.core.queue.DisruptorQueue;
import com.dtc.core.statistics.StatisticsCollector;

import io.netty.util.internal.PlatformDependent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 指标收集器：定期采集 Netty 堆外内存、活跃连接数、分片队列使用率/拒绝数及请求吞吐指标并同步至 {@link MetricsRegistry}。
 */
@Singleton
public class MetricsCollector {

    private static final Logger log = LoggerFactory.getLogger(MetricsCollector.class);

    private final @NotNull MetricsRegistry metricsRegistry;
    private final @NotNull ScheduledExecutorService scheduler;
    private volatile @Nullable StatisticsCollector statisticsCollector;
    private volatile @Nullable NetworkMessageQueue messageQueue;
    private volatile boolean started = false;

    @Inject
    public MetricsCollector(@NotNull MetricsRegistry metricsRegistry) {
        this.metricsRegistry = metricsRegistry;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "metrics-collector");
            thread.setDaemon(true);
            return thread;
        });
    }

    @com.google.inject.Inject(optional = true)
    public void setStatisticsCollector(@Nullable StatisticsCollector statisticsCollector) {
        this.statisticsCollector = statisticsCollector;
    }

    @com.google.inject.Inject(optional = true)
    public void setMessageQueue(@Nullable NetworkMessageQueue messageQueue) {
        this.messageQueue = messageQueue;
    }

    /**
     * 启动指标收集器。
     */
    public void start() {
        if (started) {
            return;
        }

        log.info("Starting metrics collection...");
        scheduler.scheduleAtFixedRate(this::collectMetrics, 30, 30, TimeUnit.SECONDS);
        started = true;
        log.info("Metrics collection started");
    }

    /**
     * 停止指标收集器。
     */
    public void stop() {
        if (!started) {
            return;
        }

        log.info("Stopping metrics collection...");

        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }

        started = false;
        log.info("Metrics collection stopped");
    }

    /**
     * 采集并刷新运行时指标快照。
     */
    private void collectMetrics() {
        try {
            long directMem = PlatformDependent.usedDirectMemory();
            if (directMem >= 0) {
                metricsRegistry.setGauge("dtc.netty.direct.memory.bytes", directMem);
            }

            StatisticsCollector stats = this.statisticsCollector;
            if (stats != null) {
                metricsRegistry.setGauge("dtc.connections.active", stats.getActiveConnections());
                metricsRegistry.setGauge("dtc.requests.active", stats.getActiveRequestCount());
                metricsRegistry.setGauge("dtc.requests.total", stats.getTotalRequests());
                metricsRegistry.setGauge("dtc.requests.errors", stats.getErrorRequestCount());
            }

            NetworkMessageQueue queue = this.messageQueue;
            if (queue != null) {
                DisruptorQueue.QueueStatus qs = queue.getStatus();
                metricsRegistry.setGauge("dtc.queue.buffer.size", qs.getBufferSize());
                metricsRegistry.setGauge("dtc.queue.remaining.capacity", qs.getRemainingCapacity());
                metricsRegistry.setGauge("dtc.queue.rejected.total", qs.getRejectedCount());
                metricsRegistry.setGauge("dtc.queue.usage.permille", Math.round(qs.getUsageRate() * 1000.0));
            }

            Map<String, Long> counters = metricsRegistry.getAllCounters();
            if (counters != null && !counters.isEmpty()) {
                log.debug("Collected {} counter metrics", counters.size());
            }

            Map<String, Long> gauges = metricsRegistry.getAllGauges();
            if (gauges != null && !gauges.isEmpty()) {
                log.debug("Collected {} gauge metrics", gauges.size());
            }

        } catch (Exception e) {
            log.error("Failed to collect metrics", e);
        }
    }

    public boolean isStarted() {
        return started;
    }
}
