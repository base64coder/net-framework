package com.dtc.core.web.exception;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;

/**
 * 全局异常处理器
 * 
 * 提供统一的异常处理和错误响应格式
 * 提供全局异常处理机制，统一处理应用中的异常
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class GlobalExceptionHandler {
    
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    
    // 异常类型到错误码的映射
    private static final Map<Class<? extends Throwable>, ErrorCode> EXCEPTION_ERROR_CODE_MAP = new ConcurrentHashMap<>();
    
    static {
        // 注册默认异常映射
        registerExceptionMapping(IllegalArgumentException.class, ErrorCode.INVALID_PARAMETER);
        registerExceptionMapping(NullPointerException.class, ErrorCode.INTERNAL_ERROR);
        registerExceptionMapping(IllegalStateException.class, ErrorCode.INVALID_STATE);
        registerExceptionMapping(SecurityException.class, ErrorCode.UNAUTHORIZED);
    }
    
    /**
     * 处理异常并返回统一的错误响应
     */
    @NotNull
    public static ResponseEntity<String> handleException(@NotNull RequestEntity<?> request, @NotNull Throwable ex) {
        ErrorCode errorCode = getErrorCode(ex);
        String message = ex.getMessage() != null ? ex.getMessage() : errorCode.getDefaultMessage();
        
        Object method = request.getProtocolAttribute("method");
        String methodStr = method instanceof String ? (String) method : "UNKNOWN";
        log.error("Handling exception for request: {} {}", methodStr, request.getPath(), ex);
        
        // 构建错误响应
        Map<String, Object> errorBody = new HashMap<>();
        errorBody.put("error", errorCode.getCode());
        errorBody.put("message", message);
        errorBody.put("path", request.getPath());
        errorBody.put("timestamp", System.currentTimeMillis());
        
        // 开发环境可以包含堆栈信息
        if (isDevelopmentMode()) {
            errorBody.put("exception", ex.getClass().getName());
            errorBody.put("stackTrace", getStackTrace(ex));
        }
        
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json; charset=utf-8");
        
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", errorCode.getHttpStatus());
        protocolAttributes.put("statusMessage", errorCode.getDefaultMessage());
        
        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(errorCode.getHttpStatus())
                .statusMessage(errorCode.getDefaultMessage())
                .businessCode(errorCode.getHttpStatus())
                .message(message)
                .headers(headers)
                .body(serializeToJson(errorBody))
                .contentType("application/json; charset=utf-8")
                .protocolAttributes(protocolAttributes)
                .build();
    }
    
    /**
     * 注册异常类型到错误码的映射
     */
    public static void registerExceptionMapping(Class<? extends Throwable> exceptionType, ErrorCode errorCode) {
        EXCEPTION_ERROR_CODE_MAP.put(exceptionType, errorCode);
    }
    
    /**
     * 获取异常对应的错误码
     */
    private static ErrorCode getErrorCode(Throwable ex) {
        // 查找精确匹配
        ErrorCode errorCode = EXCEPTION_ERROR_CODE_MAP.get(ex.getClass());
        if (errorCode != null) {
            return errorCode;
        }
        
        // 查找父类匹配
        for (Map.Entry<Class<? extends Throwable>, ErrorCode> entry : EXCEPTION_ERROR_CODE_MAP.entrySet()) {
            if (entry.getKey().isAssignableFrom(ex.getClass())) {
                return entry.getValue();
            }
        }
        
        // 默认错误码
        return ErrorCode.INTERNAL_ERROR;
    }
    
    /**
     * 检查是否为开发模式
     */
    private static boolean isDevelopmentMode() {
        String env = System.getProperty("app.environment", "production");
        return "development".equalsIgnoreCase(env) || "dev".equalsIgnoreCase(env);
    }
    
    /**
     * 获取堆栈信息
     */
    private static String getStackTrace(Throwable ex) {
        java.io.StringWriter sw = new java.io.StringWriter();
        java.io.PrintWriter pw = new java.io.PrintWriter(sw);
        ex.printStackTrace(pw);
        return sw.toString();
    }
    
    /**
     * 序列化为 JSON（简化实现）
     */
    private static String serializeToJson(Map<String, Object> map) {
        // 简化实现，实际应该使用 Jackson 等库
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (!first) {
                sb.append(",");
            }
            sb.append("\"").append(entry.getKey()).append("\":");
            Object value = entry.getValue();
            if (value instanceof String) {
                sb.append("\"").append(escapeJson((String) value)).append("\"");
            } else {
                sb.append(value);
            }
            first = false;
        }
        sb.append("}");
        return sb.toString();
    }
    
    private static String escapeJson(String str) {
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }
    
    /**
     * 错误码枚举
     */
    public enum ErrorCode {
        // 4xx 客户端错误
        INVALID_PARAMETER(400, "INVALID_PARAMETER", "Invalid parameter"),
        UNAUTHORIZED(401, "UNAUTHORIZED", "Unauthorized"),
        FORBIDDEN(403, "FORBIDDEN", "Forbidden"),
        NOT_FOUND(404, "NOT_FOUND", "Resource not found"),
        METHOD_NOT_ALLOWED(405, "METHOD_NOT_ALLOWED", "Method not allowed"),
        CONFLICT(409, "CONFLICT", "Resource conflict"),
        INVALID_STATE(422, "INVALID_STATE", "Invalid state"),
        
        // 5xx 服务器错误
        INTERNAL_ERROR(500, "INTERNAL_ERROR", "Internal server error"),
        SERVICE_UNAVAILABLE(503, "SERVICE_UNAVAILABLE", "Service unavailable");
        
        private final int httpStatus;
        private final String code;
        private final String defaultMessage;
        
        ErrorCode(int httpStatus, String code, String defaultMessage) {
            this.httpStatus = httpStatus;
            this.code = code;
            this.defaultMessage = defaultMessage;
        }
        
        public int getHttpStatus() {
            return httpStatus;
        }
        
        public String getCode() {
            return code;
        }
        
        public String getDefaultMessage() {
            return defaultMessage;
        }
    }
}

