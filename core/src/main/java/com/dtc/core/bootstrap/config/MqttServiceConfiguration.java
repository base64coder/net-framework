package com.dtc.core.bootstrap.config;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.annotations.Component;
import com.dtc.framework.annotations.ConfigurationProperties;
import com.dtc.framework.annotations.RefreshScope;

/**
 * MQTT 服务配置
 * 
 * @ConfigurationProperties(prefix = "dtc.services.mqtt")
 */
@RefreshScope
@ConfigurationProperties(prefix = "dtc.services.mqtt")
@Component
public class MqttServiceConfiguration {
    
    private int port = 1883;
    private String host = "0.0.0.0";
    private boolean enabled = true;
    private int maxMessageSize = 268435456;
    private int keepAlive = 60;
    
    public int getPort() {
        return port;
    }
    
    public void setPort(int port) {
        this.port = port;
    }
    
    @NotNull
    public String getHost() {
        return host;
    }
    
    public void setHost(@NotNull String host) {
        this.host = host;
    }
    
    public boolean isEnabled() {
        return enabled;
    }
    
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
    
    public int getMaxMessageSize() {
        return maxMessageSize;
    }
    
    public void setMaxMessageSize(int maxMessageSize) {
        this.maxMessageSize = maxMessageSize;
    }
    
    public int getKeepAlive() {
        return keepAlive;
    }
    
    public void setKeepAlive(int keepAlive) {
        this.keepAlive = keepAlive;
    }
}
