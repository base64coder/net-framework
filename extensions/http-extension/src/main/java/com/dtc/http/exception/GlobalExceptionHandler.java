package com.dtc.http.exception;

import com.dtc.annotations.web.ControllerAdvice;
import com.dtc.annotations.web.ExceptionHandler;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.http.HttpRequestEx;
import com.dtc.core.network.http.HttpResponseEx;
import com.dtc.core.network.http.HttpResponseExtension;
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
    
    private final HttpResponseExtension httpResponseExtension = new HttpResponseExtension();
    
    /**
     * 从请求中解析 Locale
     */
    @NotNull
    private Locale parseLocale(@NotNull HttpRequestEx request) {
        String acceptLanguage = request.getHeader("Accept-Language");
        return I18nMessageHandler.parseLocale(acceptLanguage);
    }
    
    /**
     * 将 ResponseEntity 转换为 HttpResponseEx
     */
    @NotNull
    private HttpResponseEx convertToHttpResponse(@NotNull ResponseEntity<?> responseEntity, @NotNull HttpRequestEx request) {
        ResponseEntity<?> convertedEntity;
        
        if (apiResponseConverter != null) {
            Locale locale = parseLocale(request);
            convertedEntity = apiResponseConverter.convert(responseEntity, locale);
        } else {
            // 使用 HttpResponseExtension 转换
            Object protocolResponse = httpResponseExtension.toProtocolResponse(responseEntity);
            // HttpResponseExtension 直接返回 ResponseEntity，不需要转换
            if (protocolResponse instanceof ResponseEntity) {
                convertedEntity = (ResponseEntity<?>) protocolResponse;
            } else {
                convertedEntity = responseEntity;
            }
        }
        
        // 将 ResponseEntity 转换为 HttpResponseEx
        return HttpResponseEx.builder()
                .statusCode(convertedEntity.getStatusCode())
                .statusMessage(convertedEntity.getStatusMessage())
                .body(convertedEntity.getBody() != null ? convertedEntity.getBody().toString() : null)
                .contentType(convertedEntity.getContentType())
                .timestamp(convertedEntity.getTimestamp())
                .build();
    }
    
    /**
     * 处理 ApiException
     */
    @ExceptionHandler(ApiException.class)
    public HttpResponseEx handleApiException(ApiException ex, HttpRequestEx request) {
        log.error("Handling ApiException for request: {} {}", request.getMethod(), request.getPath(), ex);
        
        // 使用核心全局异常处理器
        if (coreGlobalExceptionHandler != null) {
            RequestEntity<?> requestEntity = convertToRequestEntity(request);
            ResponseEntity<?> responseEntity = coreGlobalExceptionHandler.handleApiException(ex, requestEntity);
            return convertToHttpResponse(responseEntity, request);
        } else {
            // 回退到简单处理
            return handleApiExceptionSimple(ex, request);
        }
    }
    
    /**
     * 简单处理 ApiException（当核心处理器不可用时）
     */
    @NotNull
    private HttpResponseEx handleApiExceptionSimple(ApiException ex, HttpRequestEx request) {
        try {
            ResponseEntity.Builder<Object> builder = new ResponseEntity.Builder<Object>()
                .statusCode(ex.getHttpStatus())
                .businessCode(ex.getBusinessCode().getCode())
                .message(ex.getBusinessCode().getMessageKey())
                .contentType("application/json")
                .protocol("HTTP");
            
            if (ex.getErrorDetails() != null) {
                builder.errors(ex.getErrorDetails());
            }
            
            ResponseEntity<Object> responseEntity = builder.build();
            
            // 处理国际化
            if (i18nHandler != null) {
                Locale locale = parseLocale(request);
                responseEntity = i18nHandler.processResponseEntity(responseEntity, locale);
            }
            
            return convertToHttpResponse(responseEntity, request);
        } catch (Exception e) {
            log.error("Failed to serialize ApiException", e);
            return new HttpResponseEx.Builder()
                .statusCode(ex.getHttpStatus())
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
    public HttpResponseEx handleValidation(ConstraintViolationException ex, HttpRequestEx request) {
        List<ResponseEntity.ErrorDetail> errorDetails = new ArrayList<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String field = violation.getPropertyPath().toString();
            errorDetails.add(new ResponseEntity.ErrorDetail(
                BusinessCode.VALIDATION_ERROR.getMessageKey(),
                violation.getMessage(),
                List.of(field)
            ));
        }
        
        ResponseEntity.Builder<Object> builder = new ResponseEntity.Builder<Object>()
            .statusCode(BusinessCode.VALIDATION_ERROR.getCode())
            .businessCode(BusinessCode.VALIDATION_ERROR.getCode())
            .message(BusinessCode.VALIDATION_ERROR.getMessageKey())
            .errors(errorDetails)
            .contentType("application/json")
            .protocol("HTTP");
        
        ResponseEntity<Object> responseEntity = builder.build();
        
        // 处理国际化
        if (i18nHandler != null) {
            Locale locale = parseLocale(request);
            responseEntity = i18nHandler.processResponseEntity(responseEntity, locale);
        }
        
        return convertToHttpResponse(responseEntity, request);
    }
    
    /**
     * 处理非法参数异常
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public HttpResponseEx handleIllegalArgument(IllegalArgumentException ex, HttpRequestEx request) {
        log.warn("Illegal argument for request: {} {} - {}", 
            request.getMethod(), request.getPath(), ex.getMessage(), ex);
        
        ResponseEntity.Builder<Object> builder = new ResponseEntity.Builder<Object>()
            .statusCode(BusinessCode.INVALID_PARAMETER.getCode())
            .businessCode(BusinessCode.INVALID_PARAMETER.getCode())
            .message(ex.getMessage() != null ? ex.getMessage() : BusinessCode.INVALID_PARAMETER.getMessageKey())
            .contentType("application/json")
            .protocol("HTTP");
        
        ResponseEntity<Object> responseEntity = builder.build();
        
        // 处理国际化
        if (i18nHandler != null) {
            Locale locale = parseLocale(request);
            responseEntity = i18nHandler.processResponseEntity(responseEntity, locale);
        }
        
        return convertToHttpResponse(responseEntity, request);
    }
    
    /**
     * 处理资源未找到异常
     */
    @ExceptionHandler(NotFoundException.class)
    public HttpResponseEx handleNotFound(NotFoundException ex, HttpRequestEx request) {
        log.warn("Resource not found for request: {} {} - {}", 
            request.getMethod(), request.getPath(), ex.getMessage());
        
        ResponseEntity.Builder<Object> builder = new ResponseEntity.Builder<Object>()
            .statusCode(BusinessCode.NOT_FOUND.getCode())
            .businessCode(BusinessCode.NOT_FOUND.getCode())
            .message(ex.getMessage() != null ? ex.getMessage() : BusinessCode.NOT_FOUND.getMessageKey())
            .contentType("application/json")
            .protocol("HTTP");
        
        ResponseEntity<Object> responseEntity = builder.build();
        
        // 处理国际化
        if (i18nHandler != null) {
            Locale locale = parseLocale(request);
            responseEntity = i18nHandler.processResponseEntity(responseEntity, locale);
        }
        
        return convertToHttpResponse(responseEntity, request);
    }
    
    /**
     * 处理所有其他异常
     */
    @ExceptionHandler(Exception.class)
    public HttpResponseEx handleGeneric(Exception ex, HttpRequestEx request) {
        log.error("Unhandled exception for request: {} {}", request.getMethod(), request.getPath(), ex);
        
        // 使用核心全局异常处理器
        if (coreGlobalExceptionHandler != null) {
            RequestEntity<?> requestEntity = convertToRequestEntity(request);
            ResponseEntity<?> responseEntity = coreGlobalExceptionHandler.handleGeneric(ex, requestEntity);
            return convertToHttpResponse(responseEntity, request);
        } else {
            // 回退到简单处理
            ResponseEntity.Builder<Object> builder = new ResponseEntity.Builder<Object>()
                .statusCode(BusinessCode.INTERNAL_ERROR.getCode())
                .businessCode(BusinessCode.INTERNAL_ERROR.getCode())
                .message(BusinessCode.INTERNAL_ERROR.getMessageKey())
                .contentType("application/json")
                .protocol("HTTP");
            
            // 开发环境可以包含异常信息
            if (isDevelopmentMode()) {
                Map<String, Object> debugInfo = new HashMap<>();
                debugInfo.put("exception", ex.getClass().getName());
                debugInfo.put("detail", ex.getMessage());
                debugInfo.put("path", request.getPath());
                debugInfo.put("timestamp", System.currentTimeMillis());
                builder.body(debugInfo);
            }
            
            ResponseEntity<Object> responseEntity = builder.build();
            
            // 处理国际化
            if (i18nHandler != null) {
                Locale locale = parseLocale(request);
                responseEntity = i18nHandler.processResponseEntity(responseEntity, locale);
            }
            
            return convertToHttpResponse(responseEntity, request);
        }
    }
    
    /**
     * 将 HttpRequestEx 转换为 RequestEntity
     */
    @NotNull
    private RequestEntity<?> convertToRequestEntity(@NotNull HttpRequestEx request) {
        return new RequestEntity.Builder<>()
            .protocol("HTTP")
            .path(request.getPath())
            .headers(request.getHeaders())
            .body(request.getBody())
            .contentType(request.getContentType())
            .clientId(request.getClientId())
            .timestamp(request.getTimestamp())
            .build();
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
