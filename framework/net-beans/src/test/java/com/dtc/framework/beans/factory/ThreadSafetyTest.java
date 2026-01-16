package com.dtc.framework.beans.factory;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 线程安全性测试
 */
class ThreadSafetyTest {

    private DefaultListableBeanFactory beanFactory;

    @BeforeEach
    void setUp() {
        beanFactory = new DefaultListableBeanFactory();
    }

    @Test
    void testConcurrentSingletonAccess() throws InterruptedException {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(SimpleBean.class);
        bd.setScope("singleton");
        beanFactory.registerBeanDefinition("simpleBean", bd);
        
        final int threadCount = 20;
        final int iterationsPerThread = 10;  // 减少迭代次数，避免列表过大
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        List<SimpleBean> instances = Collections.synchronizedList(new ArrayList<>());
        
        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    for (int j = 0; j < iterationsPerThread; j++) {
                        try {
                            SimpleBean bean = beanFactory.getBean("simpleBean", SimpleBean.class);
                            instances.add(bean);
                        } catch (Exception e) {
                            System.err.println("Error getting bean: " + e.getMessage());
                            e.printStackTrace();
                            throw e;
                        }
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        
        assertTrue(latch.await(10, TimeUnit.SECONDS), "All threads should complete within 10 seconds");
        executor.shutdown();
        
        // 验证所有实例都是同一个（单例）
        assertTrue(instances.size() > 0, "Should have at least one instance");
        SimpleBean firstInstance = instances.get(0);
        assertNotNull(firstInstance);
        for (SimpleBean instance : instances) {
            assertSame(firstInstance, instance, "All instances should be the same singleton");
        }
    }

    @Test
    void testConcurrentBeanRegistration() throws InterruptedException {
        final int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        
        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    BeanDefinition bd = new BeanDefinition();
                    bd.setBeanClass(SimpleBean.class);
                    bd.setScope("singleton");
                    beanFactory.registerBeanDefinition("bean" + index, bd);
                    successCount.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }
        
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        executor.shutdown();
        
        // 验证所有 Bean 都已注册
        assertEquals(threadCount, successCount.get());
        for (int i = 0; i < threadCount; i++) {
            assertTrue(beanFactory.containsBean("bean" + i));
        }
    }

    @Test
    void testConcurrentCircularDependency() throws InterruptedException {
        // 注册循环依赖的 Bean
        BeanDefinition bdA = new BeanDefinition();
        bdA.setBeanClass(ServiceA.class);
        bdA.setScope("singleton");
        beanFactory.registerBeanDefinition("serviceA", bdA);
        
        BeanDefinition bdB = new BeanDefinition();
        bdB.setBeanClass(ServiceB.class);
        bdB.setScope("singleton");
        beanFactory.registerBeanDefinition("serviceB", bdB);
        
        final int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        
        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    ServiceA a = beanFactory.getBean("serviceA", ServiceA.class);
                    ServiceB b = beanFactory.getBean("serviceB", ServiceB.class);
                    assertNotNull(a);
                    assertNotNull(b);
                    assertSame(a.getB(), b);
                    assertSame(b.getA(), a);
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    latch.countDown();
                }
            });
        }
        
        assertTrue(latch.await(10, TimeUnit.SECONDS));
        executor.shutdown();
        
        assertEquals(threadCount, successCount.get(), "All threads should successfully resolve circular dependency");
    }

    @Component
    static class SimpleBean {
        private final long id = System.nanoTime();
        
        public long getId() {
            return id;
        }
    }

    @Component
    static class ServiceA {
        @Inject
        private ServiceB b;
        
        public ServiceB getB() {
            return b;
        }
    }

    @Component
    static class ServiceB {
        @Inject
        private ServiceA a;
        
        public ServiceA getA() {
            return a;
        }
    }
}

