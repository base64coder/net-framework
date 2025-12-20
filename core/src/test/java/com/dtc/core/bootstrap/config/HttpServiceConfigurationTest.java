package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.framework.context.AnnotationConfigApplicationContext;

/**
 * HttpServiceConfiguration 测试
 */
class HttpServiceConfigurationTest {
    
    @Test
    void testHttpServiceConfigurationBinding() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.register(HttpServiceConfiguration.class);
        context.refresh();
        
        HttpServiceConfiguration config = context.getBean(HttpServiceConfiguration.class);
        assertNotNull(config);
        
        // 验证默认值
        assertEquals(8080, config.getPort());
        assertEquals("0.0.0.0", config.getHost());
        assertTrue(config.isEnabled());
        assertEquals(1000, config.getMaxConnections());
        assertTrue(config.isCorsEnabled());
    }
}
