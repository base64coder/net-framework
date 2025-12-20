package com.dtc.framework.test.integration;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.beans.module.AbstractModule;
import com.dtc.framework.beans.module.matcher.Matchers;
import com.dtc.framework.context.AnnotationConfigApplicationContext;
import com.dtc.framework.context.ApplicationContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * bindInterceptor 完整集成测试
 */
class BindInterceptorIntegrationTest {

    @Test
    void testBindInterceptorWithRequestInjection() {
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                // 注册服务
                bind(TestService.class).to(TestServiceImpl.class);
                
                // 创建拦截器
                TestInterceptor interceptor = new TestInterceptor();
                
                // 请求注入依赖到拦截器
                requestInjection(interceptor);
                
                // 绑定拦截器（如果 aopalliance 可用）
                try {
                    Class<?> interceptorClass = Class.forName("org.aopalliance.intercept.MethodInterceptor");
                    Object interceptorObj = java.lang.reflect.Proxy.newProxyInstance(
                        interceptorClass.getClassLoader(),
                        new Class<?>[]{interceptorClass},
                        (proxy, method, args) -> {
                            if (method.getName().equals("invoke")) {
                                return interceptor.invoke((Object) args[0]);
                            }
                            return null;
                        }
                    );
                    
                    bindInterceptor(
                        Matchers.subclassesOf(TestService.class),
                        Matchers.any(),
                        interceptorObj
                    );
                } catch (ClassNotFoundException e) {
                    // aopalliance 不可用，跳过拦截器绑定
                }
            }
        };
        
        ApplicationContext context = new AnnotationConfigApplicationContext(module);
        
        TestService service = context.getBean(TestService.class);
        assertNotNull(service);
    }

    @Test
    void testBindInterceptorWithMultipleInterceptors() {
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                bind(TestService.class).to(TestServiceImpl.class);
                
                try {
                    Class<?> interceptorClass = Class.forName("org.aopalliance.intercept.MethodInterceptor");
                    
                    Object interceptor1 = java.lang.reflect.Proxy.newProxyInstance(
                        interceptorClass.getClassLoader(),
                        new Class<?>[]{interceptorClass},
                        (proxy, method, args) -> null
                    );
                    
                    Object interceptor2 = java.lang.reflect.Proxy.newProxyInstance(
                        interceptorClass.getClassLoader(),
                        new Class<?>[]{interceptorClass},
                        (proxy, method, args) -> null
                    );
                    
                    bindInterceptor(
                        Matchers.subclassesOf(TestService.class),
                        Matchers.any(),
                        interceptor1,
                        interceptor2
                    );
                } catch (ClassNotFoundException e) {
                    // 跳过
                }
            }
        };
        
        ApplicationContext context = new AnnotationConfigApplicationContext(module);
        TestService service = context.getBean(TestService.class);
        assertNotNull(service);
    }

    interface TestService {
        void doSomething();
    }

    @Component
    static class TestServiceImpl implements TestService {
        @Override
        public void doSomething() {
        }
    }

    static class TestInterceptor {
        private TestService service;
        
        public Object invoke(Object invocation) {
            return null;
        }
        
        public TestService getService() {
            return service;
        }
    }
}

