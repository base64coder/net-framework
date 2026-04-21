package com.dtc.core.bootstrap.ioc;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.google.inject.Module;

@DisplayName("验证模块测试")
public class ValidationModuleTest {

    @Test
    @DisplayName("测试验证模块配置")
    void testValidationModuleConfiguration() {
        ValidationModule module = new ValidationModule();
        assertNotNull(module);
        assertDoesNotThrow(() -> assertTrue(module instanceof Module));
    }
}
