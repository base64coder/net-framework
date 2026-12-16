package com.dtc.core.network;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.BusinessCode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 通用响应实体类
 * 参考 Spring 的 ResponseEntity 设计，但协议无关
 * 可用于 HTTP、TCP、UDP 等多种协议
 * 
 * <p>使用示例：
 * <pre>
 * // HTTP 使用
 * ResponseEntity&lt;String&gt; response = ResponseEntity.ok("Hello World");
 * // 使用 HttpResponseExtension 转换为协议特定响应
 * 
 * // TCP/UDP 使用
 * ResponseEntity&lt;String&gt; response = ResponseEntity.ok("pong");
 * String message = response.getBodyAsString();
 * </pre>
 * 
 * @param <T> 响应体类型
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public class ResponseEntity<T> implements Serializable {
    
    @Serial
    private static final long serialVersionUID = 1L;
    
    /**
     * 状态码（协议相关，如 HTTP 状态码、自定义业务状态码等）
     */
    private final int statusCode;
    
    /**
     * 状态消息（协议相关）
     */
    @NotNull
    private final String statusMessage;
    
    /**
     * 响应头（键值对）
     */
    @NotNull
    private final Map<String, String> headers;
    
    /**
     * 响应体
     */
    @Nullable
    private final T body;
    
    /**
     * 内容类型（可选）
     */
    @Nullable
    private final String contentType;
    
    /**
     * 时间戳
     */
    private final long timestamp;
    
    /**
     * 协议类型（HTTP, TCP, UDP, WebSocket, MQTT, Custom）
     */
    @NotNull
    private final String protocol;
    
    /**
     * 协议特定属性（扩展点）
     * 例如：HTTP 的 statusCode、statusMessage；TCP 的 channelId 等
     */
    @NotNull
    private final Map<String, Object> protocolAttributes;
    
    // ========== 业务响应字段（原 ApiResponse 字段）==========
    
    /**
     * 业务状态码（200=成功，400=客户端错误，500=服务器错误）
     * 默认与 statusCode 相同，但可以独立设置
     */
    private final int businessCode;
    
    /**
     * 业务消息（支持国际化）
     * 可以是消息键（如 "BUSINESS_SUCCESS"）或已格式化的消息
     */
    @NotNull
    private final String message;
    
    /**
     * 错误详情列表（用于批量操作或验证错误）
     */
    @Nullable
    private final List<ErrorDetail> errors;
    
    /**
     * 错误详情
     */
    public static class ErrorDetail implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        
        /**
         * 错误码（用于国际化）
         */
        private String code;
        
        /**
         * 已格式化的国际化消息
         */
        private String message;
        
        /**
         * 错误参数（可选，用于前端调试或自定义处理）
         */
        @Nullable
        private List<String> params;
        
        public ErrorDetail() {
        }
        
        public ErrorDetail(String code, String message) {
            this.code = code;
            this.message = message;
        }
        
        public ErrorDetail(String code, String message, List<String> params) {
            this.code = code;
            this.message = message;
            this.params = params;
        }
        
        // Getters and Setters
        public String getCode() {
            return code;
        }
        
        public void setCode(String code) {
            this.code = code;
        }
        
        public String getMessage() {
            return message;
        }
        
        public void setMessage(String message) {
            this.message = message;
        }
        
        @Nullable
        public List<String> getParams() {
            return params;
        }
        
        public void setParams(@Nullable List<String> params) {
            this.params = params;
        }
    }
    
    /**
     * 构造函数
     */
    private ResponseEntity(Builder<T> builder) {
        this.statusCode = builder.statusCode;
        this.statusMessage = builder.statusMessage;
        this.headers = new ConcurrentHashMap<>(builder.headers);
        this.body = builder.body;
        this.contentType = builder.contentType;
        this.timestamp = builder.timestamp > 0 ? builder.timestamp : System.currentTimeMillis();
        this.protocol = builder.protocol != null ? builder.protocol : "UNKNOWN";
        this.protocolAttributes = new ConcurrentHashMap<>(builder.protocolAttributes);
        
        // 业务响应字段：如果未设置，使用默认值
        this.businessCode = builder.businessCode >= 0 ? builder.businessCode : builder.statusCode;
        this.message = builder.message != null ? builder.message : builder.statusMessage;
        this.errors = builder.errors != null ? new ArrayList<>(builder.errors) : null;
    }
    
    // ========== Getters ==========
    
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
    public T getBody() {
        return body;
    }
    
    @Nullable
    public String getContentType() {
        return contentType;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    @NotNull
    public String getProtocol() {
        return protocol;
    }
    
    @NotNull
    public Map<String, Object> getProtocolAttributes() {
        return protocolAttributes;
    }
    
    // ========== 业务响应字段 Getters ==========
    
    /**
     * 获取业务状态码
     */
    public int getBusinessCode() {
        return businessCode;
    }
    
    /**
     * 获取业务消息
     */
    @NotNull
    public String getMessage() {
        return message;
    }
    
    /**
     * 获取错误详情列表
     */
    @Nullable
    public List<ErrorDetail> getErrors() {
        return errors;
    }
    
    // ========== 工具方法 ==========
    
    /**
     * 获取响应头
     */
    @Nullable
    public String getHeader(@NotNull String name) {
        return headers.get(name.toLowerCase());
    }
    
    /**
     * 检查是否有响应头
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
     * 判断是否为成功状态（状态码 200-299）
     */
    public boolean isSuccess() {
        return statusCode >= 200 && statusCode < 300;
    }
    
    /**
     * 判断是否为客户端错误（状态码 400-499）
     */
    public boolean isClientError() {
        return statusCode >= 400 && statusCode < 500;
    }
    
    /**
     * 判断是否为服务器错误（状态码 500-599）
     */
    public boolean isServerError() {
        return statusCode >= 500 && statusCode < 600;
    }
    
    /**
     * 判断业务响应是否为成功状态（业务状态码 200）
     */
    public boolean isBusinessSuccess() {
        return businessCode == BusinessCode.SUCCESS.getCode();
    }
    
    /**
     * 判断业务响应是否为部分成功状态（业务状态码 505）
     */
    public boolean isPartialSuccess() {
        return businessCode == BusinessCode.PARTIAL_SUCCESS.getCode();
    }
    
    /**
     * 判断业务响应是否为错误状态
     */
    public boolean isBusinessError() {
        return !isBusinessSuccess() && !isPartialSuccess();
    }
    
    /**
     * 添加错误详情
     */
    @NotNull
    public ResponseEntity<T> addError(@NotNull String code, @NotNull String message) {
        List<ErrorDetail> newErrors = this.errors != null ? 
            new ArrayList<>(this.errors) : new ArrayList<>();
        newErrors.add(new ErrorDetail(code, message));
        return new Builder<T>(this).errors(newErrors).build();
    }
    
    /**
     * 添加错误详情（带参数）
     */
    @NotNull
    public ResponseEntity<T> addError(@NotNull String code, @NotNull String message, 
                                      @Nullable List<String> params) {
        List<ErrorDetail> newErrors = this.errors != null ? 
            new ArrayList<>(this.errors) : new ArrayList<>();
        newErrors.add(new ErrorDetail(code, message, params));
        return new Builder<T>(this).errors(newErrors).build();
    }
    
    /**
     * 获取响应体作为字符串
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
     * 获取响应体作为字节数组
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
    
    // ========== 协议转换方法 ==========
    
    /**
     * 转换为 HTTP 响应
     * 
     * @deprecated 使用 ProtocolResponseExtension 进行协议转换
     */
    @Deprecated
    
    /**
     * 转换为 TCP/UDP 消息字符串
     */
    @Nullable
    public String toMessageString() {
        return getBodyAsString();
    }
    
    /**
     * 转换为 TCP/UDP 消息字节数组
     */
    @Nullable
    public byte[] toMessageBytes() {
        return getBodyAsBytes();
    }
    
    // ========== 静态工厂方法 ==========
    
    /**
     * 创建成功响应（无数据）
     */
    @NotNull
    public static <T> ResponseEntity<T> ok() {
        return new Builder<T>()
            .ok()
            .businessCode(BusinessCode.SUCCESS.getCode())
            .message(BusinessCode.SUCCESS.getMessageKey())
            .build();
    }
    
    /**
     * 创建成功响应（带数据）
     */
    @NotNull
    public static <T> ResponseEntity<T> ok(@Nullable T body) {
        return new Builder<T>()
            .ok()
            .body(body)
            .businessCode(BusinessCode.SUCCESS.getCode())
            .message(BusinessCode.SUCCESS.getMessageKey())
            .build();
    }
    
    /**
     * 创建成功响应（带数据和内容类型）
     */
    @NotNull
    public static <T> ResponseEntity<T> ok(@Nullable T body, @Nullable String contentType) {
        return new Builder<T>().ok().body(body).contentType(contentType).build();
    }
    
    /**
     * 创建成功响应（带数据、响应头和内容类型）
     */
    @NotNull
    public static <T> ResponseEntity<T> ok(@Nullable T body, 
                                          @NotNull Map<String, String> headers,
                                          @Nullable String contentType) {
        return new Builder<T>().ok().body(body).headers(headers).contentType(contentType).build();
    }
    
    /**
     * 创建已创建响应（201）
     */
    @NotNull
    public static <T> ResponseEntity<T> created(@Nullable T body) {
        return new Builder<T>().created().body(body).build();
    }
    
    /**
     * 创建无内容响应（204）
     */
    @NotNull
    public static <T> ResponseEntity<T> noContent() {
        return new Builder<T>().noContent().build();
    }
    
    /**
     * 创建错误响应（400）
     */
    @NotNull
    public static <T> ResponseEntity<T> badRequest() {
        return new Builder<T>().badRequest().build();
    }
    
    /**
     * 创建错误响应（400，带消息）
     */
    @NotNull
    public static <T> ResponseEntity<T> badRequest(@Nullable T body) {
        return new Builder<T>().badRequest().body(body).build();
    }
    
    /**
     * 创建未授权响应（401）
     */
    @NotNull
    public static <T> ResponseEntity<T> unauthorized() {
        return new Builder<T>().unauthorized().build();
    }
    
    /**
     * 创建禁止访问响应（403）
     */
    @NotNull
    public static <T> ResponseEntity<T> forbidden() {
        return new Builder<T>().forbidden().build();
    }
    
    /**
     * 创建未找到响应（404）
     */
    @NotNull
    public static <T> ResponseEntity<T> notFound() {
        return new Builder<T>().notFound().build();
    }
    
    /**
     * 创建未找到响应（404，带消息）
     */
    @NotNull
    public static <T> ResponseEntity<T> notFound(@Nullable T body) {
        return new Builder<T>().notFound().body(body).build();
    }
    
    /**
     * 创建方法不允许响应（405）
     */
    @NotNull
    public static <T> ResponseEntity<T> methodNotAllowed() {
        return new Builder<T>().methodNotAllowed().build();
    }
    
    /**
     * 创建冲突响应（409）
     */
    @NotNull
    public static <T> ResponseEntity<T> conflict() {
        return new Builder<T>().conflict().build();
    }
    
    /**
     * 创建冲突响应（409，带消息）
     */
    @NotNull
    public static <T> ResponseEntity<T> conflict(@Nullable T body) {
        return new Builder<T>().conflict().body(body).build();
    }
    
    /**
     * 创建内部服务器错误响应（500）
     */
    @NotNull
    public static <T> ResponseEntity<T> internalServerError() {
        return new Builder<T>().internalServerError().build();
    }
    
    /**
     * 创建内部服务器错误响应（500，带消息）
     */
    @NotNull
    public static <T> ResponseEntity<T> internalServerError(@Nullable T body) {
        return new Builder<T>().internalServerError().body(body).build();
    }
    
    /**
     * 创建服务不可用响应（503）
     */
    @NotNull
    public static <T> ResponseEntity<T> serviceUnavailable() {
        return new Builder<T>().serviceUnavailable().build();
    }
    
    /**
     * 创建自定义状态码响应
     */
    @NotNull
    public static <T> ResponseEntity<T> status(int statusCode) {
        return new Builder<T>().statusCode(statusCode).build();
    }
    
    /**
     * 创建自定义状态码响应（带数据）
     */
    @NotNull
    public static <T> ResponseEntity<T> status(int statusCode, @Nullable T body) {
        return new Builder<T>().statusCode(statusCode).body(body).build();
    }
    
    /**
     * 创建自定义状态码响应（带状态消息和数据）
     */
    @NotNull
    public static <T> ResponseEntity<T> status(int statusCode, 
                                              @NotNull String statusMessage, 
                                              @Nullable T body) {
        return new Builder<T>()
            .statusCode(statusCode)
            .statusMessage(statusMessage)
            .body(body)
            .build();
    }

    /**
     * 按业务码构造响应；{@code message} 固定为 {@link BusinessCode#getMessageKey()}，供国际化层解析。
     * <p>HTTP {@code statusCode} 与业务码对齐；{@link BusinessCode#PARTIAL_SUCCESS} 使用 HTTP 200，
     * 避免将业务码 505 误作 HTTP 505（HTTP 505 表示「HTTP 版本不支持」）。
     */
    @NotNull
    public static <T> ResponseEntity<T> of(@NotNull BusinessCode businessCode, @Nullable T body) {
        Builder<T> builder = new Builder<>();
        applyHttpLayerFromBusinessCode(builder, businessCode);
        return builder
                .body(body)
                .businessCode(businessCode.getCode())
                .message(businessCode.getMessageKey())
                .build();
    }

    /**
     * 按业务码构造响应（无 body），语义同 {@link #of(BusinessCode, Object)}。
     */
    @NotNull
    public static <T> ResponseEntity<T> of(@NotNull BusinessCode businessCode) {
        return of(businessCode, null);
    }

    /**
     * 有值时 {@link #ok(Object)}，否则 {@link #of(BusinessCode)} 使用 {@link BusinessCode#NOT_FOUND}。
     * <p>语义对齐 Spring {@code ResponseEntity#of(Optional)} 的常见用法。
     */
    @NotNull
    public static <T> ResponseEntity<T> of(@NotNull Optional<? extends T> optional) {
        Objects.requireNonNull(optional, "optional");
        return optional.map(ResponseEntity::ok).orElseGet(() -> of(BusinessCode.NOT_FOUND));
    }

    /**
     * 有值时 {@link #ok(Object)}，否则使用指定的 {@code ifEmpty} 业务码构造响应。
     */
    @NotNull
    public static <T> ResponseEntity<T> of(@NotNull Optional<? extends T> optional, @NotNull BusinessCode ifEmpty) {
        Objects.requireNonNull(optional, "optional");
        Objects.requireNonNull(ifEmpty, "ifEmpty");
        return optional.map(ResponseEntity::ok).orElseGet(() -> of(ifEmpty));
    }

    /**
     * 部分成功（批量/导入等）；HTTP 200，业务码 {@link BusinessCode#PARTIAL_SUCCESS}，消息键为默认值。
     */
    @NotNull
    public static <T> ResponseEntity<T> partialSuccess(@Nullable T body) {
        return of(BusinessCode.PARTIAL_SUCCESS, body);
    }

    /**
     * 部分成功；{@code messageKey} 为国际化消息键（非最终展示文案），业务码仍为 {@link BusinessCode#PARTIAL_SUCCESS}。
     */
    @NotNull
    public static <T> ResponseEntity<T> partialSuccess(@NotNull String messageKey, @Nullable T body) {
        Objects.requireNonNull(messageKey, "messageKey");
        return new Builder<T>()
                .ok()
                .body(body)
                .businessCode(BusinessCode.PARTIAL_SUCCESS.getCode())
                .message(messageKey)
                .build();
    }

    /**
     * 根据业务码设置 HTTP 层（状态码与 reason），与 {@link Builder} 便捷方法保持一致。
     */
    private static <T> void applyHttpLayerFromBusinessCode(@NotNull Builder<T> builder,
            @NotNull BusinessCode businessCode) {
        switch (businessCode) {
            case SUCCESS -> builder.ok();
            case INVALID_PARAMETER, VALIDATION_ERROR -> builder.badRequest();
            case UNAUTHORIZED -> builder.unauthorized();
            case FORBIDDEN -> builder.forbidden();
            case NOT_FOUND -> builder.notFound();
            case METHOD_NOT_ALLOWED -> builder.methodNotAllowed();
            case CONFLICT -> builder.conflict();
            case INVALID_STATE -> builder.statusCode(422).statusMessage("Unprocessable Entity");
            case INTERNAL_ERROR, DATABASE_ERROR -> builder.internalServerError();
            case SERVICE_UNAVAILABLE -> builder.serviceUnavailable();
            case PARTIAL_SUCCESS -> builder.ok();
        }
    }
    
    // ========== Builder ==========
    
    /**
     * 响应实体构建器
     */
    public static class Builder<T> {
        private int statusCode = 200;
        private String statusMessage = "OK";
        private Map<String, String> headers = new HashMap<>();
        private T body;
        private String contentType;
        private long timestamp;
        private String protocol;
        private Map<String, Object> protocolAttributes = new HashMap<>();
        
        // 业务响应字段
        private int businessCode = -1;  // -1 表示未设置，将使用 statusCode
        private String message;          // null 表示未设置，将使用 statusMessage
        private List<ErrorDetail> errors;
        
        /**
         * 从现有 ResponseEntity 创建 Builder（用于修改）
         */
        public Builder(ResponseEntity<T> entity) {
            this.statusCode = entity.statusCode;
            this.statusMessage = entity.statusMessage;
            this.headers = new HashMap<>(entity.headers);
            this.body = entity.body;
            this.contentType = entity.contentType;
            this.timestamp = entity.timestamp;
            this.protocol = entity.protocol;
            this.protocolAttributes = new HashMap<>(entity.protocolAttributes);
            this.businessCode = entity.businessCode;
            this.message = entity.message;
            this.errors = entity.errors != null ? new ArrayList<>(entity.errors) : null;
        }
        
        /**
         * 默认构造函数
         */
        public Builder() {
        }
        
        /**
         * 设置状态码
         */
        @NotNull
        public Builder<T> statusCode(int statusCode) {
            this.statusCode = statusCode;
            return this;
        }
        
        /**
         * 设置状态消息
         */
        @NotNull
        public Builder<T> statusMessage(@NotNull String statusMessage) {
            this.statusMessage = statusMessage;
            return this;
        }
        
        /**
         * 设置响应头
         */
        @NotNull
        public Builder<T> headers(@NotNull Map<String, String> headers) {
            this.headers = new HashMap<>(headers);
            return this;
        }
        
        /**
         * 添加响应头
         */
        @NotNull
        public Builder<T> header(@NotNull String name, @NotNull String value) {
            this.headers.put(name.toLowerCase(), value);
            return this;
        }
        
        /**
         * 设置响应体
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
         * 设置时间戳
         */
        @NotNull
        public Builder<T> timestamp(long timestamp) {
            this.timestamp = timestamp;
            return this;
        }
        
        /**
         * 设置协议类型
         */
        @NotNull
        public Builder<T> protocol(@NotNull String protocol) {
            this.protocol = protocol;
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
        
        // ========== 业务响应字段设置方法 ==========
        
        /**
         * 设置业务状态码
         */
        @NotNull
        public Builder<T> businessCode(int businessCode) {
            this.businessCode = businessCode;
            return this;
        }
        
        /**
         * 设置业务消息
         */
        @NotNull
        public Builder<T> message(@NotNull String message) {
            this.message = message;
            return this;
        }
        
        /**
         * 设置错误详情列表
         */
        @NotNull
        public Builder<T> errors(@NotNull List<ErrorDetail> errors) {
            this.errors = errors != null ? new ArrayList<>(errors) : null;
            return this;
        }
        
        /**
         * 添加错误详情
         */
        @NotNull
        public Builder<T> addError(@NotNull String code, @NotNull String message) {
            if (this.errors == null) {
                this.errors = new ArrayList<>();
            }
            this.errors.add(new ErrorDetail(code, message));
            return this;
        }
        
        /**
         * 添加错误详情（带参数）
         */
        @NotNull
        public Builder<T> addError(@NotNull String code, @NotNull String message, 
                                   @Nullable List<String> params) {
            if (this.errors == null) {
                this.errors = new ArrayList<>();
            }
            this.errors.add(new ErrorDetail(code, message, params));
            return this;
        }
        
        // ========== 便捷方法 ==========
        
        @NotNull
        public Builder<T> ok() {
            return statusCode(200).statusMessage("OK");
        }
        
        @NotNull
        public Builder<T> created() {
            return statusCode(201).statusMessage("Created");
        }
        
        @NotNull
        public Builder<T> noContent() {
            return statusCode(204).statusMessage("No Content");
        }
        
        @NotNull
        public Builder<T> badRequest() {
            return statusCode(400).statusMessage("Bad Request");
        }
        
        @NotNull
        public Builder<T> unauthorized() {
            return statusCode(401).statusMessage("Unauthorized");
        }
        
        @NotNull
        public Builder<T> forbidden() {
            return statusCode(403).statusMessage("Forbidden");
        }
        
        @NotNull
        public Builder<T> notFound() {
            return statusCode(404).statusMessage("Not Found");
        }
        
        @NotNull
        public Builder<T> methodNotAllowed() {
            return statusCode(405).statusMessage("Method Not Allowed");
        }
        
        @NotNull
        public Builder<T> conflict() {
            return statusCode(409).statusMessage("Conflict");
        }
        
        @NotNull
        public Builder<T> internalServerError() {
            return statusCode(500).statusMessage("Internal Server Error");
        }
        
        @NotNull
        public Builder<T> serviceUnavailable() {
            return statusCode(503).statusMessage("Service Unavailable");
        }
        
        @NotNull
        public Builder<T> jsonContent() {
            return contentType("application/json; charset=utf-8");
        }
        
        @NotNull
        public Builder<T> textContent() {
            return contentType("text/plain; charset=utf-8");
        }
        
        @NotNull
        public Builder<T> xmlContent() {
            return contentType("application/xml; charset=utf-8");
        }
        
        /**
         * 构建响应实体
         */
        @NotNull
        public ResponseEntity<T> build() {
            return new ResponseEntity<>(this);
        }
    }
    
    @Override
    public String toString() {
        return String.format("ResponseEntity{statusCode=%d, businessCode=%d, statusMessage='%s', message='%s', contentType='%s', timestamp=%d}",
            statusCode, businessCode, statusMessage, message, contentType, timestamp);
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        ResponseEntity<?> that = (ResponseEntity<?>) obj;
        return statusCode == that.statusCode &&
            businessCode == that.businessCode &&
            timestamp == that.timestamp &&
            statusMessage.equals(that.statusMessage) &&
            message.equals(that.message) &&
            headers.equals(that.headers) &&
            protocol.equals(that.protocol) &&
            protocolAttributes.equals(that.protocolAttributes) &&
            (body == null ? that.body == null : body.equals(that.body)) &&
            (contentType == null ? that.contentType == null : contentType.equals(that.contentType)) &&
            (errors == null ? that.errors == null : errors.equals(that.errors));
    }
    
    @Override
    public int hashCode() {
        int result = statusCode;
        result = 31 * result + businessCode;
        result = 31 * result + statusMessage.hashCode();
        result = 31 * result + message.hashCode();
        result = 31 * result + headers.hashCode();
        result = 31 * result + protocol.hashCode();
        result = 31 * result + protocolAttributes.hashCode();
        result = 31 * result + (body != null ? body.hashCode() : 0);
        result = 31 * result + (contentType != null ? contentType.hashCode() : 0);
        result = 31 * result + (errors != null ? errors.hashCode() : 0);
        result = 31 * result + (int) (timestamp ^ (timestamp >>> 32));
        return result;
    }
}
