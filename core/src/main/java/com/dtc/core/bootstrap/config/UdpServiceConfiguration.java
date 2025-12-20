package com.dtc.core.bootstrap.config;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.beans.annotation.ConfigurationProperties;

/**
 * UDP 服务配置
 * 
 * @ConfigurationProperties(prefix = "dtc.services.udp")
 */
@ConfigurationProperties(prefix = "dtc.services.udp")
@Component
public class UdpServiceConfiguration {
    
    private int port = 9997;
    private String host = "0.0.0.0";
    private boolean enabled = true;
    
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
}
