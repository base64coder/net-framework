package com.dtc.core.network.http.middleware;

import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.bootstrap.config.HttpServiceConfiguration;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;

import jakarta.inject.Inject;

/**
 * CORS 跨域资源共享中间件
 * 处理 HTTP 请求的跨域访问控制
 * 
 * 此中间件通过 {@link HttpServiceConfiguration} 从配置文件读取 CORS 配置。
 * 
 * 配置示例（application.yml）：
 * <pre>
 * dtc:
 *   services:
 *     http:
 *       cors-enabled: true
 *       cors-origins: "*"
 *       cors-methods: "GET, POST, PUT, DELETE, OPTIONS"
 *       cors-headers: "Content-Type, Authorization"
 * </pre>
 * 
 * 如果未配置，将使用默认值：
 * - allowedOrigins: "*"
 * - allowedMethods: "GET, POST, PUT, DELETE, OPTIONS"
 * - allowedHeaders: "Content-Type, Authorization"
 * - allowCredentials: false
 * 
 * 注意：此中间件不在 IoC 容器中自动注册，由 HttpExtension 手动创建和管理。
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class CorsMiddleware implements HttpMiddleware {

    private final HttpServiceConfiguration httpConfig;

    /**
     * 构造函数（通过依赖注入获取配置）
     */
    @Inject
    public CorsMiddleware(@NotNull HttpServiceConfiguration httpConfig) {
        this.httpConfig = httpConfig;
    }

    @Override
    public int getPriority() {
        return 10; // CORS 中间件优先级最高
    }

    @Override
    @Nullable
    public ResponseEntity<String> beforeRequest(@NotNull RequestEntity<?> request) {
        // 如果 CORS 未启用，直接返回
        if (!httpConfig.isCorsEnabled()) {
            return null;
        }

        // 处理预检请求
        Object method = request.getProtocolAttribute("method");
        if (method instanceof String && "OPTIONS".equalsIgnoreCase((String) method)) {
            return createPreflightResponse();
        }

        return null;
    }

    @Override
    @Nullable
    public ResponseEntity<String> afterRequest(@NotNull RequestEntity<?> request, @NotNull ResponseEntity<String> response) {
        // 如果 CORS 未启用，直接返回原响应
        if (!httpConfig.isCorsEnabled()) {
            return null;
        }

        // 添加 CORS 响应头
        return addCorsHeaders(response);
    }

    /**
     * 获取允许的源（从配置读取）
     */
    @NotNull
    protected String getAllowedOrigins() {
        return httpConfig.getCorsOrigins();
    }

    /**
     * 获取允许的方法（从配置读取）
     */
    @NotNull
    protected String getAllowedMethods() {
        return httpConfig.getCorsMethods();
    }

    /**
     * 获取允许的请求头（从配置读取）
     */
    @NotNull
    protected String getAllowedHeaders() {
        return httpConfig.getCorsHeaders();
    }

    /**
     * 是否允许携带凭证（从配置读取）
     * 注意：如果允许的源是 "*"，则不允许携带凭证（浏览器限制）
     */
    protected boolean isAllowCredentials() {
        // 如果允许的源是 "*"，则不允许携带凭证（浏览器限制）
        return false; // 默认不允许，可以通过配置扩展
    }

    /**
     * 创建预检请求响应
     */
    @NotNull
    protected ResponseEntity<String> createPreflightResponse() {
        Map<String, String> headers = new java.util.HashMap<>();
        headers.put("Access-Control-Allow-Origin", getAllowedOrigins());
        headers.put("Access-Control-Allow-Methods", getAllowedMethods());
        headers.put("Access-Control-Allow-Headers", getAllowedHeaders());
        headers.put("Access-Control-Max-Age", "86400");

        if (isAllowCredentials()) {
            headers.put("Access-Control-Allow-Credentials", "true");
        }

        Map<String, Object> protocolAttributes = new java.util.HashMap<>();
        protocolAttributes.put("statusCode", 200);
        protocolAttributes.put("statusMessage", "OK");

        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(200)
                .statusMessage("OK")
                .businessCode(200)
                .message("OK")
                .headers(headers)
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }

    /**
     * 添加 CORS 响应头
     */
    @NotNull
    protected ResponseEntity<String> addCorsHeaders(@NotNull ResponseEntity<String> response) {
        Map<String, String> headers = new java.util.HashMap<>(response.getHeaders());
        headers.put("Access-Control-Allow-Origin", getAllowedOrigins());
        headers.put("Access-Control-Allow-Methods", getAllowedMethods());
        headers.put("Access-Control-Allow-Headers", getAllowedHeaders());

        if (isAllowCredentials()) {
            headers.put("Access-Control-Allow-Credentials", "true");
        }

        Map<String, Object> protocolAttributes = new java.util.HashMap<>(response.getProtocolAttributes());
        protocolAttributes.put("statusCode", response.getStatusCode());
        protocolAttributes.put("statusMessage", response.getStatusMessage());

        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(response.getStatusCode())
                .statusMessage(response.getStatusMessage())
                .businessCode(response.getBusinessCode())
                .message(response.getMessage())
                .headers(headers)
                .body(response.getBody())
                .contentType(response.getContentType())
                .timestamp(response.getTimestamp())
                .protocolAttributes(protocolAttributes)
                .build();
    }
}
