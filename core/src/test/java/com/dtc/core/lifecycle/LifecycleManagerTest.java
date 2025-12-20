package com.dtc.core.lifecycle;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import static org.mockito.Mockito.*;
import org.mockito.MockitoAnnotations;

/**
 * LifecycleManager 测试
 */
class LifecycleManagerTest {

    private LifecycleManager lifecycleManager;

    @Mock
    private LifecycleComponent component1;

    @Mock
    private LifecycleComponent component2;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        lifecycleManager = new LifecycleManager();
    }

    @Test
    void testRegisterComponent() {
        lifecycleManager.registerComponent(component1);
        
        assertFalse(lifecycleManager.isStarted());
    }

    @Test
    void testUnregisterComponent() {
        lifecycleManager.registerComponent(component1);
        lifecycleManager.unregisterComponent(component1);
        
        // 验证组件已移除
        assertFalse(lifecycleManager.isStarted());
    }

    @Test
    void testStartAll() throws Exception {
        lifecycleManager.registerComponent(component1);
        lifecycleManager.registerComponent(component2);
        
        CompletableFuture<Void> future = lifecycleManager.startAll();
        future.get(1, TimeUnit.SECONDS);
        
        assertTrue(lifecycleManager.isStarted());
        verify(component1).start();
        verify(component2).start();
    }

    @Test
    void testStartAllTwice() throws Exception {
        lifecycleManager.registerComponent(component1);
        
        CompletableFuture<Void> future1 = lifecycleManager.startAll();
        future1.get(1, TimeUnit.SECONDS);
        
        CompletableFuture<Void> future2 = lifecycleManager.startAll();
        future2.get(1, TimeUnit.SECONDS);
        
        // 第二次启动应该不会再次调用start
        verify(component1, times(1)).start();
    }

    @Test
    void testStopAll() throws Exception {
        lifecycleManager.registerComponent(component1);
        lifecycleManager.registerComponent(component2);
        
        lifecycleManager.startAll().get(1, TimeUnit.SECONDS);
        
        CompletableFuture<Void> future = lifecycleManager.stopAll();
        future.get(1, TimeUnit.SECONDS);
        
        assertFalse(lifecycleManager.isStarted());
        verify(component1).stop();
        verify(component2).stop();
    }

    @Test
    void testStopAllWhenNotStarted() throws Exception {
        lifecycleManager.registerComponent(component1);
        
        CompletableFuture<Void> future = lifecycleManager.stopAll();
        future.get(1, TimeUnit.SECONDS);
        
        verify(component1, never()).stop();
    }

    @Test
    void testStartAllWithException() throws Exception {
        doThrow(new RuntimeException("Start failed")).when(component1).start();
        
        lifecycleManager.registerComponent(component1);
        
        assertThrows(Exception.class, () -> {
            lifecycleManager.startAll().get(1, TimeUnit.SECONDS);
        });
    }

    @Test
    void testStopAllWithException() throws Exception {
        doThrow(new RuntimeException("Stop failed")).when(component1).stop();
        
        lifecycleManager.registerComponent(component1);
        lifecycleManager.startAll().get(1, TimeUnit.SECONDS);
        
        // 停止时异常不应该阻止其他组件停止
        CompletableFuture<Void> future = lifecycleManager.stopAll();
        future.get(1, TimeUnit.SECONDS);
        
        verify(component1).stop();
    }
}

