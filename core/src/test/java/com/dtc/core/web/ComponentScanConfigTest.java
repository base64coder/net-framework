package com.dtc.core.web;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.dtc.annotations.context.ComponentScan;
import com.dtc.framework.beans.annotation.Configuration;
import com.dtc.framework.context.AnnotationConfigApplicationContext;

/**
 * ComponentScanConfig 测试
 */
class ComponentScanConfigTest {
    
    private AnnotationConfigApplicationContext applicationContext;
    
    @BeforeEach
    void setUp() {
        applicationContext = new AnnotationConfigApplicationContext();
    }
    
    @Test
    void testExtractComponentScan_WithBasePackages() {
        // 注册配置类
        applicationContext.register(TestConfigWithPackages.class);
        applicationContext.refresh();
        
        // 创建配置提取器
        ComponentScanConfig config = new ComponentScanConfig(applicationContext);
        
        // 验证
        List<String> basePackages = config.getBasePackages();
        assertFalse(basePackages.isEmpty());
        assertTrue(basePackages.contains("com.example"));
        assertTrue(basePackages.contains("com.test"));
    }
    
    @Test
    void testExtractComponentScan_WithBasePackageClasses() {
        // 注册配置类
        applicationContext.register(TestConfigWithClasses.class);
        applicationContext.refresh();
        
        // 创建配置提取器
        ComponentScanConfig config = new ComponentScanConfig(applicationContext);
        
        // 验证
        List<String> basePackages = config.getBasePackages();
        assertFalse(basePackages.isEmpty());
        // 应该包含 TestConfigWithClasses 所在的包
        assertTrue(basePackages.contains("com.dtc.core.web"));
    }
    
    @Test
    void testExtractComponentScan_DefaultPackage() {
        // 注册配置类（没有指定 basePackages）
        applicationContext.register(TestConfigDefault.class);
        applicationContext.refresh();
        
        // 创建配置提取器
        ComponentScanConfig config = new ComponentScanConfig(applicationContext);
        
        // 验证（应该使用配置类所在的包）
        List<String> basePackages = config.getBasePackages();
        assertFalse(basePackages.isEmpty());
        assertTrue(basePackages.contains("com.dtc.core.web"));
    }
    
    @Test
    void testExtractComponentScan_NoConfig() {
        // 不注册任何配置类
        applicationContext.refresh();
        
        // 创建配置提取器
        ComponentScanConfig config = new ComponentScanConfig(applicationContext);
        
        // 验证（应该使用默认值 "com"）
        String firstPackage = config.getFirstBasePackage();
        assertEquals("com", firstPackage);
    }
    
    /**
     * 测试配置类 - 使用 basePackages
     */
    @Configuration
    @ComponentScan(basePackages = {"com.example", "com.test"})
    public static class TestConfigWithPackages {
    }
    
    /**
     * 测试配置类 - 使用 basePackageClasses
     */
    @Configuration
    @ComponentScan(basePackageClasses = {ComponentScanConfigTest.class})
    public static class TestConfigWithClasses {
    }
    
    /**
     * 测试配置类 - 使用默认包
     */
    @Configuration
    @ComponentScan
    public static class TestConfigDefault {
    }
}
