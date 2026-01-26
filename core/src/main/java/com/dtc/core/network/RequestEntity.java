package com.dtc.core.network;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 通用请求实体类
 * 协议无关，支持所有协议扩展（HTTP、TCP、UDP、WebSocket、MQTT、Custom）
 * 
 * <p>使用示例：
 * <pre>
 * // HTTP 使用
 * RequestEntity&lt;String&gt; request = RequestEntity.fromHttpRequest(httpRequestEx);
 * 
 * // TCP/UDP 使用
 * RequestEntity&lt;String&gt; request = RequestEntity.of("TCP", "ping", "ping");
 * </pre>
 * 
 * @param <T> 请求体类型
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public class RequestEntity<T> implements Serializable {
    
    @Serial
    private static final long serialVersionUID = 1L;
    
    /**
     * 协议类型（HTTP, TCP, UDP, WebSocket, MQTT, Custom）
     */
    @NotNull
    private final String protocol;
    
    /**
     * 请求路径/路由
     */
    @NotNull
    private final String path;
    
    /**
     * 请求头
     */
    @NotNull
    private final Map<String, String> headers;
    
    /**
     * 请求体（泛型，未序列化）
     */
    @Nullable
    private final T body;
    
    /**
     * 内容类型
     */
    @Nullable
    private final String contentType;
    
    /**
     * 客户端ID
     */
    @Nullable
    private final String clientId;
    
    /**
     * 时间戳
     */
    private final long timestamp;
    
    /**
     * 协议特定属性（扩展点）
     * 例如：HTTP 的 method、uri、version；TCP 的 channelId 等
     */
    @NotNull
    private final Map<String, Object> protocolAttributes;
    
    /**
     * 构造函数
     */
    private RequestEntity(Builder<T> builder) {
        this.protocol = builder.protocol != null ? builder.protocol : "UNKNOWN";
        this.path = builder.path != null ? builder.path : "";
        this.headers = new ConcurrentHashMap<>(builder.headers);
        this.body = builder.body;
        this.contentType = builder.contentType;
        this.clientId = builder.clientId;
        this.timestamp = builder.timestamp > 0 ? builder.timestamp : System.currentTimeMillis();
        this.protocolAttributes = new ConcurrentHashMap<>(builder.protocolAttributes);
    }
    
    // ========== Getters ==========
    
    @NotNull
    public String getProtocol() {
        return protocol;
    }
    
    @NotNull
    public String getPath() {
        return path;
    }
    
    @NotNull
    public Map<String, String> getHeaders() {
        return headers;
    }
    
    @Nullable
    public T getBody() {
        return body;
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
    
    @NotNull
    public Map<String, Object> getProtocolAttributes() {
        return protocolAttributes;
    }
    
    // ========== 工具方法 ==========
    
    /**
     * 获取请求头
     */
    @Nullable
    public String getHeader(@NotNull String name) {
        return headers.get(name.toLowerCase());
    }
    
    /**
     * 检查是否有请求头
     */
    public boolean hasHeader(@NotNull String name) {
        return headers.containsKey(name.toLowerCase());
    }
    
    /**
     * 获取协议特定属性
     */
    @Nullable
    public Object getProtocolAttribute(@NotNull String key) {
        return protocolAttributes.get(key);
    }
    
    /**
     * 检查是否有协议特定属性
     */
    public boolean hasProtocolAttribute(@NotNull String key) {
        return protocolAttributes.containsKey(key);
    }
    
    /**
     * 获取请求体作为字符串
     */
    @Nullable
    public String getBodyAsString() {
        if (body == null) {
            return null;
        }
        if (body instanceof String) {
            return (String) body;
        }
        // 尝试序列化为 JSON
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            return objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            return body.toString();
        }
    }
    
    /**
     * 获取请求体作为字节数组
     */
    @Nullable
    public byte[] getBodyAsBytes() {
        if (body == null) {
            return null;
        }
        if (body instanceof byte[]) {
            return (byte[]) body;
        }
        String bodyStr = getBodyAsString();
        return bodyStr != null ? bodyStr.getBytes() : null;
    }
    
    // ========== HTTP 协议便捷方法 ==========
    
    /**
     * 获取 HTTP 请求方法（GET, POST, PUT, DELETE 等）
     * 仅当协议为 HTTP 时有效
     * 
     * @return HTTP 方法，默认为 "GET"
     */
    @NotNull
    public String getMethod() {
        if (!"HTTP".equals(protocol)) {
            return "GET"; // 非 HTTP 协议返回默认值
        }
        Object method = protocolAttributes.get("method");
        return method != null ? method.toString() : "GET";
    }
    
    /**
     * 获取 HTTP 完整 URI（包含查询参数）
     * 仅当协议为 HTTP 时有效
     * 
     * @return URI，如果没有则返回 path
     */
    @NotNull
    public String getUri() {
        if (!"HTTP".equals(protocol)) {
            return path;
        }
        Object uri = protocolAttributes.get("uri");
        return uri != null ? uri.toString() : path;
    }
    
    /**
     * 获取 HTTP 查询参数
     * 仅当协议为 HTTP 时有效
     * 
     * @return 查询参数 Map，如果没有则返回空 Map
     */
    @NotNull
    @SuppressWarnings("unchecked")
    public Map<String, String> getQueryParams() {
        if (!"HTTP".equals(protocol)) {
            return new HashMap<>();
        }
        Object queryParams = protocolAttributes.get("queryParameters");
        if (queryParams instanceof Map) {
            try {
                return (Map<String, String>) queryParams;
            } catch (ClassCastException e) {
                // 如果类型不匹配，返回空 Map
                return new HashMap<>();
            }
        }
        return new HashMap<>();
    }
    
    /**
     * 获取 HTTP 查询参数（别名方法）
     * 
     * @return 查询参数 Map
     */
    @NotNull
    public Map<String, String> getQueryParameters() {
        return getQueryParams();
    }
    
    // ========== 静态工厂方法 ==========
    
    /**
     * 创建请求实体
     */
    @NotNull
    public static <T> RequestEntity<T> of(@NotNull String protocol, @NotNull String path) {
        return new Builder<T>().protocol(protocol).path(path).build();
    }
    
    /**
     * 创建请求实体（带请求体）
     */
    @NotNull
    public static <T> RequestEntity<T> of(@NotNull String protocol, @NotNull String path, @Nullable T body) {
        return new Builder<T>().protocol(protocol).path(path).body(body).build();
    }
    
    /**
     * 创建请求实体（完整参数）
     */
    @NotNull
    public static <T> RequestEntity<T> of(@NotNull String protocol,
                                         @NotNull String path,
                                         @NotNull Map<String, String> headers,
                                         @Nullable T body,
                                         @Nullable String contentType) {
        return new Builder<T>()
            .protocol(protocol)
            .path(path)
            .headers(headers)
            .body(body)
            .contentType(contentType)
            .build();
    }
    
    // ========== Builder ==========
    
    /**
     * 请求实体构建器
     */
    public static class Builder<T> {
        private String protocol;
        private String path;
        private Map<String, String> headers = new HashMap<>();
        private T body;
        private String contentType;
        private String clientId;
        private long timestamp;
        private Map<String, Object> protocolAttributes = new HashMap<>();
        
        /**
         * 设置协议类型
         */
        @NotNull
        public Builder<T> protocol(@NotNull String protocol) {
            this.protocol = protocol;
            return this;
        }
        
        /**
         * 设置请求路径
         */
        @NotNull
        public Builder<T> path(@NotNull String path) {
            this.path = path;
            return this;
        }
        
        /**
         * 设置请求头
         */
        @NotNull
        public Builder<T> headers(@NotNull Map<String, String> headers) {
            this.headers = new HashMap<>(headers);
            return this;
        }
        
        /**
         * 添加请求头
         */
        @NotNull
        public Builder<T> header(@NotNull String name, @NotNull String value) {
            this.headers.put(name.toLowerCase(), value);
            return this;
        }
        
        /**
         * 设置请求体
         */
        @NotNull
        public Builder<T> body(@Nullable T body) {
            this.body = body;
            return this;
        }
        
        /**
         * 设置内容类型
         */
        @NotNull
        public Builder<T> contentType(@Nullable String contentType) {
            this.contentType = contentType;
            return this;
        }
        
        /**
         * 设置客户端ID
         */
        @NotNull
        public Builder<T> clientId(@Nullable String clientId) {
            this.clientId = clientId;
            return this;
        }
        
        /**
         * 设置时间戳
         */
        @NotNull
        public Builder<T> timestamp(long timestamp) {
            this.timestamp = timestamp;
            return this;
        }
        
        /**
         * 设置协议特定属性
         */
        @NotNull
        public Builder<T> protocolAttributes(@NotNull Map<String, Object> protocolAttributes) {
            this.protocolAttributes = new HashMap<>(protocolAttributes);
            return this;
        }
        
        /**
         * 添加协议特定属性
         */
        @NotNull
        public Builder<T> protocolAttribute(@NotNull String key, @Nullable Object value) {
            this.protocolAttributes.put(key, value);
            return this;
        }
        
        /**
         * 构建请求实体
         */
        @NotNull
        public RequestEntity<T> build() {
            return new RequestEntity<>(this);
        }
    }
    
    @Override
    public String toString() {
        return String.format("RequestEntity{protocol='%s', path='%s', contentType='%s', timestamp=%d}",
            protocol, path, contentType, timestamp);
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        RequestEntity<?> that = (RequestEntity<?>) obj;
        return timestamp == that.timestamp &&
            protocol.equals(that.protocol) &&
            path.equals(that.path) &&
            headers.equals(that.headers) &&
            (body == null ? that.body == null : body.equals(that.body)) &&
            (contentType == null ? that.contentType == null : contentType.equals(that.contentType)) &&
            (clientId == null ? that.clientId == null : clientId.equals(that.clientId)) &&
            protocolAttributes.equals(that.protocolAttributes);
    }
    
    @Override
    public int hashCode() {
        int result = protocol.hashCode();
        result = 31 * result + path.hashCode();
        result = 31 * result + headers.hashCode();
        result = 31 * result + (body != null ? body.hashCode() : 0);
        result = 31 * result + (contentType != null ? contentType.hashCode() : 0);
        result = 31 * result + (clientId != null ? clientId.hashCode() : 0);
        result = 31 * result + (int) (timestamp ^ (timestamp >>> 32));
        result = 31 * result + protocolAttributes.hashCode();
        return result;
    }
}
