package com.dtc.framework.beans.module;

import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.annotation.Value;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import com.dtc.framework.beans.module.support.DefaultBinder;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * requestInjection() 完整测试
 */
class RequestInjectionTest {

    private DefaultListableBeanFactory beanFactory;
    private DefaultBinder binder;

    @BeforeEach
    void setUp() {
        beanFactory = new DefaultListableBeanFactory();
        binder = new DefaultBinder(beanFactory);
    }

    @Test
    void testRequestInjectionWithDependency() {
        // 注册依赖
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                bind(TestService.class).to(TestServiceImpl.class);
            }
        };
        binder.install(module);
        
        // 创建需要注入的对象
        TestInterceptor interceptor = new TestInterceptor();
        
        // 请求注入
        binder.requestInjection(interceptor);
        
        // 处理待注入对象
        binder.processPendingInjections();
        
        // 验证依赖已注入
        assertNotNull(interceptor.getService(), "Service should be injected");
        assertTrue(interceptor.getService() instanceof TestServiceImpl);
    }

    @Test
    void testRequestInjectionWithValue() {
        // 注册值解析器
        beanFactory.addEmbeddedValueResolver(key -> {
            if ("app.timeout".equals(key)) {
                return "30";
            }
            return null;
        });
        
        // 创建需要注入的对象
        TestInterceptor interceptor = new TestInterceptor();
        
        // 请求注入
        binder.requestInjection(interceptor);
        
        // 处理待注入对象
        binder.processPendingInjections();
        
        // 验证 @Value 已注入
        assertEquals(30, interceptor.getTimeout(), "Timeout should be injected from @Value");
    }

    @Test
    void testRequestInjectionMultipleObjects() {
        // 注册依赖
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                bind(TestService.class).to(TestServiceImpl.class);
            }
        };
        binder.install(module);
        
        // 创建多个需要注入的对象
        TestInterceptor interceptor1 = new TestInterceptor();
        TestInterceptor interceptor2 = new TestInterceptor();
        
        // 请求注入
        binder.requestInjection(interceptor1);
        binder.requestInjection(interceptor2);
        
        // 处理待注入对象
        binder.processPendingInjections();
        
        // 验证所有对象都已注入
        assertNotNull(interceptor1.getService());
        assertNotNull(interceptor2.getService());
        // 注意：由于 TestService 是单例，两个拦截器应该注入同一个实例
        assertSame(interceptor1.getService(), interceptor2.getService(), "Both interceptors should get the same singleton service instance");
    }

    @Test
    void testRequestInjectionImmediate() {
        // 先注册依赖
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                bind(TestService.class).to(TestServiceImpl.class);
            }
        };
        binder.install(module);
        
        // 创建需要注入的对象
        TestInterceptor interceptor = new TestInterceptor();
        
        // 请求注入（此时 BeanFactory 已准备好，应该立即注入）
        binder.requestInjection(interceptor);
        
        // 验证已立即注入
        assertNotNull(interceptor.getService(), "Service should be injected immediately");
    }

    @Test
    void testRequestInjectionWithProvider() {
        // 注册 Provider
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                bind(TestService.class).toProvider(() -> new TestServiceImpl());
            }
        };
        binder.install(module);
        
        // 创建需要注入的对象
        TestInterceptor interceptor = new TestInterceptor();
        
        // 请求注入
        binder.requestInjection(interceptor);
        binder.processPendingInjections();
        
        // 验证依赖已注入
        assertNotNull(interceptor.getService());
    }

    // 测试用的类
    public interface TestService {
        void doSomething();
    }

    public static class TestServiceImpl implements TestService {
        public TestServiceImpl() {
        }
        
        @Override
        public void doSomething() {
        }
    }

    public static class TestInterceptor {
        @Inject
        private TestService service;
        
        @Value("${app.timeout:30}")
        private int timeout = 30;
        
        public TestService getService() {
            return service;
        }
        
        public int getTimeout() {
            return timeout;
        }
    }
}

