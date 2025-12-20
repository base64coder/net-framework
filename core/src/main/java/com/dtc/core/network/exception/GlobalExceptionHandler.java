package com.dtc.core.network.exception;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.web.exception.ApiException;
import com.dtc.core.web.i18n.I18nMessageHandler;
import com.dtc.core.web.response.BusinessCode;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

/**
 * 全局异常处理器（协议无关）
 * 所有协议统一使用此处理器
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
@Singleton
public class GlobalExceptionHandler {
    
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    
    @Nullable
    @Inject
    private I18nMessageHandler i18nHandler;
    
    /**
     * 处理 ApiException（所有协议通用）
     * 
     * @param ex 异常对象
     * @param request 请求实体（可选）
     * @return 响应实体
     */
    @NotNull
    public <T> ResponseEntity<T> handleApiException(
            @NotNull ApiException ex,
            @Nullable RequestEntity<?> request) {
        
        log.error("Handling ApiException: {} - {}", ex.getBusinessCode().getMessageKey(), ex.getMessage(), ex);
        
        // 处理国际化
        Locale locale = parseLocale(request);
        
        // 使用国际化处理器处理异常
        if (i18nHandler != null) {
            ResponseEntity<T> processedEntity = i18nHandler.processException(ex, locale);
            if (processedEntity != null) {
                // 更新协议信息
                return new ResponseEntity.Builder<T>(processedEntity)
                    .protocol(request != null ? request.getProtocol() : "UNKNOWN")
                    .contentType("application/json")
                    .build();
            }
            // 如果 processedEntity 为 null，回退到默认处理
        }
        
        // 回退到默认处理
        {
            // 回退到默认处理
            int statusCode = ex.getHttpStatus();
            ResponseEntity.Builder<T> builder = new ResponseEntity.Builder<T>()
                .statusCode(statusCode)
                .statusMessage(ex.getBusinessCode().getDefaultMessage())
                .businessCode(ex.getBusinessCode().getCode())
                .message(ex.getBusinessCode().getMessageKey())
                .contentType("application/json")
                .protocol(request != null ? request.getProtocol() : "UNKNOWN");
            
            // 添加错误详情
            if (ex.getErrorDetails() != null) {
                builder.errors(ex.getErrorDetails());
            }
            
            return builder.build();
        }
    }
    
    /**
     * 处理所有其他异常，转换为 ApiException
     * 
     * @param ex 异常对象
     * @param request 请求实体（可选）
     * @return 响应实体
     */
    @NotNull
    public <T> ResponseEntity<T> handleGeneric(
            @NotNull Exception ex,
            @Nullable RequestEntity<?> request) {
        
        log.error("Handling generic exception", ex);
        
        // 转换为 ApiException
        ApiException apiException;
        if (ex instanceof ApiException) {
            apiException = (ApiException) ex;
        } else {
            apiException = new ApiException(BusinessCode.INTERNAL_ERROR, ex);
        }
        
        return handleApiException(apiException, request);
    }
    
    /**
     * 从请求中解析 Locale
     */
    @NotNull
    private Locale parseLocale(@Nullable RequestEntity<?> request) {
        if (request == null) {
            return Locale.getDefault();
        }
        
        String acceptLanguage = request.getHeader("Accept-Language");
        return I18nMessageHandler.parseLocale(acceptLanguage);
    }
}
