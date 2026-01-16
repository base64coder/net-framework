package com.dtc.framework.beans.factory.bytecode;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ReflectionUtils 测试
 */
class ReflectionUtilsTest {

    @Test
    void testNewInstance() {
        TestBean bean = ReflectionUtils.newInstance(TestBean.class);
        assertNotNull(bean);
    }

    @Test
    void testNewInstanceWithConstructor() throws Exception {
        Constructor<TestBean> constructor = TestBean.class.getConstructor(String.class, int.class);
        TestBean bean = ReflectionUtils.newInstance(constructor, "test", 123);
        
        assertNotNull(bean);
        assertEquals("test", bean.getName());
        assertEquals(123, bean.getAge());
    }

    @Test
    void testGetField() throws Exception {
        TestBean bean = new TestBean("test", 123);
        Field nameField = TestBean.class.getDeclaredField("name");
        
        String value = (String) ReflectionUtils.getField(bean, nameField);
        assertEquals("test", value);
    }

    @Test
    void testSetField() throws Exception {
        TestBean bean = new TestBean("old", 0);
        Field nameField = TestBean.class.getDeclaredField("name");
        
        ReflectionUtils.setField(bean, nameField, "new");
        assertEquals("new", bean.getName());
    }

    @Test
    void testInvokeMethod() throws Throwable {
        TestBean bean = new TestBean("test", 123);
        Method getNameMethod = TestBean.class.getMethod("getName");
        
        String result = (String) ReflectionUtils.invokeMethod(bean, getNameMethod);
        assertEquals("test", result);
    }

    @Test
    void testInvokeMethodWithArgs() throws Throwable {
        TestBean bean = new TestBean("test", 123);
        Method setAgeMethod = TestBean.class.getMethod("setAge", int.class);
        
        ReflectionUtils.invokeMethod(bean, setAgeMethod, 456);
        assertEquals(456, bean.getAge());
    }

    @Test
    void testGetInstantiator() {
        BeanInstantiator instantiator = ReflectionUtils.getInstantiator(TestBean.class);
        assertNotNull(instantiator);
        
        TestBean bean = (TestBean) instantiator.newInstance();
        assertNotNull(bean);
    }

    @Test
    void testGetInstantiatorWithConstructor() throws Exception {
        Constructor<TestBean> constructor = TestBean.class.getConstructor(String.class, int.class);
        BeanInstantiator instantiator = ReflectionUtils.getInstantiator(constructor);
        assertNotNull(instantiator);
        
        TestBean bean = (TestBean) instantiator.newInstance("test", 123);
        assertNotNull(bean);
        assertEquals("test", bean.getName());
        assertEquals(123, bean.getAge());
    }

    @Test
    void testGetFieldAccessor() throws Exception {
        Field nameField = TestBean.class.getDeclaredField("name");
        FieldAccessor accessor = ReflectionUtils.getFieldAccessor(nameField);
        assertNotNull(accessor);
        
        TestBean bean = new TestBean("test", 123);
        String value = (String) accessor.get(bean);
        assertEquals("test", value);
        
        accessor.set(bean, "new");
        assertEquals("new", bean.getName());
    }

    @Test
    void testGetMethodInvoker() throws Throwable {
        Method getNameMethod = TestBean.class.getMethod("getName");
        MethodInvoker invoker = ReflectionUtils.getMethodInvoker(getNameMethod);
        assertNotNull(invoker);
        
        TestBean bean = new TestBean("test", 123);
        String result = (String) invoker.invoke(bean, new Object[0]);
        assertEquals("test", result);
    }

    @Test
    void testPrivateFieldAccess() throws Exception {
        TestBean bean = new TestBean("test", 123);
        Field privateField = TestBean.class.getDeclaredField("privateField");
        
        // 应该能够访问私有字段
        String value = (String) ReflectionUtils.getField(bean, privateField);
        assertEquals("private", value);
    }

    // 测试用的 Bean 类
    static class TestBean {
        private String name;
        private int age;
        private String privateField = "private";
        
        public TestBean() {
        }
        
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
    }
}

