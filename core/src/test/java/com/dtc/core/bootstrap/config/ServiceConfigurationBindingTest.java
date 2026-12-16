package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 绑定各协议 {@code @ConfigurationProperties} POJO，覆盖 getter/setter 与 binder 路径。
 */
class ServiceConfigurationBindingTest {

    private ConfigurationService configurationService;

    @BeforeEach
    void setUp() {
        configurationService = new ConfigurationService(
                ServerConfiguration.builder().serverName("svc").build(),
                new ConfigurationRefreshRegistry(),
                false);
        configurationService.setConfiguration("dtc.services.mqtt.port", "11883");
        configurationService.setConfiguration("dtc.services.mqtt.max-message-size", "1024");
        configurationService.setConfiguration("dtc.services.websocket.port", "9081");
        configurationService.setConfiguration("dtc.services.websocket.max-frame-size", "4096");
        configurationService.setConfiguration("dtc.services.udp.port", "9997");
        configurationService.setConfiguration("dtc.services.custom.port", "9998");
        configurationService.setConfiguration("dtc.services.custom.protocol-name", "MyProto");
    }

    @Test
    void bindAllProtocolServiceConfigurations() {
        MqttServiceConfiguration mqtt = ConfigurationPropertiesBinder.bind(configurationService, MqttServiceConfiguration.class);
        assertEquals(11883, mqtt.getPort());
        assertEquals(1024, mqtt.getMaxMessageSize());

        WebSocketServiceConfiguration ws = ConfigurationPropertiesBinder.bind(configurationService, WebSocketServiceConfiguration.class);
        assertEquals(9081, ws.getPort());
        assertEquals(4096, ws.getMaxFrameSize());

        UdpServiceConfiguration udp = ConfigurationPropertiesBinder.bind(configurationService, UdpServiceConfiguration.class);
        assertEquals(9997, udp.getPort());

        CustomServiceConfiguration custom = ConfigurationPropertiesBinder.bind(configurationService, CustomServiceConfiguration.class);
        assertEquals(9998, custom.getPort());
        assertEquals("MyProto", custom.getProtocolName());

        TcpServiceConfiguration tcp = new TcpServiceConfiguration();
        tcp.setHost("1.2.3.4");
        tcp.setEnabled(true);
        assertTrue(tcp.isEnabled());
        assertEquals("1.2.3.4", tcp.getHost());
    }
}
