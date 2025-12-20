package com.dtc.core.network.http;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * HTTP 响应扩展类
 * 用于 HTTP 协议特定的响应处理
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public class HttpResponseEx {
    
    private final int statusCode;
    private final String statusMessage;
    private final Map<String, String> headers;
    private final String body;
    private final String contentType;
    private final long timestamp;
    
    private HttpResponseEx(Builder builder) {
        this.statusCode = builder.statusCode;
        this.statusMessage = builder.statusMessage;
        this.headers = new ConcurrentHashMap<>(builder.headers);
        this.body = builder.body;
        this.contentType = builder.contentType;
        this.timestamp = builder.timestamp > 0 ? builder.timestamp : System.currentTimeMillis();
    }
    
    public int getStatusCode() {
        return statusCode;
    }
    
    @NotNull
    public String getStatusMessage() {
        return statusMessage;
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
    
    @Nullable
    public String getContentType() {
        return contentType;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    public static class Builder {
        private int statusCode = 200;
        private String statusMessage = "OK";
        private Map<String, String> headers = new HashMap<>();
        private String body;
        private String contentType;
        private long timestamp;
        
        @NotNull
        public Builder statusCode(int statusCode) {
            this.statusCode = statusCode;
            return this;
        }
        
        @NotNull
        public Builder statusMessage(@NotNull String statusMessage) {
            this.statusMessage = statusMessage;
            return this;
        }
        
        @NotNull
        public Builder addHeader(@NotNull String name, @NotNull String value) {
            this.headers.put(name.toLowerCase(), value);
            return this;
        }
        
        @NotNull
        public Builder header(@NotNull String name, @NotNull String value) {
            return addHeader(name, value);
        }
        
        @NotNull
        public Builder body(@Nullable String body) {
            this.body = body;
            return this;
        }
        
        @NotNull
        public Builder contentType(@Nullable String contentType) {
            this.contentType = contentType;
            return this;
        }
        
        @NotNull
        public Builder timestamp(long timestamp) {
            this.timestamp = timestamp;
            return this;
        }
        
        @NotNull
        public HttpResponseEx build() {
            return new HttpResponseEx(this);
        }
    }
}
