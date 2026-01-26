package com.dtc.http.exception;

import com.dtc.annotations.web.ControllerAdvice;
import com.dtc.annotations.web.ExceptionHandler;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.web.exception.ApiException;
import com.dtc.core.web.i18n.I18nMessageHandler;
import com.dtc.core.web.response.ApiResponseConverter;
import com.dtc.core.web.response.BusinessCode;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * HTTP 扩展全局异常处理器
 * 统一处理 HTTP 协议中的异常，提供标准化的错误响应
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@ControllerAdvice
@Singleton
public class GlobalExceptionHandler {
    
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    
    @Nullable
    @Inject
    private ApiResponseConverter apiResponseConverter;
    
    @Nullable
    @Inject
    private I18nMessageHandler i18nHandler;
    
    @Nullable
    @Inject
    private com.dtc.core.network.exception.GlobalExceptionHandler coreGlobalExceptionHandler;
    
    /**
     * 从请求中解析 Locale
     */
    @NotNull
    private Locale parseLocale(@NotNull RequestEntity<?> request) {
        String acceptLanguage = request.getHeader("Accept-Language");
        return I18nMessageHandler.parseLocale(acceptLanguage);
    }
    
    /**
     * 处理响应实体（应用国际化等转换）
     */
    @NotNull
    private ResponseEntity<String> processResponse(@NotNull ResponseEntity<?> responseEntity, @NotNull RequestEntity<?> request) {
        ResponseEntity<?> processedEntity = responseEntity;
        
        // 应用 ApiResponseConverter（如果可用）
        if (apiResponseConverter != null) {
            Locale locale = parseLocale(request);
            processedEntity = apiResponseConverter.convert(responseEntity, locale);
        }
        
        // 处理国际化
        if (i18nHandler != null) {
            Locale locale = parseLocale(request);
            processedEntity = i18nHandler.processResponseEntity(processedEntity, locale);
        }
        
        // 确保返回 ResponseEntity<String>
        @SuppressWarnings("unchecked")
        ResponseEntity<String> result = (ResponseEntity<String>) processedEntity;
        return result;
    }
    
    /**
     * 处理 ApiException
     */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<String> handleApiException(ApiException ex, RequestEntity<?> request) {
        log.error("Handling ApiException for request: {} {}", request.getMethod(), request.getPath(), ex);
        
        // 使用核心全局异常处理器
        if (coreGlobalExceptionHandler != null) {
            ResponseEntity<?> responseEntity = coreGlobalExceptionHandler.handleApiException(ex, request);
            return processResponse(responseEntity, request);
        } else {
            // 回退到简单处理
            return handleApiExceptionSimple(ex, request);
        }
    }
    
    /**
     * 简单处理 ApiException（当核心处理器不可用时）
     */
    @NotNull
    private ResponseEntity<String> handleApiExceptionSimple(ApiException ex, RequestEntity<?> request) {
        try {
            ResponseEntity.Builder<String> builder = new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(ex.getHttpStatus())
                .statusMessage("Error")
                .businessCode(ex.getBusinessCode().getCode())
                .message(ex.getBusinessCode().getMessageKey())
                .contentType("application/json");
            
            if (ex.getErrorDetails() != null) {
                builder.errors(ex.getErrorDetails());
            }
            
            ResponseEntity<String> responseEntity = builder.build();
            return processResponse(responseEntity, request);
        } catch (Exception e) {
            log.error("Failed to serialize ApiException", e);
            return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(ex.getHttpStatus())
                .statusMessage("Error")
                .businessCode(ex.getBusinessCode().getCode())
                .message(ex.getBusinessCode().getDefaultMessage())
                .body("{\"code\":" + ex.getBusinessCode().getCode() + 
                      ",\"msg\":\"" + ex.getBusinessCode().getDefaultMessage() + "\",\"data\":null}")
                .contentType("application/json")
                .build();
        }
    }
    
    /**
     * 处理参数验证异常
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<String> handleValidation(ConstraintViolationException ex, RequestEntity<?> request) {
        List<ResponseEntity.ErrorDetail> errorDetails = new ArrayList<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String field = violation.getPropertyPath().toString();
            errorDetails.add(new ResponseEntity.ErrorDetail(
                BusinessCode.VALIDATION_ERROR.getMessageKey(),
                violation.getMessage(),
                List.of(field)
            ));
        }
        
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(BusinessCode.VALIDATION_ERROR.getCode())
            .statusMessage("Validation Error")
            .businessCode(BusinessCode.VALIDATION_ERROR.getCode())
            .message(BusinessCode.VALIDATION_ERROR.getMessageKey())
            .errors(errorDetails)
            .contentType("application/json")
            .build();
        
        return processResponse(responseEntity, request);
    }
    
    /**
     * 处理非法参数异常
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleIllegalArgument(IllegalArgumentException ex, RequestEntity<?> request) {
        log.warn("Illegal argument for request: {} {} - {}", 
            request.getMethod(), request.getPath(), ex.getMessage(), ex);
        
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(BusinessCode.INVALID_PARAMETER.getCode())
            .statusMessage("Invalid Parameter")
            .businessCode(BusinessCode.INVALID_PARAMETER.getCode())
            .message(ex.getMessage() != null ? ex.getMessage() : BusinessCode.INVALID_PARAMETER.getMessageKey())
            .contentType("application/json")
            .build();
        
        return processResponse(responseEntity, request);
    }
    
    /**
     * 处理资源未找到异常
     */
    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<String> handleNotFound(NotFoundException ex, RequestEntity<?> request) {
        log.warn("Resource not found for request: {} {} - {}", 
            request.getMethod(), request.getPath(), ex.getMessage());
        
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(BusinessCode.NOT_FOUND.getCode())
            .statusMessage("Not Found")
            .businessCode(BusinessCode.NOT_FOUND.getCode())
            .message(ex.getMessage() != null ? ex.getMessage() : BusinessCode.NOT_FOUND.getMessageKey())
            .contentType("application/json")
            .build();
        
        return processResponse(responseEntity, request);
    }
    
    /**
     * 处理所有其他异常
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleGeneric(Exception ex, RequestEntity<?> request) {
        log.error("Unhandled exception for request: {} {}", request.getMethod(), request.getPath(), ex);
        
        // 使用核心全局异常处理器
        if (coreGlobalExceptionHandler != null) {
            ResponseEntity<?> responseEntity = coreGlobalExceptionHandler.handleGeneric(ex, request);
            return processResponse(responseEntity, request);
        } else {
            // 回退到简单处理
            ResponseEntity.Builder<String> builder = new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(BusinessCode.INTERNAL_ERROR.getCode())
                .statusMessage("Internal Server Error")
                .businessCode(BusinessCode.INTERNAL_ERROR.getCode())
                .message(BusinessCode.INTERNAL_ERROR.getMessageKey())
                .contentType("application/json");
            
            // 开发环境可以包含异常信息
            if (isDevelopmentMode()) {
                Map<String, Object> debugInfo = new HashMap<>();
                debugInfo.put("exception", ex.getClass().getName());
                debugInfo.put("detail", ex.getMessage());
                debugInfo.put("path", request.getPath());
                debugInfo.put("timestamp", System.currentTimeMillis());
                try {
                    ObjectMapper mapper = new ObjectMapper();
                    builder.body(mapper.writeValueAsString(debugInfo));
                } catch (Exception e) {
                    builder.body("{\"error\":\"Internal Server Error\"}");
                }
            }
            
            ResponseEntity<String> responseEntity = builder.build();
            return processResponse(responseEntity, request);
        }
    }
    
    private boolean isDevelopmentMode() {
        String env = System.getProperty("app.environment", "production");
        return "development".equalsIgnoreCase(env) || "dev".equalsIgnoreCase(env);
    }
    
    /**
     * 资源未找到异常（已废弃，请使用 ApiException）
     * 
     * @deprecated 使用 {@link ApiException} 替代
     */
    @Deprecated
    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String message) {
            super(message);
        }
    }
}
