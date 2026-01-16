package com.dtc.framework.beans.factory;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.beans.annotation.Inject;
import jakarta.inject.Named;
import com.dtc.framework.beans.annotation.Value;
import com.dtc.framework.beans.exception.BeansException;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.config.StringValueResolver;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import jakarta.inject.Provider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DefaultListableBeanFactory 详细测试
 */
class DefaultListableBeanFactoryTest {

    private DefaultListableBeanFactory beanFactory;

    @BeforeEach
    void setUp() {
        beanFactory = new DefaultListableBeanFactory();
    }

    @Test
    void testRegisterBeanDefinition() {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(TestBean.class);
        
        beanFactory.registerBeanDefinition("testBean", bd);
        
        assertTrue(beanFactory.containsBean("testBean"));
    }

    @Test
    void testGetBeanNamesForType() {
        BeanDefinition bd1 = new BeanDefinition();
        bd1.setBeanClass(TestBean.class);
        beanFactory.registerBeanDefinition("bean1", bd1);
        
        BeanDefinition bd2 = new BeanDefinition();
        bd2.setBeanClass(TestBean.class);
        beanFactory.registerBeanDefinition("bean2", bd2);
        
        String[] names = beanFactory.getBeanNamesForType(TestBean.class);
        assertEquals(2, names.length);
    }

    @Test
    void testGetBeansOfType() {
        BeanDefinition bd1 = new BeanDefinition();
        bd1.setBeanClass(TestBean.class);
        bd1.setScope("singleton");
        beanFactory.registerBeanDefinition("bean1", bd1);
        
        BeanDefinition bd2 = new BeanDefinition();
        bd2.setBeanClass(TestBean.class);
        bd2.setScope("singleton");
        beanFactory.registerBeanDefinition("bean2", bd2);
        
        Map<String, TestBean> beans = beanFactory.getBeansOfType(TestBean.class);
        assertEquals(2, beans.size());
    }

    @Test
    void testGetBeanNamesForTypeWithIncludeNonSingletons() {
        BeanDefinition bd1 = new BeanDefinition();
        bd1.setBeanClass(TestBean.class);
        bd1.setScope("singleton");
        beanFactory.registerBeanDefinition("singleton", bd1);
        
        BeanDefinition bd2 = new BeanDefinition();
        bd2.setBeanClass(TestBean.class);
        bd2.setScope("prototype");
        beanFactory.registerBeanDefinition("prototype", bd2);
        
        String[] names = beanFactory.getBeanNamesForType(TestBean.class, true, true);
        assertEquals(2, names.length);
    }

    @Test
    void testGetBeanNamesForTypeExcludeNonSingletons() {
        BeanDefinition bd1 = new BeanDefinition();
        bd1.setBeanClass(TestBean.class);
        bd1.setScope("singleton");
        beanFactory.registerBeanDefinition("singleton", bd1);
        
        BeanDefinition bd2 = new BeanDefinition();
        bd2.setBeanClass(TestBean.class);
        bd2.setScope("prototype");
        beanFactory.registerBeanDefinition("prototype", bd2);
        
        // includeNonSingletons=false 应该只返回 singleton
        String[] names = beanFactory.getBeanNamesForType(TestBean.class, false, false);
        assertEquals(1, names.length);
        assertEquals("singleton", names[0]);
        
        // includeNonSingletons=true 应该返回所有类型
        String[] allNames = beanFactory.getBeanNamesForType(TestBean.class, true, false);
        assertEquals(2, allNames.length);
    }

    @Test
    void testRegisterResolvableDependency() {
        TestDependency dependency = new TestDependency();
        beanFactory.registerResolvableDependency(TestDependency.class, dependency);
        
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(DependentBean.class);
        bd.setScope("singleton");
        beanFactory.registerBeanDefinition("dependent", bd);
        
        DependentBean bean = beanFactory.getBean("dependent", DependentBean.class);
        assertNotNull(bean);
        assertNotNull(bean.getDependency());
    }

    @Test
    void testAddEmbeddedValueResolver() {
        StringValueResolver resolver = key -> {
            if ("test.key".equals(key)) {
                return "test.value";
            }
            return null;
        };
        
        beanFactory.addEmbeddedValueResolver(resolver);
        
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(ValueBean.class);
        bd.setScope("singleton");
        beanFactory.registerBeanDefinition("valueBean", bd);
        
        ValueBean bean = beanFactory.getBean("valueBean", ValueBean.class);
        assertNotNull(bean);
    }

    @Test
    void testGetBeanPostProcessors() {
        TestBeanPostProcessor processor = new TestBeanPostProcessor();
        beanFactory.addBeanPostProcessor(processor);
        
        List<BeanPostProcessor> processors = beanFactory.getBeanPostProcessors();
        assertTrue(processors.contains(processor));
    }

    @Test
    void testMultipleBeanPostProcessors() {
        TestBeanPostProcessor processor1 = new TestBeanPostProcessor();
        TestBeanPostProcessor processor2 = new TestBeanPostProcessor();
        
        beanFactory.addBeanPostProcessor(processor1);
        beanFactory.addBeanPostProcessor(processor2);
        
        List<BeanPostProcessor> processors = beanFactory.getBeanPostProcessors();
        assertEquals(2, processors.size());
    }

    @Test
    void testGetBeanWithProvider() {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(ProviderBean.class);
        bd.setScope("singleton");
        beanFactory.registerBeanDefinition("providerBean", bd);
        
        BeanDefinition bd2 = new BeanDefinition();
        bd2.setBeanClass(TestBean.class);
        bd2.setScope("singleton");
        beanFactory.registerBeanDefinition("testBean", bd2);
        
        ProviderBean bean = beanFactory.getBean("providerBean", ProviderBean.class);
        assertNotNull(bean);
        assertNotNull(bean.getTestBeanProvider());
    }

    @Test
    void testGetBeanWithNamed() {
        BeanDefinition bd1 = new BeanDefinition();
        bd1.setBeanClass(NamedBean1.class);
        bd1.setScope("singleton");
        beanFactory.registerBeanDefinition("namedBean1", bd1);
        
        BeanDefinition bd2 = new BeanDefinition();
        bd2.setBeanClass(NamedBean2.class);
        bd2.setScope("singleton");
        beanFactory.registerBeanDefinition("namedBean2", bd2);
        
        NamedBean1 bean1 = beanFactory.getBean("namedBean1", NamedBean1.class);
        assertNotNull(bean1);
    }

    @Test
    void testIsSingleton() {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(TestBean.class);
        bd.setScope("singleton");
        beanFactory.registerBeanDefinition("singleton", bd);
        
        assertTrue(beanFactory.isSingleton("singleton"));
        assertFalse(beanFactory.isPrototype("singleton"));
    }

    @Test
    void testIsPrototype() {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(TestBean.class);
        bd.setScope("prototype");
        beanFactory.registerBeanDefinition("prototype", bd);
        
        assertTrue(beanFactory.isPrototype("prototype"));
        assertFalse(beanFactory.isSingleton("prototype"));
    }

    @Test
    void testIsSingletonNotExists() {
        assertThrows(BeansException.class, () -> {
            beanFactory.isSingleton("nonexistent");
        });
    }

    @Test
    void testIsPrototypeNotExists() {
        assertThrows(BeansException.class, () -> {
            beanFactory.isPrototype("nonexistent");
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
    public static class TestDependency {
        public TestDependency() {
            // 公共构造函数
        }
    }

    @Component
    public static class DependentBean {
        public DependentBean() {
            // 公共构造函数
        }
        
        @Inject
        private TestDependency dependency;
        
        public TestDependency getDependency() {
            return dependency;
        }
    }

    @Component
    public static class ValueBean {
        public ValueBean() {
            // 公共构造函数
        }
        
        @Value("${test.key}")
        private String value;
        
        public String getValue() {
            return value;
        }
    }

    @Component
    public static class ProviderBean {
        public ProviderBean() {
            // 公共构造函数
        }
        
        @Inject
        private Provider<TestBean> testBeanProvider;
        
        public Provider<TestBean> getTestBeanProvider() {
            return testBeanProvider;
        }
    }

    @Component
    @Named("bean1")
    public static class NamedBean1 {
        public NamedBean1() {
            // 公共构造函数
        }
    }

    @Component
    @Named("bean2")
    public static class NamedBean2 {
        public NamedBean2() {
            // 公共构造函数
        }
    }

    public static class TestBeanPostProcessor implements BeanPostProcessor {
        public TestBeanPostProcessor() {
            // 公共构造函数
        }
    }
}

