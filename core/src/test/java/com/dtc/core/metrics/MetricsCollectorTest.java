package com.dtc.core.metrics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * MetricsCollector 测试
 */
class MetricsCollectorTest {

    private MetricsCollector metricsCollector;

    @Mock
    private MetricsRegistry metricsRegistry;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        metricsCollector = new MetricsCollector(metricsRegistry);
    }

    @Test
    void testStart() {
        assertFalse(metricsCollector.isStarted());
        
        metricsCollector.start();
        
        assertTrue(metricsCollector.isStarted());
    }

    @Test
    void testStartTwice() {
        metricsCollector.start();
        metricsCollector.start();
        
        // 应该只启动一次
        assertTrue(metricsCollector.isStarted());
    }

    @Test
    void testStop() throws InterruptedException {
        metricsCollector.start();
        metricsCollector.stop();
        
        // 等待停止完成
        Thread.sleep(100);
        
        assertFalse(metricsCollector.isStarted());
    }

    @Test
    void testStopWhenNotStarted() {
        metricsCollector.stop();
        
        assertFalse(metricsCollector.isStarted());
    }

    @Test
    void testCollectMetrics() throws InterruptedException {
        when(metricsRegistry.getAllCounters()).thenReturn(java.util.Map.of("counter1", 10L));
        when(metricsRegistry.getAllGauges()).thenReturn(java.util.Map.of("gauge1", 20L));
        
        metricsCollector.start();
        
        // 等待收集器执行一次
        Thread.sleep(2000);
        
        verify(metricsRegistry, atLeastOnce()).getAllCounters();
        verify(metricsRegistry, atLeastOnce()).getAllGauges();
        
        metricsCollector.stop();
    }
}

