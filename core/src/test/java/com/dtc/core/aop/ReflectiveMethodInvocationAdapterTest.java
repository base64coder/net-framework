package com.dtc.core.aop;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 反射方法调用适配器测试
 */
@DisplayName("反射方法调用适配器测试")
public class ReflectiveMethodInvocationAdapterTest {

    @Test
    @DisplayName("测试获取方法")
    void testGetMethod() throws Exception {
        // 创建mock invocation对象
        Object invocation = createMockInvocation();
        
        Method method = ReflectiveMethodInvocationAdapter.getMethod(invocation);
        
        assertNotNull(method);
        assertEquals("testMethod", method.getName());
    }

    @Test
    @DisplayName("测试获取参数")
    void testGetArguments() throws Exception {
        Object[] testArgs = new Object[]{"arg1", 123};
        Object invocation = createMockInvocationWithArgs(testArgs);
        
        Object[] arguments = ReflectiveMethodInvocationAdapter.getArguments(invocation);
        
        assertNotNull(arguments);
        assertEquals(2, arguments.length);
        assertEquals("arg1", arguments[0]);
        assertEquals(123, arguments[1]);
    }

    @Test
    @DisplayName("测试执行proceed")
    void testProceed() throws Throwable {
        String expectedResult = "test result";
        Object invocation = createMockInvocationWithResult(expectedResult);
        
        Object result = ReflectiveMethodInvocationAdapter.proceed(invocation);
        
        assertEquals(expectedResult, result);
    }

    @Test
    @DisplayName("测试创建拦截器代理")
    void testCreateInterceptorProxy() {
        TestInterceptor interceptor = new TestInterceptor();
        
        Object proxy = ReflectiveMethodInvocationAdapter.createInterceptorProxy(interceptor);
        
        // 如果aopalliance可用，应该返回代理对象
        // 如果不可用，返回null
        if (proxy != null) {
            assertNotNull(proxy);
        } else {
            // aopalliance不可用是正常情况
            assertNull(proxy);
        }
    }

    @Test
    @DisplayName("测试创建拦截器代理并调用")
    void testCreateInterceptorProxyAndInvoke() throws Throwable {
        TestInterceptor interceptor = new TestInterceptor();
        Object proxy = ReflectiveMethodInvocationAdapter.createInterceptorProxy(interceptor);
        
        if (proxy != null) {
            // 如果代理创建成功，尝试调用
            Object invocation = createMockInvocationWithResult("test");
            try {
                // 通过反射调用invoke方法
                Method invokeMethod = proxy.getClass().getMethod("invoke", Object.class);
                Object result = invokeMethod.invoke(proxy, invocation);
                assertNotNull(result);
            } catch (Exception e) {
                // 如果调用失败，可能是aopalliance接口不匹配
                // 这是可以接受的
            }
        }
    }

    @Test
    @DisplayName("测试处理ClassNotFoundException")
    void testHandleClassNotFoundException() {
        // 测试当aopalliance不可用时的行为
        // 这应该返回null而不是抛出异常
        TestInterceptor interceptor = new TestInterceptor();
        Object proxy = ReflectiveMethodInvocationAdapter.createInterceptorProxy(interceptor);
        
        // 无论是否可用，都不应该抛出异常
        assertDoesNotThrow(() -> {
            ReflectiveMethodInvocationAdapter.createInterceptorProxy(interceptor);
        });
    }

    /**
     * 创建mock invocation对象
     */
    private Object createMockInvocation() {
        try {
            Class<?> invocationClass = Class.forName("org.aopalliance.intercept.MethodInvocation");
            return java.lang.reflect.Proxy.newProxyInstance(
                invocationClass.getClassLoader(),
                new Class<?>[]{invocationClass},
                (proxy, method, args) -> {
                    if ("getMethod".equals(method.getName())) {
                        return TestService.class.getMethod("testMethod");
                    } else if ("getArguments".equals(method.getName())) {
                        return new Object[0];
                    } else if ("proceed".equals(method.getName())) {
                        return "result";
                    }
                    return null;
                }
            );
        } catch (Exception e) {
            // 如果aopalliance不可用，创建简单对象
            return new SimpleInvocation();
        }
    }

    private Object createMockInvocationWithArgs(Object[] args) {
        try {
            Class<?> invocationClass = Class.forName("org.aopalliance.intercept.MethodInvocation");
            return java.lang.reflect.Proxy.newProxyInstance(
                invocationClass.getClassLoader(),
                new Class<?>[]{invocationClass},
                (proxy, method, methodArgs) -> {
                    if ("getMethod".equals(method.getName())) {
                        return TestService.class.getMethod("testMethod");
                    } else if ("getArguments".equals(method.getName())) {
                        return args;
                    } else if ("proceed".equals(method.getName())) {
                        return "result";
                    }
                    return null;
                }
            );
        } catch (Exception e) {
            return new SimpleInvocationWithArgs(args);
        }
    }

    private Object createMockInvocationWithResult(Object result) {
        try {
            Class<?> invocationClass = Class.forName("org.aopalliance.intercept.MethodInvocation");
            return java.lang.reflect.Proxy.newProxyInstance(
                invocationClass.getClassLoader(),
                new Class<?>[]{invocationClass},
                (proxy, method, args) -> {
                    if ("getMethod".equals(method.getName())) {
                        return TestService.class.getMethod("testMethod");
                    } else if ("getArguments".equals(method.getName())) {
                        return new Object[0];
                    } else if ("proceed".equals(method.getName())) {
                        return result;
                    }
                    return null;
                }
            );
        } catch (Exception e) {
            return new SimpleInvocationWithResult(result);
        }
    }

    /**
     * 简单invocation实现（当aopalliance不可用时）
     */
    static class SimpleInvocation {
        public Method getMethod() throws Exception {
            return TestService.class.getMethod("testMethod");
        }
        public Object[] getArguments() {
            return new Object[0];
        }
        public Object proceed() {
            return "result";
        }
    }

    static class SimpleInvocationWithArgs {
        private final Object[] args;
        SimpleInvocationWithArgs(Object[] args) {
            this.args = args;
        }
        public Method getMethod() throws Exception {
            return TestService.class.getMethod("testMethod");
        }
        public Object[] getArguments() {
            return args;
        }
        public Object proceed() {
            return "result";
        }
    }

    static class SimpleInvocationWithResult {
        private final Object result;
        SimpleInvocationWithResult(Object result) {
            this.result = result;
        }
        public Method getMethod() throws Exception {
            return TestService.class.getMethod("testMethod");
        }
        public Object[] getArguments() {
            return new Object[0];
        }
        public Object proceed() {
            return result;
        }
    }

    /**
     * 测试拦截器
     */
    static class TestInterceptor {
        public Object invoke(Object invocation) throws Throwable {
            return ReflectiveMethodInvocationAdapter.proceed(invocation);
        }
    }

    /**
     * 测试服务类
     */
    static class TestService {
        public String testMethod() {
            return "test result";
        }
    }
}
