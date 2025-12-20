package com.dtc.framework.beans.factory;

import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.exception.BeansException;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import jakarta.inject.Named;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 边界情况和异常场景测试
 */
class EdgeCaseTest {

    private DefaultListableBeanFactory beanFactory;

    @BeforeEach
    void setUp() {
        beanFactory = new DefaultListableBeanFactory();
    }

    @Test
    void testGetBeanWithNonExistentName() {
        assertThrows(BeansException.class, () -> {
            beanFactory.getBean("nonExistentBean");
        });
    }

    @Test
    void testGetBeanWithNonExistentType() {
        assertThrows(BeansException.class, () -> {
            beanFactory.getBean(NonExistentService.class);
        });
    }

    @Test
    void testMultipleBeansWithoutQualifier() {
        // 注册多个相同类型的 Bean
        registerBean("service1", ServiceImpl1.class);
        registerBean("service2", ServiceImpl2.class);
        
        // 尝试获取（应该抛出异常，因为无法唯一定位）
        assertThrows(BeansException.class, () -> {
            beanFactory.getBean(Service.class);
        }, "Should throw exception when multiple beans exist without qualifier");
    }

    @Test
    void testMultiplePrimaryBeans() {
        // 注册多个 Primary Bean（应该抛出异常）
        BeanDefinition bd1 = new BeanDefinition();
        bd1.setBeanClass(ServiceImpl1.class);
        bd1.setPrimary(true);  // BeanDefinition 有 setPrimary 方法
        beanFactory.registerBeanDefinition("service1", bd1);
        
        BeanDefinition bd2 = new BeanDefinition();
        bd2.setBeanClass(ServiceImpl2.class);
        bd2.setPrimary(true);
        beanFactory.registerBeanDefinition("service2", bd2);
        
        assertThrows(BeansException.class, () -> {
            beanFactory.getBean(Service.class);
        }, "Should throw exception when multiple primary beans exist");
    }

    @Test
    void testNamedBeanNotFound() {
        registerBean("service1", ServiceImpl1.class);
        
        BeanDefinition consumerBd = new BeanDefinition();
        consumerBd.setBeanClass(NamedConsumer.class);
        beanFactory.registerBeanDefinition("consumer", consumerBd);
        
        assertThrows(BeansException.class, () -> {
            beanFactory.getBean("consumer", NamedConsumer.class);
        }, "Should throw exception when @Named bean not found");
    }

    @Test
    void testEmptySetInjection() {
        // 不注册任何 Service 实现
        BeanDefinition consumerBd = new BeanDefinition();
        consumerBd.setBeanClass(SetConsumer.class);
        beanFactory.registerBeanDefinition("consumer", consumerBd);
        
        SetConsumer consumer = beanFactory.getBean("consumer", SetConsumer.class);
        
        // 空 Set 应该可以注入
        assertNotNull(consumer.getServices());
        assertTrue(consumer.getServices().isEmpty());
    }

    @Test
    void testNullBeanDefinition() {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(null);
        
        assertThrows(Exception.class, () -> {
            beanFactory.registerBeanDefinition("nullBean", bd);
            beanFactory.getBean("nullBean");
        });
    }

    @Test
    void testCircularDependencyDepthLimit() {
        // 创建深度循环依赖（超过限制）
        // 注意：这个测试可能需要根据实际实现调整
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(CircularService.class);
        bd.setScope("singleton");
        beanFactory.registerBeanDefinition("circular", bd);
        
        // 应该能够检测到循环依赖
        // 具体行为取决于实现
    }

    private void registerBean(String name, Class<?> beanClass) {
        BeanDefinition bd = new BeanDefinition();
        bd.setBeanClass(beanClass);
        bd.setScope("singleton");
        beanFactory.registerBeanDefinition(name, bd);
    }

    public interface Service {
    }

    public static class ServiceImpl1 implements Service {
        public ServiceImpl1() {
        }
    }

    public static class ServiceImpl2 implements Service {
        public ServiceImpl2() {
        }
    }

    public interface NonExistentService {
    }

    public static class NamedConsumer {
        @Inject
        @Named("nonExistent")
        private Service service;
    }

    public static class SetConsumer {
        @Inject
        private Set<Service> services;
        
        public Set<Service> getServices() {
            return services;
        }
    }

    public static class CircularService {
        @Inject
        private CircularService self;
    }
}

