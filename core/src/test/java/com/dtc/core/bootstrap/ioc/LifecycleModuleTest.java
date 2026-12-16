package com.dtc.core.bootstrap.ioc;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.lifecycle.LifecycleManager;
import com.google.inject.Guice;

@DisplayName("生命周期模块测试")
public class LifecycleModuleTest {

    @Test
    @DisplayName("测试生命周期模块配置")
    void testLifecycleModuleConfiguration() {
        LifecycleModule module = new LifecycleModule();
        assertNotNull(module);

        assertDoesNotThrow(() -> {
            LifecycleManager manager = Guice.createInjector(module).getInstance(LifecycleManager.class);
            assertNotNull(manager);
        });
    }
}
