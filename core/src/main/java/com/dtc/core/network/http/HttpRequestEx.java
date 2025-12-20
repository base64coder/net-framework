package com.dtc.core.network.http;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * HTTP 请求扩展类
 * 用于 HTTP 协议特定的请求处理
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public class HttpRequestEx {
    
    private final String method;
    private final String path;
    private final String uri;
    private final Map<String, String> headers;
    private final String body;
    private final Map<String, String> queryParams;
    private final String contentType;
    private final String clientId;
    private final long timestamp;
    
    private HttpRequestEx(Builder builder) {
        this.method = builder.method;
        this.path = builder.path;
        this.uri = builder.uri;
        this.headers = new ConcurrentHashMap<>(builder.headers);
        this.body = builder.body;
        this.queryParams = builder.queryParams != null ? new HashMap<>(builder.queryParams) : new HashMap<>();
        this.contentType = builder.contentType;
        this.clientId = builder.clientId;
        this.timestamp = builder.timestamp > 0 ? builder.timestamp : System.currentTimeMillis();
    }
    
    @NotNull
    public String getMethod() {
        return method;
    }
    
    @NotNull
    public String getPath() {
        return path;
    }
    
    @NotNull
    public String getUri() {
        return uri;
    }
    
    @NotNull
    public Map<String, String> getHeaders() {
        return headers;
    }
    
    @Nullable
    public String getHeader(@NotNull String name) {
        return headers.get(name.toLowerCase());
    }
    
    @Nullable
    public String getBody() {
        return body;
    }
    
    @NotNull
    public Map<String, String> getQueryParams() {
        return queryParams;
    }
    
    @NotNull
    public Map<String, String> getQueryParameters() {
        return queryParams;
    }
    
    @Nullable
    public String getContentType() {
        return contentType;
    }
    
    @Nullable
    public String getClientId() {
        return clientId;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    public static class Builder {
        private String method = "GET";
        private String path = "/";
        private String uri = "/";
        private Map<String, String> headers = new HashMap<>();
        private String body;
        private Map<String, String> queryParams;
        private String contentType;
        private String clientId;
        private long timestamp;
        
        @NotNull
        public Builder method(@NotNull String method) {
            this.method = method;
            return this;
        }
        
        @NotNull
        public Builder path(@NotNull String path) {
            this.path = path;
            return this;
        }
        
        @NotNull
        public Builder uri(@NotNull String uri) {
            this.uri = uri;
            return this;
        }
        
        @NotNull
        public Builder addHeader(@NotNull String name, @NotNull String value) {
            this.headers.put(name.toLowerCase(), value);
            return this;
        }
        
        @NotNull
        public Builder headers(@NotNull Map<String, String> headers) {
            this.headers = new HashMap<>(headers);
            return this;
        }
        
        @NotNull
        public Builder body(@Nullable String body) {
            this.body = body;
            return this;
        }
        
        @NotNull
        public Builder queryParams(@Nullable Map<String, String> queryParams) {
            this.queryParams = queryParams;
            return this;
        }
        
        @NotNull
        public Builder contentType(@Nullable String contentType) {
            this.contentType = contentType;
            return this;
        }
        
        @NotNull
        public Builder clientId(@Nullable String clientId) {
            this.clientId = clientId;
            return this;
        }
        
        @NotNull
        public Builder timestamp(long timestamp) {
            this.timestamp = timestamp;
            return this;
        }
        
        @NotNull
        public Builder version(@Nullable Object version) {
            // 兼容性方法，接受任何版本对象
            return this;
        }
        
        @NotNull
        public HttpRequestEx build() {
            return new HttpRequestEx(this);
        }
    }
}
