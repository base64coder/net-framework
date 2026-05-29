package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.dtc.core.bootstrap.ioc.ConfigurationModule;
import com.dtc.core.bootstrap.ioc.GuiceApplicationContexts;
import com.dtc.core.bootstrap.ioc.ServiceConfigurationModule;
import com.dtc.framework.context.ApplicationContext;

class HttpServiceConfigurationTest {

    @Test
    void testHttpServiceConfigurationBindingFromClasspathYaml() {
        String previousProfile = System.getProperty("app.profile");
        try {
            System.setProperty("app.profile", "dev");
            ServerConfiguration serverConfiguration = ServerConfiguration.builder()
                    .serverName("test-server")
                    .configFolder("target/test-config-nonexistent-xyz")
                    .build();

            ApplicationContext context = GuiceApplicationContexts.create(
                    new ConfigurationModule(serverConfiguration),
                    new ServiceConfigurationModule());

            HttpServiceConfiguration config = context.getBean(HttpServiceConfiguration.class);
            assertNotNull(config);

            assertEquals(8080, config.getPort());
            assertEquals("0.0.0.0", config.getHost());
            assertFalse(config.isEnabled());
            assertEquals(1000, config.getMaxConnections());
            assertTrue(config.isCorsEnabled());

            TcpServiceConfiguration tcp = context.getBean(TcpServiceConfiguration.class);
            assertEquals(9999, tcp.getPort());
            assertTrue(tcp.isKeepAlive());
        } finally {
            if (previousProfile == null) {
                System.clearProperty("app.profile");
            } else {
                System.setProperty("app.profile", previousProfile);
            }
        }
    }
}
