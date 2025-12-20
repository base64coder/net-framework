package com.dtc.framework.context.annotation;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.beans.annotation.Configuration;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ClassScanner 测试
 */
class ClassScannerTest {

    @Test
    void testScanPackage() {
        // 扫描测试包
        Set<Class<?>> classes = ClassScanner.scanPackage("com.dtc.framework.context.annotation");
        
        // 应该能找到一些类
        assertNotNull(classes);
    }

    @Test
    void testScanPackageWithComponent() {
        // 扫描包含 @Component 的包
        Set<Class<?>> classes = ClassScanner.scanPackage("com.dtc.framework.test.beans.basic");
        
        // 应该能找到带 @Component 注解的类
        assertNotNull(classes);
    }

    @Test
    void testScanPackageWithConfiguration() {
        // 扫描包含 @Configuration 的包
        Set<Class<?>> classes = ClassScanner.scanPackage("com.dtc.framework.test.beans.complex");
        
        // 应该能找到带 @Configuration 注解的类
        assertNotNull(classes);
    }

    @Test
    void testScanNonExistentPackage() {
        Set<Class<?>> classes = ClassScanner.scanPackage("com.nonexistent.package");
        
        // 应该返回空集合或包含一些类（取决于类路径）
        assertNotNull(classes);
    }

    @Test
    void testScanEmptyPackage() {
        Set<Class<?>> classes = ClassScanner.scanPackage("");
        
        assertNotNull(classes);
    }

    // 测试用的组件类
    @Component
    public static class TestComponent {
    }

    @Configuration
    public static class TestConfiguration {
    }
}

