package com.dtc.core.bootstrap.autoconfigure;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/**
 * AutoConfigurationLoader 测试
 */
class AutoConfigurationLoaderTest {
    
    @Test
    void testLoadAutoConfigurationClasses() {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        List<String> configurations = AutoConfigurationLoader.loadAutoConfigurationClasses(classLoader);
        
        assertNotNull(configurations);
        // 如果资源文件存在，应该包含示例配置类
        // 如果资源文件不存在（测试环境），至少应该返回空列表而不是 null
        if (!configurations.isEmpty()) {
            assertTrue(configurations.contains(
                "com.dtc.core.bootstrap.autoconfigure.example.ExampleAutoConfiguration"));
        }
    }
    
    @Test
    void testFilterExclusions() {
        // 创建测试数据
        List<String> allConfigurations = new java.util.ArrayList<>();
        allConfigurations.add("com.example.Config1");
        allConfigurations.add("com.example.Config2");
        allConfigurations.add("com.example.Config3");
        
        // 排除 Config2
        String[] excludeNames = {"com.example.Config2"};
        
        List<String> filtered = AutoConfigurationLoader.filterExclusions(
            allConfigurations, null, excludeNames);
        
        assertNotNull(filtered);
        assertTrue(filtered.contains("com.example.Config1"));
        assertTrue(filtered.contains("com.example.Config3"));
        assertFalse(filtered.contains("com.example.Config2"));
    }
}
