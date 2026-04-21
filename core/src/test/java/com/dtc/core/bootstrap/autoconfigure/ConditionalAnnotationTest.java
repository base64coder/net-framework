package com.dtc.core.bootstrap.autoconfigure;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.dtc.core.bootstrap.ioc.GuiceApplicationContexts;
import com.dtc.framework.beans.annotation.ConditionalOnBean;
import com.dtc.framework.beans.annotation.ConditionalOnClass;
import com.dtc.framework.beans.annotation.ConditionalOnMissingBean;
import com.dtc.framework.beans.annotation.ConditionalOnMissingClass;
import com.dtc.framework.beans.annotation.ConditionalOnProperty;
import com.dtc.framework.context.ApplicationContext;
import com.google.inject.AbstractModule;

class ConditionalAnnotationTest {

    private ApplicationContext applicationContext;
    private AutoConfigurationSelector selector;

    @BeforeEach
    void setUp() {
        applicationContext = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
            }
        });
        selector = new AutoConfigurationSelector(applicationContext);
    }

    @Test
    void testConditionalOnClass() {
        List<String> configs1 = selector.selectAutoConfigurations(
                Collections.singletonList(TestConfigWithClass.class.getName()));
        assertTrue(configs1.size() > 0, "应该包含 TestConfigWithClass");

        List<String> configs2 = selector.selectAutoConfigurations(
                Collections.singletonList(TestConfigWithNonExistentClass.class.getName()));
        assertTrue(configs2.isEmpty(), "不应该包含 TestConfigWithNonExistentClass");
    }

    @Test
    void testConditionalOnMissingClass() {
        List<String> configs1 = selector.selectAutoConfigurations(
                Collections.singletonList(TestConfigWithMissingClass.class.getName()));
        assertTrue(configs1.size() > 0, "应该包含 TestConfigWithMissingClass");

        List<String> configs2 = selector.selectAutoConfigurations(
                Collections.singletonList(TestConfigWithExistingClass.class.getName()));
        assertTrue(configs2.isEmpty(), "不应该包含 TestConfigWithExistingClass");
    }

    @Test
    void testConditionalOnMissingBean() {
        List<String> configs = selector.selectAutoConfigurations(
                Collections.singletonList(TestConfigWithMissingBean.class.getName()));
        assertTrue(configs.size() > 0, "应该包含 TestConfigWithMissingBean");
    }

    @Test
    void testConditionalOnProperty() {
        String originalValue = System.getProperty("app.feature.enabled");
        try {
            System.setProperty("app.feature.enabled", "true");

            List<String> configs1 = selector.selectAutoConfigurations(
                    Collections.singletonList(TestConfigWithPropertyTrue.class.getName()));
            assertTrue(configs1.size() > 0, "应该包含 TestConfigWithPropertyTrue");

            List<String> configs2 = selector.selectAutoConfigurations(
                    Collections.singletonList(TestConfigWithPropertyFalse.class.getName()));
            assertTrue(configs2.isEmpty(), "不应该包含 TestConfigWithPropertyFalse");
        } finally {
            if (originalValue != null) {
                System.setProperty("app.feature.enabled", originalValue);
            } else {
                System.clearProperty("app.feature.enabled");
            }
        }
    }

    @Test
    void testConditionalOnBean() {
        ApplicationContext ctx = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
                bind(String.class).toInstance("registered");
            }
        });
        AutoConfigurationSelector selectorWithBean = new AutoConfigurationSelector(ctx);

        List<String> configs1 = selectorWithBean.selectAutoConfigurations(
                Collections.singletonList(TestConfigWithBean.class.getName()));
        assertTrue(configs1.size() > 0, "应该包含 TestConfigWithBean");

        List<String> configs2 = selector.selectAutoConfigurations(
                Collections.singletonList(TestConfigWithoutBean.class.getName()));
        assertTrue(configs2.isEmpty(), "不应该包含 TestConfigWithoutBean");
    }

    @ConditionalOnClass("java.lang.String")
    static class TestConfigWithClass {
    }

    @ConditionalOnClass("com.nonexistent.NonExistentClass")
    static class TestConfigWithNonExistentClass {
    }

    @ConditionalOnMissingClass("com.nonexistent.NonExistentClass")
    static class TestConfigWithMissingClass {
    }

    @ConditionalOnMissingClass("java.lang.String")
    static class TestConfigWithExistingClass {
    }

    @ConditionalOnMissingBean(String.class)
    static class TestConfigWithMissingBean {
    }

    @ConditionalOnProperty(name = "app.feature.enabled", havingValue = "true")
    static class TestConfigWithPropertyTrue {
    }

    @ConditionalOnProperty(name = "app.feature.enabled", havingValue = "false")
    static class TestConfigWithPropertyFalse {
    }

    @ConditionalOnBean(String.class)
    static class TestConfigWithBean {
    }

    @ConditionalOnBean(Integer.class)
    static class TestConfigWithoutBean {
    }
}
