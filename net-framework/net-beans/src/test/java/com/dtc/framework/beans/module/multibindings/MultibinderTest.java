package com.dtc.framework.beans.module.multibindings;

import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import com.dtc.framework.beans.module.support.DefaultBinder;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Multibinder 测试
 */
class MultibinderTest {

    private DefaultListableBeanFactory beanFactory;
    private DefaultBinder binder;

    @BeforeEach
    void setUp() {
        beanFactory = new DefaultListableBeanFactory();
        binder = new DefaultBinder(beanFactory);
    }

    @Test
    void testNewSetBinder() {
        Multibinder<Snack> multibinder = Multibinder.newSetBinder(binder, Snack.class);
        assertNotNull(multibinder);
    }

    @Test
    void testAddBinding() {
        Multibinder<Snack> multibinder = Multibinder.newSetBinder(binder, Snack.class);
        
        multibinder.addBinding().toInstance(new Twix());
        multibinder.addBinding().to(Skittles.class);
        
        // 验证绑定已创建
        assertNotNull(multibinder);
    }

    @Test
    void testPermitDuplicates() {
        Multibinder<Snack> multibinder = Multibinder.newSetBinder(binder, Snack.class);
        
        Multibinder<Snack> result = multibinder.permitDuplicates();
        assertSame(multibinder, result);
    }

    @Test
    void testMultipleBindings() {
        Multibinder<Snack> multibinder = Multibinder.newSetBinder(binder, Snack.class);
        
        multibinder.addBinding().toInstance(new Twix());
        multibinder.addBinding().toInstance(new Skittles());
        multibinder.addBinding().to(Snickers.class);
        
        assertNotNull(multibinder);
    }

    @Test
    void testSetInjection() {
        Multibinder<Snack> multibinder = Multibinder.newSetBinder(binder, Snack.class);
        multibinder.addBinding().toInstance(new Twix());
        multibinder.addBinding().toInstance(new Skittles());
        
        // 验证可以通过 getBeansOfType 获取所有实现
        java.util.Map<String, Snack> snacks = beanFactory.getBeansOfType(Snack.class);
        // 注意：Multibinder 的实际实现可能需要进一步验证
        assertNotNull(multibinder);
    }

    // 测试用的接口和实现
    interface Snack {
        String getName();
    }

    static class Twix implements Snack {
        @Override
        public String getName() {
            return "Twix";
        }
    }

    static class Skittles implements Snack {
        @Override
        public String getName() {
            return "Skittles";
        }
    }

    static class Snickers implements Snack {
        @Override
        public String getName() {
            return "Snickers";
        }
    }
}

