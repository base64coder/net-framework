package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@code @Value("${...}")} 等价能力：{@link ConfigurationExpressions} + Guice {@code @Provides} 显式绑定。
 */
class ValueInjectionTest {

    @Test
    @DisplayName("从 YAML 解析占位符（与 profile 装载顺序一致）")
    void resolvesPlaceholderFromYaml() {
        String previousProfile = System.getProperty("app.profile");
        try {
            System.setProperty("app.profile", "dev");
            ServerConfiguration serverConfiguration = ServerConfiguration.builder()
                    .serverName("test-server")
                    .configFolder("target/test-config-nonexistent-xyz")
                    .build();
            ConfigurationService cs = new ConfigurationService(serverConfiguration, new ConfigurationRefreshRegistry(), true);

            assertEquals("network-service",
                    ConfigurationExpressions.resolveRequiredString(cs, "${app.name}"));
            assertEquals(8081, ConfigurationExpressions.resolveInt(cs, "${server.port:0}"));
        } finally {
            if (previousProfile == null) {
                System.clearProperty("app.profile");
            } else {
                System.setProperty("app.profile", previousProfile);
            }
        }
    }

    @Test
    @DisplayName("占位符默认值与 setConfiguration 覆盖")
    void placeholderDefaultAndExplicitKey() {
        ServerConfiguration serverConfiguration = ServerConfiguration.builder()
                .serverName("unit")
                .configFolder("target/absent")
                .build();
        ConfigurationService cs = new ConfigurationService(serverConfiguration, new ConfigurationRefreshRegistry(), false);
        cs.setConfiguration("my.key", "v1");

        assertEquals("v1", ConfigurationExpressions.resolvePlaceholder(cs, "${my.key}"));
        assertEquals("fallback", ConfigurationExpressions.resolvePlaceholder(cs, "${missing:fallback}"));
    }
}
