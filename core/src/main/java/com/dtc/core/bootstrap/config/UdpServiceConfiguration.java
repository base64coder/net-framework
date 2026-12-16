package com.dtc.core.bootstrap.config;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.annotations.Component;
import com.dtc.framework.annotations.ConfigurationProperties;
import com.dtc.framework.annotations.RefreshScope;

/**
 * UDP 服务配置
 * 
 * @ConfigurationProperties(prefix = "dtc.services.udp")
 */
@RefreshScope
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
