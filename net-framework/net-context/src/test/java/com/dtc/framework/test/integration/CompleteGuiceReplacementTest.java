package com.dtc.framework.test.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * 完整 Guice 替换场景测试
 * 模拟实际使用中可能遇到的所有场景组合
 */
class CompleteGuiceReplacementTest {

    @Test
    void testCompleteGuiceModuleReplacement() {
        // 模拟一个完整的 Guice Module，包含所有功能
        AbstractModule completeModule = new AbstractModule() {
            @Override
            protected void configure() {
                // 1. 基本绑定
                bind(Service.class).to(ServiceImpl.class).asEagerSingleton();
                bind(Repository.class).to(RepositoryImpl.class);
                
                // 2. 实例绑定
                bind(Config.class).toInstance(new Config("production"));
                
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
                        pluginBinder.addBinding().to(Plugin3.class);
                    }
                } catch (Exception e) {
                    // 如果反射失败，跳过多绑定测试
                }
                
                // 6. 拦截器（如果可用）
                try {
                    Class<?> interceptorClass = Class.forName("org.aopalliance.intercept.MethodInterceptor");
                    Object interceptor = java.lang.reflect.Proxy.newProxyInstance(
                        interceptorClass.getClassLoader(),
                        new Class<?>[]{interceptorClass},
                        (proxy, method, args) -> null
                    );
                    bindInterceptor(
                        Matchers.subclassesOf(Service.class),
                        Matchers.any(),
                        interceptor
                    );
                } catch (Exception e) {
                    // 跳过
                }
                
                // 7. 请求注入
                TestInterceptor interceptor = new TestInterceptor();
                requestInjection(interceptor);
            }
        };
        
        ApplicationContext context = new AnnotationConfigApplicationContext(completeModule);
        
        // 验证所有功能
        Service service = context.getBean(Service.class);
        assertNotNull(service);
        
        Repository repository = context.getBean(Repository.class);
        assertNotNull(repository);
        
        Config config = context.getBean(Config.class);
        assertNotNull(config);
        assertEquals("production", config.getValue());
        
        DataSource dataSource = context.getBean(DataSource.class);
        assertNotNull(dataSource);
        
        // 验证多绑定
        java.util.Collection<Plugin> plugins = context.getBeansOfType(Plugin.class).values();
        assertTrue(plugins.size() >= 3);
    }
    
    @Test
    void testMultipleModulesIntegration() {
        AbstractModule persistenceModule = new AbstractModule() {
            @Override
            protected void configure() {
                bind(Repository.class).to(RepositoryImpl.class);
                bind(DataSource.class).toProvider(DataSourceProvider.class);
            }
        };
        
        AbstractModule serviceModule = new AbstractModule() {
            @Override
            protected void configure() {
                bind(Service.class).to(ServiceImpl.class);
            }
        };
        
        AbstractModule pluginModule = new AbstractModule() {
            @Override
            protected void configure() {
                try {
                    java.lang.reflect.Field field = AbstractModule.class.getDeclaredField("binder");
                    field.setAccessible(true);
                    Binder currentBinder = (Binder) field.get(this);
                    if (currentBinder != null) {
                        Multibinder<Plugin> binder = Multibinder.newSetBinder(currentBinder, Plugin.class);
                        binder.addBinding().toInstance(new Plugin1());
                        binder.addBinding().toInstance(new Plugin2());
                    }
                } catch (Exception e) {
                    // 跳过
                }
            }
        };
        
        ApplicationContext context = new AnnotationConfigApplicationContext(
            persistenceModule, serviceModule, pluginModule
        );
        
        // 验证所有模块的 Bean 都可用
        assertNotNull(context.getBean(Repository.class));
        assertNotNull(context.getBean(DataSource.class));
        assertNotNull(context.getBean(Service.class));
        
        java.util.Collection<Plugin> plugins = context.getBeansOfType(Plugin.class).values();
        assertTrue(plugins.size() >= 2);
    }

    @Test
    void testScopeWithMultibinding() {
        AbstractModule module = new AbstractModule() {
            @Override
            protected void configure() {
                bindScope(LazySingleton.class, new com.dtc.framework.beans.scope.LazySingletonScope());
                
                try {
                    java.lang.reflect.Field field = AbstractModule.class.getDeclaredField("binder");
                    field.setAccessible(true);
                    Binder currentBinder = (Binder) field.get(this);
                    if (currentBinder != null) {
                        Multibinder<Service> binder = Multibinder.newSetBinder(currentBinder, Service.class);
                        binder.addBinding().to(ServiceImpl.class);
                        binder.addBinding().to(Service2Impl.class);
                    }
                } catch (Exception e) {
                    // 跳过
                }
            }
        };
        
        ApplicationContext context = new AnnotationConfigApplicationContext(module);
        
        java.util.Collection<Service> services = context.getBeansOfType(Service.class).values();
        assertTrue(services.size() >= 2);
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

    static class Service2Impl implements Service {
        @Override
        public void doSomething() {
        }
    }

    interface Repository {
    }

    static class RepositoryImpl implements Repository {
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

    static class Plugin3 implements Plugin {
        @Override
        public String getName() {
            return "Plugin3";
        }
    }

    static class TestInterceptor {
        private Service service;
        
        public Service getService() {
            return service;
        }
    }
}

