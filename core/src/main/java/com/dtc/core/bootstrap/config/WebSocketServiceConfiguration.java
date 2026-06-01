package com.dtc.core.bootstrap.config;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.annotations.Component;
import com.dtc.framework.annotations.ConfigurationProperties;
import com.dtc.framework.annotations.RefreshScope;

/**
 * WebSocket 服务配置
 * 
 * @ConfigurationProperties(prefix = "dtc.services.websocket")
 */
@RefreshScope
@ConfigurationProperties(prefix = "dtc.services.websocket")
@Component
public class WebSocketServiceConfiguration {
    
    private int port = 8082;
    private String host = "0.0.0.0";
    private boolean enabled = true;
    private int maxFrameSize = 65536;
    private int pingInterval = 30;
    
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
    
    public int getMaxFrameSize() {
        return maxFrameSize;
    }
    
    public void setMaxFrameSize(int maxFrameSize) {
        this.maxFrameSize = maxFrameSize;
    }
    
    public int getPingInterval() {
        return pingInterval;
    }
    
    public void setPingInterval(int pingInterval) {
        this.pingInterval = pingInterval;
    }
}
