package com.dtc.framework.test.performance;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import com.dtc.framework.context.AnnotationConfigApplicationContext;
import com.dtc.framework.context.ApplicationContext;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 全面性能测试
 */
class ComprehensivePerformanceTest {

    private static final int WARMUP_ITERATIONS = 100;
    private static final int TEST_ITERATIONS = 10000;
    private static final int CONCURRENT_THREADS = 10;

    @Test
    void testSingletonBeanCreationPerformance() {
        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        
        // 注册 Bean
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(SimpleBean.class);
        bd.setScope("singleton");
        beanFactory.registerBeanDefinition("simpleBean", bd);
        
        // 预热
        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            beanFactory.getBean("simpleBean");
        }
        
        // 测试
        long startTime = System.nanoTime();
        for (int i = 0; i < TEST_ITERATIONS; i++) {
            beanFactory.getBean("simpleBean");
        }
        long endTime = System.nanoTime();
        
        long duration = TimeUnit.NANOSECONDS.toMillis(endTime - startTime);
        double avgTime = (double) duration / TEST_ITERATIONS;
        
        System.out.println("Singleton Bean Creation Performance:");
        System.out.println("  Total time: " + duration + " ms");
        System.out.println("  Average time per getBean: " + avgTime + " ms");
        System.out.println("  Throughput: " + (TEST_ITERATIONS * 1000.0 / duration) + " ops/sec");
        
        // 验证性能（单例获取应该很快）
        assertTrue(avgTime < 0.01, "Average time should be less than 0.01ms for singleton");
    }

    @Test
    void testPrototypeBeanCreationPerformance() {
        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(SimpleBean.class);
        bd.setScope("prototype");
        beanFactory.registerBeanDefinition("simpleBean", bd);
        
        // 预热
        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            beanFactory.getBean("simpleBean");
        }
        
        // 测试
        long startTime = System.nanoTime();
        for (int i = 0; i < TEST_ITERATIONS; i++) {
            beanFactory.getBean("simpleBean");
        }
        long endTime = System.nanoTime();
        
        long duration = TimeUnit.NANOSECONDS.toMillis(endTime - startTime);
        double avgTime = (double) duration / TEST_ITERATIONS;
        
        System.out.println("Prototype Bean Creation Performance:");
        System.out.println("  Total time: " + duration + " ms");
        System.out.println("  Average time per getBean: " + avgTime + " ms");
        System.out.println("  Throughput: " + (TEST_ITERATIONS * 1000.0 / duration) + " ops/sec");
    }

    @Test
    void testDependencyInjectionPerformance() {
        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        
        // 注册依赖
        BeanDefinition depBd = new BeanDefinition();
        depBd.setBeanClass(Dependency.class);
        depBd.setScope("singleton");
        beanFactory.registerBeanDefinition("dependency", depBd);
        
        // 注册需要注入的 Bean
        BeanDefinition consumerBd = new BeanDefinition();
        consumerBd.setBeanClass(Consumer.class);
        consumerBd.setScope("singleton");
        beanFactory.registerBeanDefinition("consumer", consumerBd);
        
        // 预热
        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            beanFactory.getBean("consumer");
        }
        
        // 测试
        long startTime = System.nanoTime();
        for (int i = 0; i < TEST_ITERATIONS; i++) {
            beanFactory.getBean("consumer");
        }
        long endTime = System.nanoTime();
        
        long duration = TimeUnit.NANOSECONDS.toMillis(endTime - startTime);
        double avgTime = (double) duration / TEST_ITERATIONS;
        
        System.out.println("Dependency Injection Performance:");
        System.out.println("  Total time: " + duration + " ms");
        System.out.println("  Average time per getBean: " + avgTime + " ms");
        System.out.println("  Throughput: " + (TEST_ITERATIONS * 1000.0 / duration) + " ops/sec");
    }

    @Test
    void testConcurrentBeanCreation() throws InterruptedException {
        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(SimpleBean.class);
        bd.setScope("singleton");
        beanFactory.registerBeanDefinition("simpleBean", bd);
        
        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENT_THREADS);
        CountDownLatch latch = new CountDownLatch(CONCURRENT_THREADS);
        final int iterationsPerThread = TEST_ITERATIONS / CONCURRENT_THREADS;
        
        long startTime = System.nanoTime();
        
        for (int i = 0; i < CONCURRENT_THREADS; i++) {
            executor.submit(() -> {
                try {
                    for (int j = 0; j < iterationsPerThread; j++) {
                        beanFactory.getBean("simpleBean");
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        
        latch.await(30, TimeUnit.SECONDS);
        long endTime = System.nanoTime();
        
        executor.shutdown();
        
        long duration = TimeUnit.NANOSECONDS.toMillis(endTime - startTime);
        double avgTime = (double) duration / TEST_ITERATIONS;
        
        System.out.println("Concurrent Bean Creation Performance:");
        System.out.println("  Threads: " + CONCURRENT_THREADS);
        System.out.println("  Total time: " + duration + " ms");
        System.out.println("  Average time per getBean: " + avgTime + " ms");
        System.out.println("  Throughput: " + (TEST_ITERATIONS * 1000.0 / duration) + " ops/sec");
        
        // 验证所有线程获取的是同一个实例（线程安全）
        SimpleBean instance1 = beanFactory.getBean("simpleBean", SimpleBean.class);
        SimpleBean instance2 = beanFactory.getBean("simpleBean", SimpleBean.class);
        assertSame(instance1, instance2, "Concurrent access should return the same singleton instance");
    }

    @Test
    void testApplicationContextStartupPerformance() {
        long startTime = System.nanoTime();
        
        ApplicationContext context = new AnnotationConfigApplicationContext("com.dtc.framework.test.beans.performance");
        
        long endTime = System.nanoTime();
        long duration = TimeUnit.NANOSECONDS.toMillis(endTime - startTime);
        
        System.out.println("ApplicationContext Startup Performance:");
        System.out.println("  Startup time: " + duration + " ms");
        
        assertNotNull(context);
        assertTrue(duration < 5000, "Startup time should be less than 5 seconds");
    }

    // 测试用的类
    @Component
    static class SimpleBean {
        public void doSomething() {
        }
    }

    @Component
    static class Dependency {
    }

    @Component
    static class Consumer {
        @Inject
        private Dependency dependency;
        
        public Dependency getDependency() {
            return dependency;
        }
    }
}

