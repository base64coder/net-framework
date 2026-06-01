package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConfigurationExpressionsTest {

    private ConfigurationService configurationService;

    @BeforeEach
    void setUp() {
        configurationService = new ConfigurationService(
                ServerConfiguration.builder().serverName("expr-test").build(),
                new ConfigurationRefreshRegistry(),
                false);
    }

    @Test
    void nonPlaceholderReturnedAsIs() {
        assertEquals("literal", ConfigurationExpressions.resolvePlaceholder(configurationService, "literal"));
    }

    @Test
    void resolvePlaceholderWithDefault() {
        assertEquals("fallback", ConfigurationExpressions.resolvePlaceholder(configurationService, "${missing:fallback}"));
    }

    @Test
    void resolveRequiredStringThrowsWhenMissing() {
        assertThrows(IllegalArgumentException.class,
                () -> ConfigurationExpressions.resolveRequiredString(configurationService, "${missing}"));
    }

    @Test
    void resolveIntThrowsWhenMissing() {
        assertThrows(IllegalArgumentException.class,
                () -> ConfigurationExpressions.resolveInt(configurationService, "${missing}"));
    }

    @Test
    void resolveIntParsesValue() {
        configurationService.setConfiguration("port", "9090");
        assertEquals(9090, ConfigurationExpressions.resolveInt(configurationService, "${port}"));
    }
}
