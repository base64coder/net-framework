package com.dtc.core.bootstrap.scan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.dtc.annotations.context.ComponentScan;
import com.dtc.core.bootstrap.ioc.GuiceApplicationContexts;
import com.dtc.framework.annotations.Configuration;
import com.dtc.framework.context.GuiceApplicationContext;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

class ComponentScanConfigTest {

    @Test
    void testExtractComponentScan_WithBasePackages() {
        GuiceApplicationContext context = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
                bind(TestConfigWithPackages.class).in(Singleton.class);
            }
        });

        ComponentScanConfig config = new ComponentScanConfig(context.getInjector());
        List<String> basePackages = config.getBasePackages();
        assertFalse(basePackages.isEmpty());
        assertTrue(basePackages.contains("com.example"));
        assertTrue(basePackages.contains("com.test"));
    }

    @Test
    void testExtractComponentScan_WithBasePackageClasses() {
        GuiceApplicationContext context = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
                bind(TestConfigWithClasses.class).in(Singleton.class);
            }
        });

        ComponentScanConfig config = new ComponentScanConfig(context.getInjector());
        List<String> basePackages = config.getBasePackages();
        assertFalse(basePackages.isEmpty());
        assertTrue(basePackages.contains("com.dtc.core.bootstrap.scan"));
    }

    @Test
    void testExtractComponentScan_DefaultPackage() {
        GuiceApplicationContext context = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
                bind(TestConfigDefault.class).in(Singleton.class);
            }
        });

        ComponentScanConfig config = new ComponentScanConfig(context.getInjector());
        List<String> basePackages = config.getBasePackages();
        assertFalse(basePackages.isEmpty());
        assertTrue(basePackages.contains("com.dtc.core.bootstrap.scan"));
    }

    @Test
    void testExtractComponentScan_NoConfig() {
        GuiceApplicationContext context = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
            }
        });

        ComponentScanConfig config = new ComponentScanConfig(context.getInjector());
        String firstPackage = config.getFirstBasePackage();
        assertEquals("com", firstPackage);
    }

    @Configuration
    @ComponentScan(basePackages = {"com.example", "com.test"})
    public static class TestConfigWithPackages {
    }

    @Configuration
    @ComponentScan(basePackageClasses = {ComponentScanConfigTest.class})
    public static class TestConfigWithClasses {
    }

    @Configuration
    @ComponentScan
    public static class TestConfigDefault {
    }
}
