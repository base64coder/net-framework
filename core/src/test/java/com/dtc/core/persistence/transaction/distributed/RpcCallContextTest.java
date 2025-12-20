package com.dtc.core.persistence.transaction.distributed;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RpcCallContext 单元测试
 */
@DisplayName("RPC调用上下文测试")
public class RpcCallContextTest {

    @BeforeEach
    void setUp() {
        // 确保每个测试前清理上下文
        RpcCallContext.clear();
    }

    @AfterEach
    void tearDown() {
        // 确保每个测试后清理上下文
        RpcCallContext.clear();
    }

    @Test
    @DisplayName("测试初始状态 - 没有RPC调用")
    void testInitialState() {
        assertFalse(RpcCallContext.hasRpcCall(), "初始状态应该没有RPC调用");
        assertEquals(0, RpcCallContext.getRpcCallCount(), "初始调用次数应该为0");
    }

    @Test
    @DisplayName("测试标记RPC调用")
    void testMarkRpcCall() {
        RpcCallContext.markRpcCall();
        
        assertTrue(RpcCallContext.hasRpcCall(), "标记后应该有RPC调用");
        assertEquals(1, RpcCallContext.getRpcCallCount(), "调用次数应该为1");
    }

    @Test
    @DisplayName("测试多次标记RPC调用")
    void testMultipleRpcCalls() {
        RpcCallContext.markRpcCall();
        RpcCallContext.markRpcCall();
        RpcCallContext.markRpcCall();
        
        assertTrue(RpcCallContext.hasRpcCall(), "应该有RPC调用");
        assertEquals(3, RpcCallContext.getRpcCallCount(), "调用次数应该为3");
    }

    @Test
    @DisplayName("测试清除RPC调用标记")
    void testClear() {
        RpcCallContext.markRpcCall();
        RpcCallContext.markRpcCall();
        
        assertTrue(RpcCallContext.hasRpcCall(), "清除前应该有RPC调用");
        
        RpcCallContext.clear();
        
        assertFalse(RpcCallContext.hasRpcCall(), "清除后应该没有RPC调用");
        assertEquals(0, RpcCallContext.getRpcCallCount(), "清除后调用次数应该为0");
    }

    @Test
    @DisplayName("测试重置计数器")
    void testReset() {
        RpcCallContext.markRpcCall();
        RpcCallContext.markRpcCall();
        
        assertTrue(RpcCallContext.hasRpcCall(), "重置前应该有RPC调用");
        assertEquals(2, RpcCallContext.getRpcCallCount(), "重置前调用次数应该为2");
        
        RpcCallContext.reset();
        
        assertFalse(RpcCallContext.hasRpcCall(), "重置后应该没有RPC调用");
        assertEquals(0, RpcCallContext.getRpcCallCount(), "重置后调用次数应该为0");
    }

    @Test
    @DisplayName("测试重置后可以继续标记")
    void testResetAndMarkAgain() {
        RpcCallContext.markRpcCall();
        RpcCallContext.reset();
        RpcCallContext.markRpcCall();
        
        assertTrue(RpcCallContext.hasRpcCall(), "重置后标记应该有RPC调用");
        assertEquals(1, RpcCallContext.getRpcCallCount(), "重置后标记调用次数应该为1");
    }

    @Test
    @DisplayName("测试线程隔离 - 不同线程的上下文独立")
    void testThreadIsolation() throws InterruptedException {
        RpcCallContext.markRpcCall();
        RpcCallContext.markRpcCall();
        
        Thread otherThread = new Thread(() -> {
            assertFalse(RpcCallContext.hasRpcCall(), "其他线程应该没有RPC调用");
            assertEquals(0, RpcCallContext.getRpcCallCount(), "其他线程调用次数应该为0");
            
            RpcCallContext.markRpcCall();
            assertTrue(RpcCallContext.hasRpcCall(), "其他线程标记后应该有RPC调用");
            assertEquals(1, RpcCallContext.getRpcCallCount(), "其他线程调用次数应该为1");
        });
        
        otherThread.start();
        otherThread.join();
        
        // 主线程的上下文应该不受影响
        assertTrue(RpcCallContext.hasRpcCall(), "主线程应该仍然有RPC调用");
        assertEquals(2, RpcCallContext.getRpcCallCount(), "主线程调用次数应该仍为2");
    }
}
