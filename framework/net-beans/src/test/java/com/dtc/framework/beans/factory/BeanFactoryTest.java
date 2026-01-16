package com.dtc.framework.beans.factory;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.annotation.PostConstruct;
import com.dtc.framework.beans.annotation.PreDestroy;
import com.dtc.framework.beans.exception.BeansException;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * BeanFactory 核心功能测试
 */
class BeanFactoryTest {

    private DefaultListableBeanFactory beanFactory;

    @BeforeEach
    void setUp() {
        beanFactory = new DefaultListableBeanFactory();
    }

    @Test
    void testRegisterAndGetBean() {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(TestBean.class);
        bd.setScope("singleton");
        
        beanFactory.registerBeanDefinition("testBean", bd);
        
        TestBean bean = beanFactory.getBean("testBean", TestBean.class);
        assertNotNull(bean);
    }

    @Test
    void testSingletonScope() {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(TestBean.class);
        bd.setScope("singleton");
        
        beanFactory.registerBeanDefinition("singletonBean", bd);
        
        TestBean bean1 = beanFactory.getBean("singletonBean", TestBean.class);
        TestBean bean2 = beanFactory.getBean("singletonBean", TestBean.class);
        
        assertSame(bean1, bean2);
        assertTrue(beanFactory.isSingleton("singletonBean"));
    }

    @Test
    void testPrototypeScope() {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(TestBean.class);
        bd.setScope("prototype");
        
        beanFactory.registerBeanDefinition("prototypeBean", bd);
        
        TestBean bean1 = beanFactory.getBean("prototypeBean", TestBean.class);
        TestBean bean2 = beanFactory.getBean("prototypeBean", TestBean.class);
        
        assertNotSame(bean1, bean2);
        assertTrue(beanFactory.isPrototype("prototypeBean"));
    }

    @Test
    void testGetBeanByType() {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(TestBean.class);
        bd.setScope("singleton");
        
        beanFactory.registerBeanDefinition("testBean", bd);
        
        TestBean bean = beanFactory.getBean(TestBean.class);
        assertNotNull(bean);
    }

    @Test
    void testContainsBean() {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(TestBean.class);
        
        beanFactory.registerBeanDefinition("testBean", bd);
        
        assertTrue(beanFactory.containsBean("testBean"));
        assertFalse(beanFactory.containsBean("nonexistent"));
    }

    @Test
    void testDependencyInjection() {
        BeanDefinition bd1 = new BeanDefinition();
        bd1.setBeanClass(DependentBean.class);
        bd1.setScope("singleton");
        
        BeanDefinition bd2 = new BeanDefinition();
        bd2.setBeanClass(TestBean.class);
        bd2.setScope("singleton");
        
        beanFactory.registerBeanDefinition("dependentBean", bd1);
        beanFactory.registerBeanDefinition("testBean", bd2);
        
        DependentBean dependent = beanFactory.getBean("dependentBean", DependentBean.class);
        assertNotNull(dependent);
        assertNotNull(dependent.getTestBean());
    }

    @Test
    void testPostConstructAndPreDestroy() {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(LifecycleBean.class);
        bd.setScope("singleton");
        
        beanFactory.registerBeanDefinition("lifecycleBean", bd);
        
        LifecycleBean bean = beanFactory.getBean("lifecycleBean", LifecycleBean.class);
        assertTrue(bean.isInitialized());
        
        // 注意：PreDestroy 通常在容器关闭时调用，这里仅测试 PostConstruct
    }

    @Test
    void testBeanPostProcessor() {
        TestBeanPostProcessor processor = new TestBeanPostProcessor();
        beanFactory.addBeanPostProcessor(processor);
        
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(TestBean.class);
        bd.setScope("singleton");
        
        beanFactory.registerBeanDefinition("testBean", bd);
        
        TestBean bean = beanFactory.getBean("testBean", TestBean.class);
        assertTrue(processor.isBeforeProcessed());
        assertTrue(processor.isAfterProcessed());
    }

    @Test
    void testBeanNotFoundException() {
        assertThrows(BeansException.class, () -> {
            beanFactory.getBean("nonexistent");
        });
    }

    // 测试用的 Bean 类
    @Component
    public static class TestBean {
        public TestBean() {
            // 公共构造函数
        }
        
        private String name = "test";
        
        public String getName() {
            return name;
        }
    }

    @Component
    public static class DependentBean {
        public DependentBean() {
            // 公共构造函数
        }
        
        @Inject
        private TestBean testBean;
        
        public TestBean getTestBean() {
            return testBean;
        }
    }

    @Component
    public static class LifecycleBean {
        public LifecycleBean() {
            // 公共构造函数
        }
        
        private boolean initialized = false;
        
        @PostConstruct
        public void init() {
            initialized = true;
        }
        
        @PreDestroy
        public void destroy() {
            initialized = false;
        }
        
        public boolean isInitialized() {
            return initialized;
        }
    }

    public static class TestBeanPostProcessor implements BeanPostProcessor {
        public TestBeanPostProcessor() {
            // 公共构造函数
        }
        private boolean beforeProcessed = false;
        private boolean afterProcessed = false;
        
        @Override
        public Object postProcessBeforeInitialization(Object bean, String beanName) {
            beforeProcessed = true;
            return bean;
        }
        
        @Override
        public Object postProcessAfterInitialization(Object bean, String beanName) {
            afterProcessed = true;
            return bean;
        }
        
        public boolean isBeforeProcessed() {
            return beforeProcessed;
        }
        
        public boolean isAfterProcessed() {
            return afterProcessed;
        }
    }
}

