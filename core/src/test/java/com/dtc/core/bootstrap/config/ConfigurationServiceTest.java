package com.dtc.core.bootstrap.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * ConfigurationService 测试
 */
class ConfigurationServiceTest {

    private ConfigurationService configurationService;

    @Mock
    private ServerConfiguration serverConfiguration;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(serverConfiguration.getServerName()).thenReturn("test-server");
        configurationService = new ConfigurationService(serverConfiguration, new ConfigurationRefreshRegistry(), false);
    }

    @Test
    void testGetServerConfiguration() {
        ServerConfiguration config = configurationService.getServerConfiguration();
        assertSame(serverConfiguration, config);
    }

    @Test
    void testGetConfiguration() {
        configurationService.setConfiguration("key1", "value1");
        
        String value = configurationService.getConfiguration("key1");
        assertEquals("value1", value);
    }

    @Test
    void testGetConfigurationWithDefault() {
        String value = configurationService.getConfiguration("nonexistent", "default");
        assertEquals("default", value);
    }

    @Test
    void testGetConfigurationReturnsNull() {
        String value = configurationService.getConfiguration("nonexistent");
        assertNull(value);
    }

    @Test
    void testSetConfiguration() {
        configurationService.setConfiguration("key1", "value1");
        
        String value = configurationService.getConfiguration("key1");
        assertEquals("value1", value);
    }

    @Test
    void testRemoveConfiguration() {
        configurationService.setConfiguration("key1", "value1");
        configurationService.removeConfiguration("key1");
        
        String value = configurationService.getConfiguration("key1");
        assertNull(value);
    }

    @Test
    void testGetAllConfiguration() {
        configurationService.setConfiguration("key1", "value1");
        configurationService.setConfiguration("key2", "value2");
        
        Map<String, String> all = configurationService.getAllConfiguration();
        
        assertEquals(2, all.size());
        assertEquals("value1", all.get("key1"));
        assertEquals("value2", all.get("key2"));
    }

    @Test
    void toEnvironmentVariableNameConvertsDotsAndHyphens() {
        assertEquals(
                "DTC_SERVICES_TCP_KEEP_ALIVE",
                ConfigurationService.toEnvironmentVariableName("dtc.services.tcp.keep-alive"));
        assertEquals("DTC_SERVICES_TCP_PORT", ConfigurationService.toEnvironmentVariableName("dtc.services.tcp.port"));
    }

    @Test
    void testGetAllConfigurationReturnsCopy() {
        configurationService.setConfiguration("key1", "value1");
        
        Map<String, String> all1 = configurationService.getAllConfiguration();
        Map<String, String> all2 = configurationService.getAllConfiguration();
        
        // 应该返回不同的实例
        assertNotSame(all1, all2);
    }
}

