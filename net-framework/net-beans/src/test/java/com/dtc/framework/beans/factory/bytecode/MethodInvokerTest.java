package com.dtc.framework.beans.factory.bytecode;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MethodInvoker 测试
 */
class MethodInvokerTest {

    @Test
    void testGetMethodInvoker() throws Throwable {
        Method method = TestBean.class.getMethod("getName");
        MethodInvoker invoker = ReflectionUtils.getMethodInvoker(method);
        
        assertNotNull(invoker);
        
        TestBean bean = new TestBean("test", 123);
        String result = (String) invoker.invoke(bean, new Object[0]);
        assertEquals("test", result);
    }

    @Test
    void testMethodInvokerWithArgs() throws Throwable {
        Method method = TestBean.class.getMethod("setName", String.class);
        MethodInvoker invoker = ReflectionUtils.getMethodInvoker(method);
        
        TestBean bean = new TestBean("old", 123);
        invoker.invoke(bean, new Object[]{"new"});
        
        assertEquals("new", bean.getName());
    }

    @Test
    void testMethodInvokerWithMultipleArgs() throws Throwable {
        Method method = TestBean.class.getMethod("setValues", String.class, int.class);
        MethodInvoker invoker = ReflectionUtils.getMethodInvoker(method);
        
        TestBean bean = new TestBean("old", 0);
        invoker.invoke(bean, new Object[]{"new", 456});
        
        assertEquals("new", bean.getName());
        assertEquals(456, bean.getAge());
    }

    @Test
    void testMethodInvokerCache() throws Exception {
        Method method = TestBean.class.getMethod("getName");
        
        MethodInvoker invoker1 = ReflectionUtils.getMethodInvoker(method);
        MethodInvoker invoker2 = ReflectionUtils.getMethodInvoker(method);
        
        // 应该返回缓存的同一个实例
        assertSame(invoker1, invoker2);
    }

    @Test
    void testMethodInvokerVoidReturn() throws Throwable {
        Method method = TestBean.class.getMethod("doSomething");
        MethodInvoker invoker = ReflectionUtils.getMethodInvoker(method);
        
        TestBean bean = new TestBean("test", 123);
        Object result = invoker.invoke(bean, new Object[0]);
        
        assertNull(result); // void 方法返回 null
        assertTrue(bean.isDone());
    }

    @Test
    void testMethodInvokerException() throws Throwable {
        Method method = TestBean.class.getMethod("throwException");
        MethodInvoker invoker = ReflectionUtils.getMethodInvoker(method);
        
        TestBean bean = new TestBean("test", 123);
        
        assertThrows(RuntimeException.class, () -> {
            try {
                invoker.invoke(bean, new Object[0]);
            } catch (java.lang.reflect.InvocationTargetException e) {
                // 解包 InvocationTargetException
                Throwable cause = e.getCause();
                if (cause instanceof RuntimeException) {
                    throw (RuntimeException) cause;
                }
                throw e;
            } catch (Throwable e) {
                if (e instanceof RuntimeException) {
                    throw (RuntimeException) e;
                }
                throw new RuntimeException(e);
            }
        });
    }

    // 测试用的 Bean 类
    static class TestBean {
        private String name;
        private int age;
        private boolean done = false;
        
        public TestBean(String name, int age) {
            this.name = name;
            this.age = age;
        }
        
        public String getName() {
            return name;
        }
        
        public void setName(String name) {
            this.name = name;
        }
        
        public int getAge() {
            return age;
        }
        
        public void setAge(int age) {
            this.age = age;
        }
        
        public void setValues(String name, int age) {
            this.name = name;
            this.age = age;
        }
        
        public void doSomething() {
            this.done = true;
        }
        
        public boolean isDone() {
            return done;
        }
        
        public void throwException() {
            throw new RuntimeException("Test exception");
        }
    }
}

