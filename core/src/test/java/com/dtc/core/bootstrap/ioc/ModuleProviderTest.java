package com.dtc.core.bootstrap.ioc;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.google.inject.AbstractModule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("模块提供者测试")
public class ModuleProviderTest {

    @Test
    @DisplayName("测试自定义模块提供者")
    void testCustomModuleProvider() {
        TestModuleProvider provider = new TestModuleProvider();
        Collection<? extends com.google.inject.Module> modules = provider.getModules();

        assertNotNull(modules);
        assertEquals(2, modules.size());
    }

    @Test
    @DisplayName("测试空模块提供者")
    void testEmptyModuleProvider() {
        EmptyModuleProvider provider = new EmptyModuleProvider();
        Collection<? extends com.google.inject.Module> modules = provider.getModules();

        assertNotNull(modules);
        assertTrue(modules.isEmpty());
    }

    static class TestModuleProvider implements ModuleProvider {
        @Override
        public Collection<? extends com.google.inject.Module> getModules() {
            List<com.google.inject.Module> modules = new ArrayList<>();
            modules.add(new TestModule1());
            modules.add(new TestModule2());
            return modules;
        }
    }

    static class EmptyModuleProvider implements ModuleProvider {
        @Override
        public Collection<? extends com.google.inject.Module> getModules() {
            return new ArrayList<>();
        }
    }

    static class TestModule1 extends AbstractModule {
        @Override
        protected void configure() {
        }
    }

    static class TestModule2 extends AbstractModule {
        @Override
        protected void configure() {
        }
    }
}
