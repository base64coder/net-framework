package com.dtc.core.persistence.transaction.distributed;

import java.lang.reflect.Method;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.anyString;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.MockitoAnnotations;

import com.dtc.annotations.transaction.DistributedTransactional;
import com.dtc.core.persistence.transaction.SmartTransactionInterceptor;

/**
 * 分布式事务与 RPC 集成测试
 */
@DisplayName("分布式事务RPC集成测试")
public class DistributedTransactionRpcIntegrationTest {

    @Mock
    private com.dtc.core.persistence.transaction.distributed.GlobalTransactionManager mockGlobalTransactionManager;

    private com.dtc.framework.aop.MethodInvocation mockInvocation; // 使用框架的 MethodInvocation 接口

    @Mock
    private com.dtc.core.persistence.DataSourceProvider mockDataSourceProvider;

    private SmartTransactionInterceptor interceptor;
    private AutoCloseable mocks;

    @BeforeEach
    void setUp() throws Exception {
        mocks = MockitoAnnotations.openMocks(this);
        
        // 创建拦截器实例（使用反射设置私有字段）
        interceptor = new SmartTransactionInterceptor();
        
        // 使用反射注入依赖
        java.lang.reflect.Field dataSourceField = SmartTransactionInterceptor.class.getDeclaredField("dataSourceProvider");
        dataSourceField.setAccessible(true);
        dataSourceField.set(interceptor, mockDataSourceProvider);
        
        java.lang.reflect.Field gtmField = SmartTransactionInterceptor.class.getDeclaredField("globalTransactionManager");
        gtmField.setAccessible(true);
        gtmField.set(interceptor, mockGlobalTransactionManager);
        
        // 清理上下文
        TransactionContext.clear();
        RpcCallContext.clear();
    }

    @AfterEach
    void tearDown() throws Exception {
        TransactionContext.clear();
        RpcCallContext.clear();
        if (mocks != null) {
            mocks.close();
        }
    }

    @Test
    @DisplayName("测试分布式事务中无RPC调用时降级为本地事务")
    void testDistributedTransactionWithoutRpcCall() throws Throwable {
        // 准备
        String xid = "test-xid-001";
        when(mockGlobalTransactionManager.begin()).thenReturn(xid);
        
        TestService testService = new TestService();
        Method method = TestService.class.getMethod("localOperation");
        
        // 创建mock invocation对象，使用反射适配器访问
        mockInvocation = createMockInvocation(method, testService, () -> testService.localOperation());
        
        // 执行（进行类型转换）
        Object result = interceptor.invoke((com.dtc.framework.aop.MethodInvocation) mockInvocation);
        
        // 验证
        assertNotNull(result);
        // 因为没有RPC调用，应该回滚全局事务（降级为本地事务）
        verify(mockGlobalTransactionManager, times(1)).begin();
        verify(mockGlobalTransactionManager, times(1)).rollback(xid);
        verify(mockGlobalTransactionManager, never()).commit(anyString());
        
        // 验证上下文已清理
        assertNull(TransactionContext.getXID());
        assertFalse(RpcCallContext.hasRpcCall());
    }

    @Test
    @DisplayName("测试分布式事务中有RPC调用时提交全局事务")
    void testDistributedTransactionWithRpcCall() throws Throwable {
        // 准备
        String xid = "test-xid-002";
        when(mockGlobalTransactionManager.begin()).thenReturn(xid);
        
        TestService testService = new TestService();
        Method method = TestService.class.getMethod("operationWithRpc");
        
        // 创建mock invocation对象
        mockInvocation = createMockInvocation(method, testService, () -> {
            RpcCallContext.markRpcCall(); // 模拟RPC调用标记
            return testService.operationWithRpc();
        });
        
        // 执行
        Object result = interceptor.invoke(mockInvocation);
        
        // 验证
        assertNotNull(result);
        // 因为有RPC调用，应该提交全局事务
        verify(mockGlobalTransactionManager, times(1)).begin();
        verify(mockGlobalTransactionManager, times(1)).commit(xid);
        verify(mockGlobalTransactionManager, never()).rollback(anyString());
        
        // 验证上下文已清理
        assertNull(TransactionContext.getXID());
        assertFalse(RpcCallContext.hasRpcCall());
    }

    @Test
    @DisplayName("测试RPC调用标记和计数")
    void testRpcCallMarking() {
        // 初始状态
        assertFalse(RpcCallContext.hasRpcCall());
        assertEquals(0, RpcCallContext.getRpcCallCount());
        
        // 标记RPC调用
        RpcCallContext.markRpcCall();
        assertTrue(RpcCallContext.hasRpcCall());
        assertEquals(1, RpcCallContext.getRpcCallCount());
        
        // 再次标记
        RpcCallContext.markRpcCall();
        RpcCallContext.markRpcCall();
        assertTrue(RpcCallContext.hasRpcCall());
        assertEquals(3, RpcCallContext.getRpcCallCount());
        
        // 重置
        RpcCallContext.reset();
        assertFalse(RpcCallContext.hasRpcCall());
        assertEquals(0, RpcCallContext.getRpcCallCount());
    }

    @Test
    @DisplayName("测试事务XID传播到RPC调用")
    void testTransactionXidPropagation() {
        // 设置事务XID
        String xid = "test-xid-003";
        TransactionContext.setXID(xid);
        
        // 验证XID已设置
        assertEquals(xid, TransactionContext.getXID());
        
        // 模拟RPC调用时获取XID（实际在RpcReferenceBeanPostProcessor中）
        String propagatedXid = TransactionContext.getXID();
        assertNotNull(propagatedXid);
        assertEquals(xid, propagatedXid);
        
        // 清理
        TransactionContext.clear();
        assertNull(TransactionContext.getXID());
    }

    @Test
    @DisplayName("测试多个RPC调用的计数")
    void testMultipleRpcCallsCount() {
        RpcCallContext.reset();
        
        // 模拟多个RPC调用
        for (int i = 0; i < 5; i++) {
            RpcCallContext.markRpcCall();
        }
        
        assertTrue(RpcCallContext.hasRpcCall());
        assertEquals(5, RpcCallContext.getRpcCallCount());
    }

    @Test
    @DisplayName("测试异常情况下上下文清理")
    void testContextCleanupOnException() throws Throwable {
        // 准备
        String xid = "test-xid-004";
        when(mockGlobalTransactionManager.begin()).thenReturn(xid);
        
        TestService testService = new TestService();
        Method method = TestService.class.getMethod("operationWithException");
        
        // 创建mock invocation对象
        mockInvocation = createMockInvocation(method, testService, () -> {
            RpcCallContext.markRpcCall();
            throw new RuntimeException("Test exception");
        });
        
        // 执行并验证异常
        assertThrows(RuntimeException.class, () -> {
            interceptor.invoke(mockInvocation);
        });
        
        // 验证上下文已清理（即使在异常情况下）
        assertNull(TransactionContext.getXID());
        assertFalse(RpcCallContext.hasRpcCall());
    }

    /**
     * 创建mock invocation对象
     */
    private com.dtc.framework.aop.MethodInvocation createMockInvocation(Method method, Object target, java.util.function.Supplier<Object> proceedSupplier) {
        // 使用 com.dtc.framework.aop.MethodInvocation 接口
        return (com.dtc.framework.aop.MethodInvocation) java.lang.reflect.Proxy.newProxyInstance(
            com.dtc.framework.aop.MethodInvocation.class.getClassLoader(),
            new Class<?>[]{com.dtc.framework.aop.MethodInvocation.class},
            (proxy, m, args) -> {
                if ("getMethod".equals(m.getName())) {
                    return method;
                } else if ("getThis".equals(m.getName())) {
                    return target;
                } else if ("getArguments".equals(m.getName())) {
                    return new Object[0];
                } else if ("proceed".equals(m.getName())) {
                    try {
                        return proceedSupplier.get();
                    } catch (RuntimeException e) {
                        throw e;
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }
                return null;
            }
        );
    }
    

    /**
     * 测试服务类
     */
    @DistributedTransactional
    public static class TestService {
        public String localOperation() {
            return "local result";
        }
        
        public String operationWithRpc() {
            return "rpc result";
        }
        
        public String operationWithException() {
            throw new RuntimeException("Test exception");
        }
    }
}
