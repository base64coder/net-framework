package com.dtc.core.bootstrap.config;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.annotations.Component;
import com.dtc.framework.annotations.ConfigurationProperties;
import com.dtc.framework.annotations.RefreshScope;

/**
 * Custom 服务配置
 * 
 * @ConfigurationProperties(prefix = "dtc.services.custom")
 */
@RefreshScope
@ConfigurationProperties(prefix = "dtc.services.custom")
@Component
public class CustomServiceConfiguration {
    
    private int port = 9998;
    private String host = "0.0.0.0";
    private boolean enabled = true;
    private String protocolName = "CustomProtocol";
    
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
    
    @NotNull
    public String getProtocolName() {
        return protocolName;
    }
    
    public void setProtocolName(@NotNull String protocolName) {
        this.protocolName = protocolName;
    }
}
