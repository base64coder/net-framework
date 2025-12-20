package com.dtc.core.bootstrap.config;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.beans.annotation.Component;
import com.dtc.framework.beans.annotation.ConfigurationProperties;

/**
 * HTTP 服务配置
 * 
 * 通过 @ConfigurationProperties 自动绑定配置文件中的 HTTP 服务配置。
 * 
 * 配置示例（application.yml）：
 * <pre>
 * dtc:
 *   services:
 *     http:
 *       port: 8080
 *       host: 0.0.0.0
 *       enabled: true
 *       max-connections: 1000
 *       request-timeout: 30000
 *       cors-enabled: true
 *       cors-origins: "*"
 *       rate-limit-enabled: true
 *       rate-limit-max-requests: 100
 *       rate-limit-window-ms: 60000
 * </pre>
 * 
 * 使用方式：
 * <pre>
 * &#64;Inject
 * private HttpServiceConfiguration httpConfig;
 * 
 * int port = httpConfig.getPort();
 * int maxConnections = httpConfig.getMaxConnections();
 * </pre>
 * 
 * 注意：配置优先级：application.yml > extension.xml > 默认值
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@ConfigurationProperties(prefix = "dtc.services.http")
@Component
public class HttpServiceConfiguration {
    
    private int port = 8080;
    private String host = "0.0.0.0";
    private boolean enabled = true;
    private int maxConnections = 1000;
    private int requestTimeout = 30000;
    private boolean corsEnabled = true;
    private String corsOrigins = "*";
    private String corsMethods = "GET, POST, PUT, DELETE, OPTIONS";
    private String corsHeaders = "Content-Type, Authorization";
    private boolean rateLimitEnabled = true;
    private int rateLimitMaxRequests = 100;
    private int rateLimitWindowMs = 60000;
    private boolean authEnabled = true;
    private String publicPaths = "/,/health,/status,/api/info";
    private String adminPaths = "/api/admin";
    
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
    
    public int getMaxConnections() {
        return maxConnections;
    }
    
    public void setMaxConnections(int maxConnections) {
        this.maxConnections = maxConnections;
    }
    
    public int getRequestTimeout() {
        return requestTimeout;
    }
    
    public void setRequestTimeout(int requestTimeout) {
        this.requestTimeout = requestTimeout;
    }
    
    public boolean isCorsEnabled() {
        return corsEnabled;
    }
    
    public void setCorsEnabled(boolean corsEnabled) {
        this.corsEnabled = corsEnabled;
    }
    
    @NotNull
    public String getCorsOrigins() {
        return corsOrigins;
    }
    
    public void setCorsOrigins(@NotNull String corsOrigins) {
        this.corsOrigins = corsOrigins;
    }
    
    @NotNull
    public String getCorsMethods() {
        return corsMethods;
    }
    
    public void setCorsMethods(@NotNull String corsMethods) {
        this.corsMethods = corsMethods;
    }
    
    @NotNull
    public String getCorsHeaders() {
        return corsHeaders;
    }
    
    public void setCorsHeaders(@NotNull String corsHeaders) {
        this.corsHeaders = corsHeaders;
    }
    
    public boolean isRateLimitEnabled() {
        return rateLimitEnabled;
    }
    
    public void setRateLimitEnabled(boolean rateLimitEnabled) {
        this.rateLimitEnabled = rateLimitEnabled;
    }
    
    public int getRateLimitMaxRequests() {
        return rateLimitMaxRequests;
    }
    
    public void setRateLimitMaxRequests(int rateLimitMaxRequests) {
        this.rateLimitMaxRequests = rateLimitMaxRequests;
    }
    
    public int getRateLimitWindowMs() {
        return rateLimitWindowMs;
    }
    
    public void setRateLimitWindowMs(int rateLimitWindowMs) {
        this.rateLimitWindowMs = rateLimitWindowMs;
    }
    
    public boolean isAuthEnabled() {
        return authEnabled;
    }
    
    public void setAuthEnabled(boolean authEnabled) {
        this.authEnabled = authEnabled;
    }
    
    @NotNull
    public String getPublicPaths() {
        return publicPaths;
    }
    
    public void setPublicPaths(@NotNull String publicPaths) {
        this.publicPaths = publicPaths;
    }
    
    @NotNull
    public String getAdminPaths() {
        return adminPaths;
    }
    
    public void setAdminPaths(@NotNull String adminPaths) {
        this.adminPaths = adminPaths;
    }
}
