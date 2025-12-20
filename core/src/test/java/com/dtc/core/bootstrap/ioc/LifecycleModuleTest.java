package com.dtc.core.bootstrap.ioc;

import com.dtc.framework.context.AnnotationConfigApplicationContext;
import com.dtc.framework.context.ApplicationContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 生命周期模块测试
 */
@DisplayName("生命周期模块测试")
public class LifecycleModuleTest {

    @Test
    @DisplayName("测试生命周期模块配置")
    void testLifecycleModuleConfiguration() {
        LifecycleModule module = new LifecycleModule();
        
        assertNotNull(module);
        
        assertDoesNotThrow(() -> {
            ApplicationContext context = new AnnotationConfigApplicationContext(module);
            assertNotNull(context);
        });
    }
}
