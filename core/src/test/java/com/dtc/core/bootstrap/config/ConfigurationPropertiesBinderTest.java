package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConfigurationPropertiesBinderTest {

    private ConfigurationService configurationService;

    @BeforeEach
    void setUp() {
        configurationService = new ConfigurationService(
                ServerConfiguration.builder().serverName("binder-test").build(),
                new ConfigurationRefreshRegistry(),
                false);
    }

    @Test
    void bindTcpServiceConfiguration() {
        configurationService.setConfiguration("dtc.services.tcp.port", "7777");
        configurationService.setConfiguration("dtc.services.tcp.host", "127.0.0.1");
        configurationService.setConfiguration("dtc.services.tcp.enabled", "false");
        configurationService.setConfiguration("dtc.services.tcp.keepAlive", "false");
        configurationService.setConfiguration("dtc.services.tcp.tcpNoDelay", "false");

        TcpServiceConfiguration tcp = ConfigurationPropertiesBinder.bind(configurationService, TcpServiceConfiguration.class);
        assertEquals(7777, tcp.getPort());
        assertEquals("127.0.0.1", tcp.getHost());
        assertEquals("false", configurationService.getConfiguration("dtc.services.tcp.enabled"));
        assertEquals(false, tcp.isEnabled());
        assertEquals(false, tcp.isKeepAlive());
        assertEquals(false, tcp.isTcpNoDelay());
    }

    @Test
    void rebindUpdatesExistingInstance() {
        configurationService.setConfiguration("dtc.services.tcp.port", "1000");
        TcpServiceConfiguration tcp = ConfigurationPropertiesBinder.bind(configurationService, TcpServiceConfiguration.class);
        configurationService.setConfiguration("dtc.services.tcp.port", "2000");
        ConfigurationPropertiesBinder.rebind(configurationService, tcp, TcpServiceConfiguration.class);
        assertEquals(2000, tcp.getPort());
    }

    @Test
    void bindUnquotedStringStripsQuotes() {
        configurationService.setConfiguration("dtc.services.tcp.host", "\"quoted-host\"");
        TcpServiceConfiguration tcp = ConfigurationPropertiesBinder.bind(configurationService, TcpServiceConfiguration.class);
        assertEquals("quoted-host", tcp.getHost());
    }

    @Test
    void bindMissingAnnotationThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> ConfigurationPropertiesBinder.bind(configurationService, String.class));
    }

    @Test
    void bindInvalidIntThrows() {
        configurationService.setConfiguration("dtc.services.tcp.port", "not-a-number");
        assertThrows(IllegalArgumentException.class,
                () -> ConfigurationPropertiesBinder.bind(configurationService, TcpServiceConfiguration.class));
    }

    @Test
    void toKebabCaseConvertsCamelCase() {
        assertEquals("tcp-no-delay", ConfigurationPropertiesBinder.toKebabCase("tcpNoDelay"));
        assertEquals("port", ConfigurationPropertiesBinder.toKebabCase("port"));
    }
}
