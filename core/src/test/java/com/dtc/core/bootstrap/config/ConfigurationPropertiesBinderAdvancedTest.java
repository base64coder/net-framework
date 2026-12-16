package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.dtc.framework.annotations.ConfigurationProperties;

class ConfigurationPropertiesBinderAdvancedTest {

    private ConfigurationService configurationService;

    @BeforeEach
    void setUp() {
        configurationService = new ConfigurationService(
                ServerConfiguration.builder().serverName("adv").build(),
                new ConfigurationRefreshRegistry(),
                false);
    }

    @Test
    void bindNumericTypes() {
        configurationService.setConfiguration("test.bind.timeout", "3600");
        configurationService.setConfiguration("test.bind.ratio", "1.5");
        configurationService.setConfiguration("test.bind.rate", "0.25");

        NumericBindConfig config = ConfigurationPropertiesBinder.bind(configurationService, NumericBindConfig.class);
        assertEquals(3600L, config.getTimeout());
        assertEquals(1.5d, config.getRatio(), 0.0001);
        assertEquals(0.25f, config.getRate(), 0.0001f);
    }

    @Test
    void rebindWithExplicitPrefix() {
        configurationService.setConfiguration("custom.prefix.value", "a");
        NumericBindConfig instance = new NumericBindConfig();
        ConfigurationPropertiesBinder.rebind(configurationService, instance, NumericBindConfig.class, "custom.prefix");
        assertEquals(0L, instance.getTimeout());
    }

    @Test
    void unsupportedPropertyTypeThrows() {
        configurationService.setConfiguration("test.bad.flag", "x");
        assertThrows(IllegalArgumentException.class,
                () -> ConfigurationPropertiesBinder.bind(configurationService, UnsupportedBindConfig.class));
    }

    @ConfigurationProperties(prefix = "test.bind")
    static class NumericBindConfig {
        private long timeout;
        private double ratio;
        private float rate;

        public long getTimeout() {
            return timeout;
        }

        public void setTimeout(long timeout) {
            this.timeout = timeout;
        }

        public double getRatio() {
            return ratio;
        }

        public void setRatio(double ratio) {
            this.ratio = ratio;
        }

        public float getRate() {
            return rate;
        }

        public void setRate(float rate) {
            this.rate = rate;
        }
    }

    @ConfigurationProperties(prefix = "test.bad")
    static class UnsupportedBindConfig {
        private java.util.List<String> flag;

        public java.util.List<String> getFlag() {
            return flag;
        }

        public void setFlag(java.util.List<String> flag) {
            this.flag = flag;
        }
    }
}
