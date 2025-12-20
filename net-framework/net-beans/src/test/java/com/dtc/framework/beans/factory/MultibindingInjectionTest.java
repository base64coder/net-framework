package com.dtc.framework.beans.factory;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import jakarta.inject.Named;
import java.util.Collection;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 多绑定注入测试
 * 测试 Set/Collection 注入和唯一性检查
 */
class MultibindingInjectionTest {

    private DefaultListableBeanFactory beanFactory;

    @BeforeEach
    void setUp() {
        beanFactory = new DefaultListableBeanFactory();
    }

    @Test
    void testSetInjection() {
        // 注册多个实现
        registerBean("service1", ServiceImpl1.class);
        registerBean("service2", ServiceImpl2.class);
        registerBean("service3", ServiceImpl3.class);
        
        // 创建需要注入 Set 的 Bean
        BeanDefinition consumerBd = new BeanDefinition();
        consumerBd.setBeanClass(ServiceConsumer.class);
        beanFactory.registerBeanDefinition("consumer", consumerBd);
        
        // 获取 Bean（应该自动注入 Set）
        ServiceConsumer consumer = beanFactory.getBean("consumer", ServiceConsumer.class);
        
        // 验证 Set 注入
        assertNotNull(consumer.getServices());
        assertEquals(3, consumer.getServices().size(), "Should inject all 3 service implementations");
    }

    @Test
    void testCollectionInjection() {
        // 注册多个实现
        registerBean("service1", ServiceImpl1.class);
        registerBean("service2", ServiceImpl2.class);
        
        BeanDefinition consumerBd = new BeanDefinition();
        consumerBd.setBeanClass(CollectionConsumer.class);
        beanFactory.registerBeanDefinition("consumer", consumerBd);
        
        CollectionConsumer consumer = beanFactory.getBean("consumer", CollectionConsumer.class);
        
        assertNotNull(consumer.getServices());
        assertEquals(2, consumer.getServices().size());
    }

    @Test
    void testSingleBeanInjectionWithUniqueMatch() {
        // 只注册一个实现
        registerBean("service1", ServiceImpl1.class);
        
        BeanDefinition consumerBd = new BeanDefinition();
        consumerBd.setBeanClass(SingleServiceConsumer.class);
        beanFactory.registerBeanDefinition("consumer", consumerBd);
        
        SingleServiceConsumer consumer = beanFactory.getBean("consumer", SingleServiceConsumer.class);
        
        // 唯一匹配，应该直接注入
        assertNotNull(consumer.getService());
        assertTrue(consumer.getService() instanceof ServiceImpl1);
    }

    @Test
    void testSingleBeanInjectionWithMultipleMatches() {
        // 注册多个实现
        registerBean("service1", ServiceImpl1.class);
        registerBean("service2", ServiceImpl2.class);
        
        BeanDefinition consumerBd = new BeanDefinition();
        consumerBd.setBeanClass(SingleServiceConsumer.class);
        beanFactory.registerBeanDefinition("consumer", consumerBd);
        
        // 多个匹配，应该抛出异常
        assertThrows(com.dtc.framework.beans.exception.BeansException.class, () -> {
            beanFactory.getBean("consumer", SingleServiceConsumer.class);
        });
    }

    @Test
    void testSingleBeanInjectionWithPrimary() {
        // 注册多个实现，其中一个标记为 Primary
        BeanDefinition bd1 = new BeanDefinition();
        bd1.setBeanClass(ServiceImpl1.class);
        bd1.setPrimary(true);
        beanFactory.registerBeanDefinition("service1", bd1);
        
        BeanDefinition bd2 = new BeanDefinition();
        bd2.setBeanClass(ServiceImpl2.class);
        beanFactory.registerBeanDefinition("service2", bd2);
        
        BeanDefinition consumerBd = new BeanDefinition();
        consumerBd.setBeanClass(SingleServiceConsumer.class);
        beanFactory.registerBeanDefinition("consumer", consumerBd);
        
        SingleServiceConsumer consumer = beanFactory.getBean("consumer", SingleServiceConsumer.class);
        
        // 应该注入 Primary 的 Bean
        assertNotNull(consumer.getService());
        assertTrue(consumer.getService() instanceof ServiceImpl1);
    }

    @Test
    void testSingleBeanInjectionWithNamed() {
        // 注册多个实现
        registerBean("service1", ServiceImpl1.class);
        registerBean("service2", ServiceImpl2.class);
        
        BeanDefinition consumerBd = new BeanDefinition();
        consumerBd.setBeanClass(NamedServiceConsumer.class);
        beanFactory.registerBeanDefinition("consumer", consumerBd);
        
        NamedServiceConsumer consumer = beanFactory.getBean("consumer", NamedServiceConsumer.class);
        
        // 应该注入 @Named("service2") 指定的 Bean
        assertNotNull(consumer.getService());
        // 注意：这里需要验证注入的是 service2
    }

    private void registerBean(String name, Class<?> beanClass) {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(beanClass);
        bd.setScope("singleton");
        beanFactory.registerBeanDefinition(name, bd);
    }

    // 测试用的接口和实现
    public interface Service {
        String getName();
    }

    @Component
    public static class ServiceImpl1 implements Service {
        public ServiceImpl1() {
        }
        
        @Override
        public String getName() {
            return "Service1";
        }
    }

    @Component
    public static class ServiceImpl2 implements Service {
        public ServiceImpl2() {
        }
        
        @Override
        public String getName() {
            return "Service2";
        }
    }

    @Component
    public static class ServiceImpl3 implements Service {
        public ServiceImpl3() {
        }
        
        @Override
        public String getName() {
            return "Service3";
        }
    }

    public static class ServiceConsumer {
        @Inject
        private Set<Service> services;
        
        public Set<Service> getServices() {
            return services;
        }
    }

    public static class CollectionConsumer {
        @Inject
        private Collection<Service> services;
        
        public Collection<Service> getServices() {
            return services;
        }
    }

    public static class SingleServiceConsumer {
        @Inject
        private Service service;
        
        public Service getService() {
            return service;
        }
    }

    public static class NamedServiceConsumer {
        @Inject
        @Named("service2")
        private Service service;
        
        public Service getService() {
            return service;
        }
    }
}

