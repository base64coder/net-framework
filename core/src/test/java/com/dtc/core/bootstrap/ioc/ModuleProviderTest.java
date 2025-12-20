package com.dtc.core.bootstrap.ioc;

import com.dtc.framework.beans.module.Module;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 模块提供者测试
 */
@DisplayName("模块提供者测试")
public class ModuleProviderTest {

    @Test
    @DisplayName("测试自定义模块提供者")
    void testCustomModuleProvider() {
        TestModuleProvider provider = new TestModuleProvider();
        Collection<Module> modules = provider.getModules();
        
        assertNotNull(modules);
        assertEquals(2, modules.size());
    }

    @Test
    @DisplayName("测试空模块提供者")
    void testEmptyModuleProvider() {
        EmptyModuleProvider provider = new EmptyModuleProvider();
        Collection<Module> modules = provider.getModules();
        
        assertNotNull(modules);
        assertTrue(modules.isEmpty());
    }

    /**
     * 测试用的模块提供者实现
     */
    static class TestModuleProvider implements ModuleProvider {
        @Override
        public Collection<Module> getModules() {
            List<Module> modules = new ArrayList<>();
            modules.add(new TestModule1());
            modules.add(new TestModule2());
            return modules;
        }
    }

    /**
     * 空模块提供者
     */
    static class EmptyModuleProvider implements ModuleProvider {
        @Override
        public Collection<Module> getModules() {
            return new ArrayList<>();
        }
    }

    /**
     * 测试模块1
     */
    static class TestModule1 extends com.dtc.framework.beans.module.AbstractModule {
        @Override
        protected void configure() {
            // 空配置
        }
    }

    /**
     * 测试模块2
     */
    static class TestModule2 extends com.dtc.framework.beans.module.AbstractModule {
        @Override
        protected void configure() {
            // 空配置
        }
    }
}
