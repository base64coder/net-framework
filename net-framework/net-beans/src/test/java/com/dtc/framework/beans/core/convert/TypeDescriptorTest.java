package com.dtc.framework.beans.core.convert;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TypeDescriptor 测试
 */
class TypeDescriptorTest {

    @Test
    void testValueOf() {
        TypeDescriptor descriptor = TypeDescriptor.valueOf(String.class);
        assertNotNull(descriptor);
        assertEquals(String.class, descriptor.getType());
    }

    @Test
    void testForObject() {
        String obj = "test";
        TypeDescriptor descriptor = TypeDescriptor.forObject(obj);
        assertNotNull(descriptor);
        assertEquals(String.class, descriptor.getType());
    }

    @Test
    void testForObjectNull() {
        TypeDescriptor descriptor = TypeDescriptor.forObject(null);
        assertNotNull(descriptor);
        assertEquals(Object.class, descriptor.getType());
    }

    @Test
    void testForField() throws Exception {
        Field field = TestBean.class.getDeclaredField("name");
        TypeDescriptor descriptor = TypeDescriptor.forField(field);
        
        assertNotNull(descriptor);
        assertEquals(String.class, descriptor.getType());
    }

    @Test
    void testForMethodParameter() throws Exception {
        Method method = TestBean.class.getMethod("setName", String.class);
        TypeDescriptor descriptor = TypeDescriptor.forMethodParameter(method, 0);
        
        assertNotNull(descriptor);
        assertEquals(String.class, descriptor.getType());
    }

    @Test
    void testForMethodReturnType() throws Exception {
        Method method = TestBean.class.getMethod("getName");
        TypeDescriptor descriptor = TypeDescriptor.forMethodReturnType(method);
        
        assertNotNull(descriptor);
        assertEquals(String.class, descriptor.getType());
    }

    @Test
    void testIsCollection() {
        TypeDescriptor descriptor = TypeDescriptor.valueOf(java.util.List.class);
        assertTrue(descriptor.isCollection());
        
        descriptor = TypeDescriptor.valueOf(String.class);
        assertFalse(descriptor.isCollection());
    }

    @Test
    void testIsMap() {
        TypeDescriptor descriptor = TypeDescriptor.valueOf(java.util.Map.class);
        assertTrue(descriptor.isMap());
        
        descriptor = TypeDescriptor.valueOf(String.class);
        assertFalse(descriptor.isMap());
    }

    @Test
    void testIsArray() {
        TypeDescriptor descriptor = TypeDescriptor.valueOf(String[].class);
        assertTrue(descriptor.isArray());
        
        descriptor = TypeDescriptor.valueOf(String.class);
        assertFalse(descriptor.isArray());
    }

    @Test
    void testEquals() {
        TypeDescriptor desc1 = TypeDescriptor.valueOf(String.class);
        TypeDescriptor desc2 = TypeDescriptor.valueOf(String.class);
        
        assertEquals(desc1, desc2);
        assertEquals(desc1.hashCode(), desc2.hashCode());
    }

    // 测试用的 Bean 类
    static class TestBean {
        private String name;
        
        public String getName() {
            return name;
        }
        
        public void setName(String name) {
            this.name = name;
        }
    }
}

