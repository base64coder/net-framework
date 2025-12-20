package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.annotations.ioc.Value;
import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.context.AnnotationConfigApplicationContext;

/**
 * @Value 注解注入测试
 */
class ValueInjectionTest {
    
    @Test
    void testValueInjection() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.register(TestService.class);
        context.refresh();
        
        TestService service = context.getBean(TestService.class);
        assertNotNull(service);
        
        // 验证 @Value 注入（从 application.yml 或默认值）
        // 如果配置文件中存在，使用配置文件的值；否则使用默认值
        String appName = service.getAppName();
        int serverPort = service.getServerPort();
        
        // 验证值不为 null（如果配置文件存在）
        // 或者验证默认值（如果配置文件不存在）
        assertNotNull(appName, "App name should not be null");
        assertTrue(serverPort > 0, "Server port should be > 0");
    }
    
    @Test
    void testValueWithDefault() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.register(TestServiceWithDefault.class);
        context.refresh();
        
        TestServiceWithDefault service = context.getBean(TestServiceWithDefault.class);
        assertNotNull(service);
        
        // 验证默认值
        assertEquals(9999, service.getDefaultPort());
    }
    
    /**
     * 测试服务类 - 使用 @Value 注入
     */
    @Component
    static class TestService {
        
        @Value("${app.name}")
        private String appName;
        
        @Value("${server.port}")
        private int serverPort;
        
        public String getAppName() {
            return appName;
        }
        
        public int getServerPort() {
            return serverPort;
        }
    }
    
    /**
     * 测试服务类 - 使用 @Value 带默认值
     */
    @Component
    static class TestServiceWithDefault {
        
        @Value("${dtc.services.tcp.port:9999}")
        private int defaultPort;
        
        public int getDefaultPort() {
            return defaultPort;
        }
    }
}
