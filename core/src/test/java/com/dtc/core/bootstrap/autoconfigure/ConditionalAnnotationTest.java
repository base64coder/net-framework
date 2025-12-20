package com.dtc.core.bootstrap.autoconfigure;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.dtc.framework.beans.annotation.ConditionalOnBean;
import com.dtc.framework.beans.annotation.ConditionalOnClass;
import com.dtc.framework.beans.annotation.ConditionalOnMissingBean;
import com.dtc.framework.beans.annotation.ConditionalOnMissingClass;
import com.dtc.framework.beans.annotation.ConditionalOnProperty;
import com.dtc.framework.context.AnnotationConfigApplicationContext;

/**
 * 条件注解测试
 */
class ConditionalAnnotationTest {
    
    private AnnotationConfigApplicationContext applicationContext;
    private AutoConfigurationSelector selector;
    
    @BeforeEach
    void setUp() {
        applicationContext = new AnnotationConfigApplicationContext();
        selector = new AutoConfigurationSelector(applicationContext);
    }
    
    @Test
    void testConditionalOnClass() {
        // 测试类存在的情况
        List<String> configs1 = selector.selectAutoConfigurations(
            Collections.singletonList(TestConfigWithClass.class.getName()));
        assertTrue(configs1.size() > 0, "应该包含 TestConfigWithClass");
        
        // 测试类不存在的情况
        List<String> configs2 = selector.selectAutoConfigurations(
            Collections.singletonList(TestConfigWithNonExistentClass.class.getName()));
        assertTrue(configs2.isEmpty(), "不应该包含 TestConfigWithNonExistentClass");
    }
    
    @Test
    void testConditionalOnMissingClass() {
        // 测试类不存在的情况（应该匹配）
        List<String> configs1 = selector.selectAutoConfigurations(
            Collections.singletonList(TestConfigWithMissingClass.class.getName()));
        assertTrue(configs1.size() > 0, "应该包含 TestConfigWithMissingClass");
        
        // 测试类存在的情况（不应该匹配）
        List<String> configs2 = selector.selectAutoConfigurations(
            Collections.singletonList(TestConfigWithExistingClass.class.getName()));
        assertTrue(configs2.isEmpty(), "不应该包含 TestConfigWithExistingClass");
    }
    
    @Test
    void testConditionalOnMissingBean() {
        // 测试 Bean 不存在的情况（应该匹配）
        List<String> configs = selector.selectAutoConfigurations(
            Collections.singletonList(TestConfigWithMissingBean.class.getName()));
        assertTrue(configs.size() > 0, "应该包含 TestConfigWithMissingBean");
    }
    
    @Test
    void testConditionalOnProperty() {
        // 使用系统属性设置
        String originalValue = System.getProperty("app.feature.enabled");
        try {
            System.setProperty("app.feature.enabled", "true");
            
            // 测试属性存在且值匹配
            List<String> configs1 = selector.selectAutoConfigurations(
                Collections.singletonList(TestConfigWithPropertyTrue.class.getName()));
            assertTrue(configs1.size() > 0, "应该包含 TestConfigWithPropertyTrue");
            
            // 测试属性值不匹配
            List<String> configs2 = selector.selectAutoConfigurations(
                Collections.singletonList(TestConfigWithPropertyFalse.class.getName()));
            assertTrue(configs2.isEmpty(), "不应该包含 TestConfigWithPropertyFalse");
        } finally {
            // 恢复原始值
            if (originalValue != null) {
                System.setProperty("app.feature.enabled", originalValue);
            } else {
                System.clearProperty("app.feature.enabled");
            }
        }
    }
    
    @Test
    void testConditionalOnBean() {
        // 先注册一个 Bean
        applicationContext.register(String.class);
        applicationContext.refresh();
        
        // 测试 Bean 存在的情况（应该匹配）
        List<String> configs1 = selector.selectAutoConfigurations(
            Collections.singletonList(TestConfigWithBean.class.getName()));
        assertTrue(configs1.size() > 0, "应该包含 TestConfigWithBean");
        
        // 测试 Bean 不存在的情况（不应该匹配）
        List<String> configs2 = selector.selectAutoConfigurations(
            Collections.singletonList(TestConfigWithoutBean.class.getName()));
        assertTrue(configs2.isEmpty(), "不应该包含 TestConfigWithoutBean");
    }
    
    // 测试配置类
    @ConditionalOnClass("java.lang.String")
    static class TestConfigWithClass {}
    
    @ConditionalOnClass("com.nonexistent.NonExistentClass")
    static class TestConfigWithNonExistentClass {}
    
    @ConditionalOnMissingClass("com.nonexistent.NonExistentClass")
    static class TestConfigWithMissingClass {}
    
    @ConditionalOnMissingClass("java.lang.String")
    static class TestConfigWithExistingClass {}
    
    @ConditionalOnMissingBean(String.class)
    static class TestConfigWithMissingBean {}
    
    @ConditionalOnProperty(name = "app.feature.enabled", havingValue = "true")
    static class TestConfigWithPropertyTrue {}
    
    @ConditionalOnProperty(name = "app.feature.enabled", havingValue = "false")
    static class TestConfigWithPropertyFalse {}
    
    @ConditionalOnBean(String.class)
    static class TestConfigWithBean {}
    
    @ConditionalOnBean(Integer.class)
    static class TestConfigWithoutBean {}
}
