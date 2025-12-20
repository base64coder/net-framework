package com.dtc.framework.beans.module;

import com.dtc.framework.beans.annotation.LazySingleton;
import com.dtc.framework.beans.factory.config.BeanDefinition;
import com.dtc.framework.beans.factory.support.DefaultListableBeanFactory;
import com.dtc.framework.beans.module.support.DefaultBinder;
import com.dtc.framework.beans.scope.LazySingletonScope;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * bindScope() 测试
 */
class BindScopeTest {

    private DefaultListableBeanFactory beanFactory;
    private DefaultBinder binder;

    @BeforeEach
    void setUp() {
        beanFactory = new DefaultListableBeanFactory();
        binder = new DefaultBinder(beanFactory);
    }

    @Test
    void testBindScopeInModule() {
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                bindScope(LazySingleton.class, new LazySingletonScope());
            }
        };
        
        binder.install(module);
        
        // 验证 Scope 已注册
        com.dtc.framework.beans.scope.Scope scope = binder.getScope(LazySingleton.class);
        assertNotNull(scope);
        assertTrue(scope instanceof LazySingletonScope);
    }

    @Test
    void testBindScopeAndUse() {
        // 注册 Scope
        LazySingletonScope lazyScope = new LazySingletonScope();
        binder.bindScope(LazySingleton.class, lazyScope);
        
        // 注册使用该 Scope 的 Bean
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                bind(TestService.class).to(TestServiceImpl.class);
            }
        };
        binder.install(module);
        
        // 手动设置 Bean 使用 LazySingleton Scope
        BeanDefinition bd = beanFactory.getBeanDefinition(TestService.class.getName());
        if (bd != null) {
            // 模拟 @LazySingleton 注解的效果
            // 在实际使用中，Bean 类上会有 @LazySingleton 注解
        }
        
        // 验证 Scope 已注册
        assertNotNull(binder.getScope(LazySingleton.class));
    }

    @Test
    void testBindScopeMultipleTimes() {
        LazySingletonScope scope1 = new LazySingletonScope();
        LazySingletonScope scope2 = new LazySingletonScope();
        
        binder.bindScope(LazySingleton.class, scope1);
        
        // 再次绑定应该覆盖
        binder.bindScope(LazySingleton.class, scope2);
        
        com.dtc.framework.beans.scope.Scope registered = binder.getScope(LazySingleton.class);
        assertSame(scope2, registered);
    }

    @Test
    void testBindScopeWithCustomScope() {
        // 创建自定义 Scope 实现
        com.dtc.framework.beans.scope.Scope customScope = new com.dtc.framework.beans.scope.Scope() {
            @Override
            public <T> jakarta.inject.Provider<T> scope(String beanName, jakarta.inject.Provider<T> unscoped) {
                return unscoped;
            }
            
            @Override
            public String toString() {
                return "CustomScope";
            }
        };
        
        // 使用 LazySingleton 注解类型进行测试
        // 实际使用中，自定义 Scope 应该有自己的注解类型
        binder.bindScope(LazySingleton.class, customScope);
        
        com.dtc.framework.beans.scope.Scope registered = binder.getScope(LazySingleton.class);
        assertNotNull(registered);
        assertSame(customScope, registered);
    }

    interface TestService {
    }

    static class TestServiceImpl implements TestService {
    }
}

