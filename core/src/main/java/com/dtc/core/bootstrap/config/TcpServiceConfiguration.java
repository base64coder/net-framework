package com.dtc.core.bootstrap.config;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.annotations.Component;
import com.dtc.framework.annotations.ConfigurationProperties;
import com.dtc.framework.annotations.RefreshScope;

/**
 * TCP 服务配置
 * 
 * 通过 @ConfigurationProperties 自动绑定配置文件中的 TCP 服务配置。
 * 
 * 配置示例（application.yml）：
 * <pre>
 * dtc:
 *   services:
 *     tcp:
 *       port: 9999
 *       host: 0.0.0.0
 *       enabled: true
 *       keep-alive: true
 *       tcp-nodelay: true
 * </pre>
 * 
 * 使用方式：
 * <pre>
 * &#64;Inject
 * private TcpServiceConfiguration tcpConfig;
 * 
 * int port = tcpConfig.getPort();
 * boolean keepAlive = tcpConfig.isKeepAlive();
 * </pre>
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@RefreshScope
@ConfigurationProperties(prefix = "dtc.services.tcp")
@Component
public class TcpServiceConfiguration {
    
    private int port = 9999;
    private String host = "0.0.0.0";
    private boolean enabled = true;
    private boolean keepAlive = true;
    private boolean tcpNoDelay = true;
    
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
    
    public boolean isKeepAlive() {
        return keepAlive;
    }
    
    public void setKeepAlive(boolean keepAlive) {
        this.keepAlive = keepAlive;
    }
    
    public boolean isTcpNoDelay() {
        return tcpNoDelay;
    }
    
    public void setTcpNoDelay(boolean tcpNoDelay) {
        this.tcpNoDelay = tcpNoDelay;
    }
}
