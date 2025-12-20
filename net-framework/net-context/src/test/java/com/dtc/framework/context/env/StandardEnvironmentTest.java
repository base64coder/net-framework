package com.dtc.framework.context.env;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * StandardEnvironment 测试
 */
class StandardEnvironmentTest {

    private StandardEnvironment environment;

    @BeforeEach
    void setUp() {
        environment = new StandardEnvironment();
    }

    @Test
    void testGetProperty() {
        // 设置系统属性
        System.setProperty("test.key", "test.value");
        
        try {
            String value = environment.getProperty("test.key");
            assertEquals("test.value", value);
        } finally {
            System.clearProperty("test.key");
        }
    }

    @Test
    void testGetPropertyWithDefault() {
        String value = environment.getProperty("nonexistent.key", "default.value");
        assertEquals("default.value", value);
    }

    @Test
    void testGetPropertyAsType() {
        System.setProperty("test.int", "123");
        
        try {
            Integer value = environment.getProperty("test.int", Integer.class);
            assertEquals(123, value);
        } finally {
            System.clearProperty("test.int");
        }
    }

    @Test
    void testContainsProperty() {
        System.setProperty("test.contains", "value");
        
        try {
            assertTrue(environment.containsProperty("test.contains"));
            assertFalse(environment.containsProperty("nonexistent"));
        } finally {
            System.clearProperty("test.contains");
        }
    }

    @Test
    void testResolvePlaceholders() {
        System.setProperty("app.name", "TestApp");
        
        try {
            String resolved = environment.resolvePlaceholders("${app.name}");
            assertEquals("TestApp", resolved);
        } finally {
            System.clearProperty("app.name");
        }
    }

    @Test
    void testResolvePlaceholdersWithDefault() {
        String resolved = environment.resolvePlaceholders("${nonexistent:defaultValue}");
        assertEquals("defaultValue", resolved);
    }
}

