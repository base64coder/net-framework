package com.dtc.framework.beans.factory.bytecode;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FieldAccessor 测试
 */
class FieldAccessorTest {

    @Test
    void testGetFieldAccessor() throws Exception {
        Field field = TestBean.class.getDeclaredField("name");
        FieldAccessor accessor = ReflectionUtils.getFieldAccessor(field);
        
        assertNotNull(accessor);
        
        TestBean bean = new TestBean("test", 123);
        String value = (String) accessor.get(bean);
        assertEquals("test", value);
    }

    @Test
    void testSetFieldAccessor() throws Exception {
        Field field = TestBean.class.getDeclaredField("name");
        FieldAccessor accessor = ReflectionUtils.getFieldAccessor(field);
        
        TestBean bean = new TestBean("old", 123);
        accessor.set(bean, "new");
        
        assertEquals("new", bean.getName());
    }

    @Test
    void testPrivateFieldAccess() throws Exception {
        Field field = TestBean.class.getDeclaredField("privateField");
        FieldAccessor accessor = ReflectionUtils.getFieldAccessor(field);
        
        TestBean bean = new TestBean("test", 123);
        String value = (String) accessor.get(bean);
        assertEquals("private", value);
        
        accessor.set(bean, "newPrivate");
        // 验证值已更改（需要通过反射或 getter 验证）
    }

    @Test
    void testFieldAccessorCache() throws Exception {
        Field field = TestBean.class.getDeclaredField("name");
        
        FieldAccessor accessor1 = ReflectionUtils.getFieldAccessor(field);
        FieldAccessor accessor2 = ReflectionUtils.getFieldAccessor(field);
        
        // 应该返回缓存的同一个实例
        assertSame(accessor1, accessor2);
    }

    @Test
    void testFieldAccessorWithNull() throws Exception {
        Field field = TestBean.class.getDeclaredField("name");
        FieldAccessor accessor = ReflectionUtils.getFieldAccessor(field);
        
        TestBean bean = new TestBean(null, 123);
        String value = (String) accessor.get(bean);
        assertNull(value);
        
        accessor.set(bean, null);
        assertNull(bean.getName());
    }

    // 测试用的 Bean 类
    static class TestBean {
        private String name;
        private int age;
        private String privateField = "private";
        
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
    }
}

