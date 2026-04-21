package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.dtc.core.bootstrap.ioc.GuiceApplicationContexts;
import com.dtc.framework.context.ApplicationContext;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

class HttpServiceConfigurationTest {

    @Test
    void testHttpServiceConfigurationBinding() {
        ApplicationContext context = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
                bind(HttpServiceConfiguration.class).in(Singleton.class);
            }
        });

        HttpServiceConfiguration config = context.getBean(HttpServiceConfiguration.class);
        assertNotNull(config);

        assertEquals(8080, config.getPort());
        assertEquals("0.0.0.0", config.getHost());
        assertTrue(config.isEnabled());
        assertEquals(1000, config.getMaxConnections());
        assertTrue(config.isCorsEnabled());
    }
}
