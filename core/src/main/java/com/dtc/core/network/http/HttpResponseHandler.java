package com.dtc.core.network.http;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.ResponseEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * HTTP 响应处理器
 * 处理 HTTP 响应的创建、序列化和发送
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class HttpResponseHandler {

    private static final Logger log = LoggerFactory.getLogger(HttpResponseHandler.class);

    private final ObjectMapper objectMapper;
    private final AtomicLong sentResponses = new AtomicLong(0);
    private final AtomicLong errorResponses = new AtomicLong(0);

    @Inject
    public HttpResponseHandler() {
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 发送响应
     * 
     * @param clientId 客户端ID
     * @param response HTTP 响应实体
     */
    public void sendResponse(@NotNull String clientId, @NotNull ResponseEntity<String> response) {
        try {
            sentResponses.incrementAndGet();

            if (response.getStatusCode() >= 500 && response.getStatusCode() < 600) {
                errorResponses.incrementAndGet();
            }

            log.debug("Sending HTTP response to client: {} (status: {})", clientId, response.getStatusCode());

            // 可以通过路由管理器实现更复杂的响应发送逻辑
            // 例如通过 Netty Channel 发送响应
        } catch (Exception e) {
            log.error("Error sending HTTP response to client: {}", clientId, e);
        }
    }

    /**
     * 创建成功响应
     */
    @NotNull
    public ResponseEntity<String> createSuccessResponse(@Nullable Object data) {
        return createJsonResponse(200, data);
    }

    /**
     * 创建创建成功响应
     */
    @NotNull
    public ResponseEntity<String> createCreatedResponse(@Nullable Object data) {
        return createJsonResponse(201, data);
    }

    /**
     * 创建无内容响应
     */
    @NotNull
    public ResponseEntity<String> createNoContentResponse() {
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", 204);
        protocolAttributes.put("statusMessage", "No Content");
        
        return new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(204)
            .statusMessage("No Content")
            .businessCode(204)
            .message("No Content")
            .protocolAttributes(protocolAttributes)
            .build();
    }

    /**
     * 创建错误响应
     */
    @NotNull
    public ResponseEntity<String> createErrorResponse(int statusCode, @NotNull String error, @Nullable String message) {
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", statusCode);
        protocolAttributes.put("statusMessage", error);
        
        return new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(statusCode)
            .statusMessage(error)
            .businessCode(statusCode)
            .message(message != null ? message : error)
            .contentType("application/json; charset=utf-8")
            .body(createErrorJson(error, message))
            .protocolAttributes(protocolAttributes)
            .build();
    }

    /**
     * 创建 400 错误响应
     */
    @NotNull
    public ResponseEntity<String> createBadRequestResponse(@Nullable String message) {
        return createErrorResponse(400, "Bad Request", message);
    }

    /**
     * 创建 401 错误响应
     */
    @NotNull
    public ResponseEntity<String> createUnauthorizedResponse(@Nullable String message) {
        return createErrorResponse(401, "Unauthorized", message);
    }

    /**
     * 创建 403 错误响应
     */
    @NotNull
    public ResponseEntity<String> createForbiddenResponse(@Nullable String message) {
        return createErrorResponse(403, "Forbidden", message);
    }

    /**
     * 创建 404 错误响应
     */
    @NotNull
    public ResponseEntity<String> createNotFoundResponse(@Nullable String message) {
        return createErrorResponse(404, "Not Found", message);
    }

    /**
     * 创建 405 错误响应
     */
    @NotNull
    public ResponseEntity<String> createMethodNotAllowedResponse(@Nullable String message) {
        return createErrorResponse(405, "Method Not Allowed", message);
    }

    /**
     * 创建 409 错误响应
     */
    @NotNull
    public ResponseEntity<String> createConflictResponse(@Nullable String message) {
        return createErrorResponse(409, "Conflict", message);
    }

    /**
     * 创建 500 错误响应
     */
    @NotNull
    public ResponseEntity<String> createInternalServerErrorResponse(@Nullable String message) {
        return createErrorResponse(500, "Internal Server Error", message);
    }

    /**
     * 创建 JSON 响应
     */
    @NotNull
    public ResponseEntity<String> createJsonResponse(int statusCode, @Nullable Object data) {
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", statusCode);
        protocolAttributes.put("statusMessage", getStatusMessage(statusCode));
        
        return new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(statusCode)
            .statusMessage(getStatusMessage(statusCode))
            .businessCode(statusCode)
            .message(getStatusMessage(statusCode))
            .contentType("application/json; charset=utf-8")
            .body(serializeToJson(data))
            .protocolAttributes(protocolAttributes)
            .build();
    }

    /**
     * 创建文本响应
     */
    @NotNull
    public ResponseEntity<String> createTextResponse(int statusCode, @NotNull String text) {
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", statusCode);
        protocolAttributes.put("statusMessage", getStatusMessage(statusCode));
        
        return new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(statusCode)
            .statusMessage(getStatusMessage(statusCode))
            .businessCode(statusCode)
            .message(getStatusMessage(statusCode))
            .contentType("text/plain; charset=utf-8")
            .body(text)
            .protocolAttributes(protocolAttributes)
            .build();
    }

    /**
     * 创建 HTML 响应
     */
    @NotNull
    public ResponseEntity<String> createHtmlResponse(int statusCode, @NotNull String html) {
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", statusCode);
        protocolAttributes.put("statusMessage", getStatusMessage(statusCode));
        
        return new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(statusCode)
            .statusMessage(getStatusMessage(statusCode))
            .businessCode(statusCode)
            .message(getStatusMessage(statusCode))
            .contentType("text/html; charset=utf-8")
            .body(html)
            .protocolAttributes(protocolAttributes)
            .build();
    }

    /**
     * 创建 XML 响应
     */
    @NotNull
    public ResponseEntity<String> createXmlResponse(int statusCode, @NotNull String xml) {
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", statusCode);
        protocolAttributes.put("statusMessage", getStatusMessage(statusCode));
        
        return new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(statusCode)
            .statusMessage(getStatusMessage(statusCode))
            .businessCode(statusCode)
            .message(getStatusMessage(statusCode))
            .contentType("application/xml; charset=utf-8")
            .body(xml)
            .protocolAttributes(protocolAttributes)
            .build();
    }

    /**
     * 创建重定向响应
     */
    @NotNull
    public ResponseEntity<String> createRedirectResponse(@NotNull String location) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Location", location);
        
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", 302);
        protocolAttributes.put("statusMessage", "Found");
        
        return new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(302)
            .statusMessage("Found")
            .businessCode(302)
            .message("Found")
            .headers(headers)
            .protocolAttributes(protocolAttributes)
            .build();
    }

    /**
     * 创建永久重定向响应
     */
    @NotNull
    public ResponseEntity<String> createPermanentRedirectResponse(@NotNull String location) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Location", location);
        
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", 301);
        protocolAttributes.put("statusMessage", "Moved Permanently");
        
        return new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(301)
            .statusMessage("Moved Permanently")
            .businessCode(301)
            .message("Moved Permanently")
            .headers(headers)
            .protocolAttributes(protocolAttributes)
            .build();
    }
    
    /**
     * 获取状态消息
     */
    @NotNull
    private String getStatusMessage(int statusCode) {
        switch (statusCode) {
            case 200: return "OK";
            case 201: return "Created";
            case 204: return "No Content";
            case 400: return "Bad Request";
            case 401: return "Unauthorized";
            case 403: return "Forbidden";
            case 404: return "Not Found";
            case 405: return "Method Not Allowed";
            case 409: return "Conflict";
            case 500: return "Internal Server Error";
            default: return "Unknown";
        }
    }

    /**
     * 序列化对象为 JSON
     */
    @NotNull
    public String serializeToJson(@Nullable Object data) {
        if (data == null) {
            return "null";
        }

        try {
            return objectMapper.writeValueAsString(data);
        } catch (Exception e) {
            log.error("Error serializing object to JSON", e);
            return "{}";
        }
    }

    /**
     * 创建错误 JSON
     */
    @NotNull
    private String createErrorJson(@NotNull String error, @Nullable String message) {
        try {
            Map<String, Object> errorMap = new java.util.HashMap<>();
            errorMap.put("error", error);
            errorMap.put("message", message != null ? message : "");
            errorMap.put("timestamp", System.currentTimeMillis());
            return objectMapper.writeValueAsString(errorMap);
        } catch (Exception e) {
            return "{\"error\":\"" + error + "\",\"message\":\"" + (message != null ? message : "") + "\"}";
        }
    }

    /**
     * 添加 CORS 头部
     */
    @NotNull
    public ResponseEntity<String> addCorsHeaders(@NotNull ResponseEntity<String> response) {
        Map<String, String> headers = new HashMap<>(response.getHeaders());
        headers.put("Access-Control-Allow-Origin", "*");
        headers.put("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        headers.put("Access-Control-Allow-Headers", "Content-Type, Authorization");
        
        return new ResponseEntity.Builder<String>()
            .protocol(response.getProtocol())
            .statusCode(response.getStatusCode())
            .statusMessage(response.getStatusMessage())
            .businessCode(response.getBusinessCode())
            .message(response.getMessage())
            .headers(headers)
            .body(response.getBody())
            .contentType(response.getContentType())
            .timestamp(response.getTimestamp())
            .protocolAttributes(response.getProtocolAttributes())
            .build();
    }

    /**
     * 添加缓存头部
     */
    @NotNull
    public ResponseEntity<String> addCacheHeaders(@NotNull ResponseEntity<String> response, int maxAge) {
        Map<String, String> headers = new HashMap<>(response.getHeaders());
        headers.put("Cache-Control", "public, max-age=" + maxAge);
        headers.put("Expires", new java.util.Date(System.currentTimeMillis() + maxAge * 1000L).toString());
        
        return new ResponseEntity.Builder<String>()
            .protocol(response.getProtocol())
            .statusCode(response.getStatusCode())
            .statusMessage(response.getStatusMessage())
            .businessCode(response.getBusinessCode())
            .message(response.getMessage())
            .headers(headers)
            .body(response.getBody())
            .contentType(response.getContentType())
            .timestamp(response.getTimestamp())
            .protocolAttributes(response.getProtocolAttributes())
            .build();
    }

    /**
     * 添加安全头部
     */
    @NotNull
    public ResponseEntity<String> addSecurityHeaders(@NotNull ResponseEntity<String> response) {
        Map<String, String> headers = new HashMap<>(response.getHeaders());
        headers.put("X-Content-Type-Options", "nosniff");
        headers.put("X-Frame-Options", "DENY");
        headers.put("X-XSS-Protection", "1; mode=block");
        headers.put("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        
        return new ResponseEntity.Builder<String>()
            .protocol(response.getProtocol())
            .statusCode(response.getStatusCode())
            .statusMessage(response.getStatusMessage())
            .businessCode(response.getBusinessCode())
            .message(response.getMessage())
            .headers(headers)
            .body(response.getBody())
            .contentType(response.getContentType())
            .timestamp(response.getTimestamp())
            .protocolAttributes(response.getProtocolAttributes())
            .build();
    }

    /**
     * 获取响应统计信息
     */
    @NotNull
    public HttpResponseStats getStats() {
        return new HttpResponseStats(sentResponses.get(), errorResponses.get());
    }

    /**
     * HTTP 响应统计信息
     */
    public static class HttpResponseStats {
        private final long sentResponses;
        private final long errorResponses;

        public HttpResponseStats(long sentResponses, long errorResponses) {
            this.sentResponses = sentResponses;
            this.errorResponses = errorResponses;
        }

        public long getSentResponses() {
            return sentResponses;
        }

        public long getErrorResponses() {
            return errorResponses;
        }

        public double getErrorRate() {
            return sentResponses > 0 ? (double) errorResponses / sentResponses : 0.0;
        }

        @Override
        public String toString() {
            return String.format("HttpResponseStats{sent=%d, errors=%d, errorRate=%.2f%%}", sentResponses,
                    errorResponses, getErrorRate() * 100);
        }
    }
}
