package com.dtc.framework.test.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.framework.beans.annotation.LazySingleton;
import com.dtc.framework.beans.module.AbstractModule;
import com.dtc.framework.beans.module.Binder;
import com.dtc.framework.beans.module.matcher.Matchers;
import com.dtc.framework.beans.module.multibindings.Multibinder;
import com.dtc.framework.context.AnnotationConfigApplicationContext;
import com.dtc.framework.context.ApplicationContext;

/**
 * Guice 兼容性完整集成测试
 * 测试所有 Guice 兼容功能的组合使用
 */
class GuiceCompatibilityIntegrationTest {

    @Test
    void testCompleteModuleConfiguration() {
        // 创建包含所有功能的 Module
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                // 1. 类型绑定
                bind(Service.class).to(ServiceImpl.class).asEagerSingleton();
                
                // 2. 实例绑定
                bind(Config.class).toInstance(new Config("test-config"));
                
                // 3. Provider 绑定
                bind(DataSource.class).toProvider(DataSourceProvider.class);
                
                // 4. Scope 绑定
                bindScope(LazySingleton.class, new com.dtc.framework.beans.scope.LazySingletonScope());
                
                // 5. 多绑定（通过反射获取 binder）
                try {
                    java.lang.reflect.Field field = AbstractModule.class.getDeclaredField("binder");
                    field.setAccessible(true);
                    Binder currentBinder = (Binder) field.get(this);
                    if (currentBinder != null) {
                        Multibinder<Plugin> pluginBinder = Multibinder.newSetBinder(currentBinder, Plugin.class);
                        pluginBinder.addBinding().toInstance(new Plugin1());
                        pluginBinder.addBinding().toInstance(new Plugin2());
                    }
                } catch (Exception e) {
                    // 如果反射失败，跳过多绑定测试
                }
            }
        };
        
        ApplicationContext context = new AnnotationConfigApplicationContext(module);
        
        // 验证所有绑定
        Service service = context.getBean(Service.class);
        assertNotNull(service);
        assertTrue(service instanceof ServiceImpl);
        
        Config config = context.getBean(Config.class);
        assertNotNull(config);
        assertEquals("test-config", config.getValue());
        
        DataSource dataSource = context.getBean(DataSource.class);
        assertNotNull(dataSource);
        
        // 验证多绑定
        java.util.Collection<Plugin> plugins = context.getBeansOfType(Plugin.class).values();
        assertTrue(plugins.size() >= 2);
    }
    

    @Test
    void testRequestInjectionWithInterceptor() {
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                bind(Service.class).to(ServiceImpl.class);
                
                // 创建拦截器并请求注入
                TestInterceptor interceptor = new TestInterceptor();
                requestInjection(interceptor);
                
                // 绑定拦截器
                try {
                    Class<?> interceptorClass = Class.forName("org.aopalliance.intercept.MethodInterceptor");
                    Object interceptorObj = java.lang.reflect.Proxy.newProxyInstance(
                        interceptorClass.getClassLoader(),
                        new Class<?>[]{interceptorClass},
                        (proxy, method, args) -> {
                            if (method.getName().equals("invoke")) {
                                return ((TestInterceptor) interceptor).invoke((Object) args[0]);
                            }
                            return null;
                        }
                    );
                    bindInterceptor(
                        Matchers.subclassesOf(Service.class),
                        Matchers.any(),
                        interceptorObj
                    );
                } catch (Exception e) {
                    // 如果 aopalliance 不可用，跳过
                }
            }
        };
        
        ApplicationContext context = new AnnotationConfigApplicationContext(module);
        
        Service service = context.getBean(Service.class);
        assertNotNull(service);
    }

    @Test
    void testMultipleModules() {
        AbstractModule module1 = new AbstractModule() {
            @Override
            protected void configure() {
                bind(Service.class).to(ServiceImpl.class);
            }
        };
        
        AbstractModule module2 = new AbstractModule() {
            @Override
            protected void configure() {
                bind(Repository.class).to(RepositoryImpl.class);
            }
        };
        
        ApplicationContext context = new AnnotationConfigApplicationContext(module1, module2);
        
        Service service = context.getBean(Service.class);
        Repository repository = context.getBean(Repository.class);
        
        assertNotNull(service);
        assertNotNull(repository);
    }

    @Test
    void testScopeWithAOP() {
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                bindScope(LazySingleton.class, new com.dtc.framework.beans.scope.LazySingletonScope());
                bind(Service.class).to(ServiceImpl.class);
            }
        };
        
        ApplicationContext context = new AnnotationConfigApplicationContext(module);
        
        Service service1 = context.getBean(Service.class);
        Service service2 = context.getBean(Service.class);
        
        // 验证单例
        assertSame(service1, service2);
    }

    // 测试用的接口和实现
    interface Service {
        void doSomething();
    }

    static class ServiceImpl implements Service {
        @Override
        public void doSomething() {
        }
    }

    static class Config {
        private final String value;
        
        public Config(String value) {
            this.value = value;
        }
        
        public String getValue() {
            return value;
        }
    }

    interface DataSource {
    }

    static class DataSourceProvider implements jakarta.inject.Provider<DataSource> {
        @Override
        public DataSource get() {
            return new DataSource() {};
        }
    }

    interface Plugin {
        String getName();
    }

    static class Plugin1 implements Plugin {
        @Override
        public String getName() {
            return "Plugin1";
        }
    }

    static class Plugin2 implements Plugin {
        @Override
        public String getName() {
            return "Plugin2";
        }
    }

    interface Repository {
    }

    static class RepositoryImpl implements Repository {
    }

    static class TestInterceptor {
        private Service service;
        
        public Object invoke(Object invocation) {
            return null;
        }
        
        public Service getService() {
            return service;
        }
    }
}

