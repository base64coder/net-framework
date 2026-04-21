package com.dtc.core.bootstrap.ioc;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.diagnostic.DiagnosticService;
import com.dtc.core.diagnostic.HealthChecker;
import com.google.inject.Guice;

@DisplayName("诊断模块测试")
public class DiagnosticModuleTest {

    @Test
    @DisplayName("测试诊断模块配置")
    void testDiagnosticModuleConfiguration() {
        DiagnosticModule module = new DiagnosticModule();
        assertNotNull(module);

        assertDoesNotThrow(() -> {
            var injector = Guice.createInjector(module);
            assertNotNull(injector.getInstance(DiagnosticService.class));
            assertNotNull(injector.getInstance(HealthChecker.class));
        });
    }
}
