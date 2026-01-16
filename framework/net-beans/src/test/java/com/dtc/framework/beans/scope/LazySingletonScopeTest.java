package com.dtc.framework.beans.scope;

import com.dtc.framework.beans.annotation.LazySingleton;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import jakarta.inject.Provider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LazySingletonScope 测试
 */
class LazySingletonScopeTest {

    private DefaultListableBeanFactory beanFactory;
    private LazySingletonScope scope;

    @BeforeEach
    void setUp() {
        beanFactory = new DefaultListableBeanFactory();
        scope = new LazySingletonScope();
    }

    @Test
    void testLazySingletonScope() {
        // 创建 unscoped Provider
        Provider<TestBean> unscopedProvider = () -> new TestBean();
        
        // 使用 Scope 包装
        Provider<TestBean> scopedProvider = scope.scope("testBean", unscopedProvider);
        
        // 第一次调用应该创建新实例
        TestBean instance1 = scopedProvider.get();
        assertNotNull(instance1);
        
        // 第二次调用应该返回同一个实例（延迟单例）
        TestBean instance2 = scopedProvider.get();
        assertSame(instance1, instance2);
    }

    @Test
    void testLazySingletonScopeWithDifferentBeanNames() {
        Provider<TestBean> unscopedProvider = () -> new TestBean();
        
        Provider<TestBean> provider1 = scope.scope("bean1", unscopedProvider);
        Provider<TestBean> provider2 = scope.scope("bean2", unscopedProvider);
        
        TestBean instance1 = provider1.get();
        TestBean instance2 = provider2.get();
        
        // 不同 bean 名称应该返回不同实例
        assertNotSame(instance1, instance2);
        
        // 但同一个 bean 名称应该返回相同实例
        TestBean instance1Again = provider1.get();
        assertSame(instance1, instance1Again);
    }

    @Test
    void testLazySingletonScopeThreadSafety() throws InterruptedException {
        Provider<TestBean> unscopedProvider = () -> new TestBean();
        Provider<TestBean> scopedProvider = scope.scope("testBean", unscopedProvider);
        
        final TestBean[] instances = new TestBean[10];
        Thread[] threads = new Thread[10];
        
        // 创建 10 个线程并发获取实例
        for (int i = 0; i < 10; i++) {
            final int index = i;
            threads[i] = new Thread(() -> {
                instances[index] = scopedProvider.get();
            });
        }
        
        // 启动所有线程
        for (Thread thread : threads) {
            thread.start();
        }
        
        // 等待所有线程完成
        for (Thread thread : threads) {
            thread.join();
        }
        
        // 验证所有实例都是同一个（线程安全）
        TestBean firstInstance = instances[0];
        assertNotNull(firstInstance);
        for (int i = 1; i < 10; i++) {
            assertSame(firstInstance, instances[i], "Instance " + i + " should be the same as instance 0");
        }
    }

    @Test
    void testLazySingletonScopeToString() {
        assertEquals("LazySingleton", scope.toString());
    }

    static class TestBean {
        private final long id = System.nanoTime();
        
        public long getId() {
            return id;
        }
    }
}

