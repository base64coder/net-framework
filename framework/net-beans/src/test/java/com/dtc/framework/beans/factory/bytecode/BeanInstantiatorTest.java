package com.dtc.framework.beans.factory.bytecode;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;

import static org.junit.jupiter.api.Assertions.*;

/**
 * BeanInstantiator 测试
 */
class BeanInstantiatorTest {

    @Test
    void testGetInstantiatorNoArgs() {
        BeanInstantiator instantiator = ReflectionUtils.getInstantiator(TestBean.class);
        assertNotNull(instantiator);
        
        TestBean bean = (TestBean) instantiator.newInstance();
        assertNotNull(bean);
    }

    @Test
    void testGetInstantiatorWithArgs() throws Exception {
        Constructor<TestBean> constructor = TestBean.class.getConstructor(String.class, int.class);
        BeanInstantiator instantiator = ReflectionUtils.getInstantiator(constructor);
        assertNotNull(instantiator);
        
        TestBean bean = (TestBean) instantiator.newInstance("test", 123);
        assertNotNull(bean);
        assertEquals("test", bean.getName());
        assertEquals(123, bean.getAge());
    }

    @Test
    void testInstantiatorCache() {
        BeanInstantiator instantiator1 = ReflectionUtils.getInstantiator(TestBean.class);
        BeanInstantiator instantiator2 = ReflectionUtils.getInstantiator(TestBean.class);
        
        // 应该返回缓存的同一个实例
        assertSame(instantiator1, instantiator2);
    }

    @Test
    void testInstantiatorConstructorCache() throws Exception {
        Constructor<TestBean> constructor = TestBean.class.getConstructor(String.class, int.class);
        
        BeanInstantiator instantiator1 = ReflectionUtils.getInstantiator(constructor);
        BeanInstantiator instantiator2 = ReflectionUtils.getInstantiator(constructor);
        
        // 应该返回缓存的同一个实例
        assertSame(instantiator1, instantiator2);
    }

    @Test
    void testInstantiatorMultipleInstances() {
        BeanInstantiator instantiator = ReflectionUtils.getInstantiator(TestBean.class);
        
        TestBean bean1 = (TestBean) instantiator.newInstance();
        TestBean bean2 = (TestBean) instantiator.newInstance();
        
        assertNotSame(bean1, bean2); // 每次调用应该创建新实例
    }

    @Test
    void testInstantiatorWithNullArgs() throws Exception {
        Constructor<TestBean> constructor = TestBean.class.getConstructor(String.class, int.class);
        BeanInstantiator instantiator = ReflectionUtils.getInstantiator(constructor);
        
        // 测试 null 参数
        TestBean bean = (TestBean) instantiator.newInstance(null, 0);
        assertNotNull(bean);
        assertNull(bean.getName());
        assertEquals(0, bean.getAge());
    }

    // 测试用的 Bean 类
    static class TestBean {
        private String name;
        private int age;
        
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

