package com.dtc.core.network.response;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.i18n.I18nMessageHandler;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.inject.Inject;

/**
 * 响应转换器
 * 处理 ResponseEntity 的序列化和国际化
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public class ApiResponseConverter {
    
    private static final Logger log = LoggerFactory.getLogger(ApiResponseConverter.class);
    
    private final ObjectMapper objectMapper;
    private final I18nMessageHandler i18nHandler;
    
    @Inject
    public ApiResponseConverter(@NotNull ObjectMapper objectMapper, @NotNull I18nMessageHandler i18nHandler) {
        this.objectMapper = objectMapper;
        this.i18nHandler = i18nHandler;
    }
    
    /**
     * 处理 ResponseEntity 的序列化和国际化
     * 
     * @param responseEntity ResponseEntity
     * @param locale 语言环境（可选）
     * @return ResponseEntity<String> 序列化后的响应实体
     */
    @NotNull
    public <T> ResponseEntity<String> convert(@NotNull ResponseEntity<T> responseEntity, @Nullable Locale locale) {
        try {
            // 处理国际化
            ResponseEntity<T> processedEntity = i18nHandler.processResponseEntity(responseEntity, locale);
            if (processedEntity == null) {
                processedEntity = responseEntity;
            }
            
            // 序列化业务响应字段为 JSON
            String jsonBody = serializeBusinessResponse(processedEntity);
            
            // 构建新的 ResponseEntity<String>
            Map<String, String> headers = processedEntity.getHeaders() != null 
                ? new HashMap<>(processedEntity.getHeaders())
                : new HashMap<>();
            // 确保 Content-Type 被设置（如果 headers 中没有）
            if (!headers.containsKey("content-type") && processedEntity.getContentType() != null) {
                headers.put("content-type", processedEntity.getContentType());
            }
            if (!headers.containsKey("content-type")) {
                headers.put("content-type", "application/json; charset=utf-8");
            }
            
            Map<String, Object> protocolAttributes = new HashMap<>(processedEntity.getProtocolAttributes());
            protocolAttributes.put("statusCode", processedEntity.getStatusCode());
            protocolAttributes.put("statusMessage", processedEntity.getStatusMessage());
            
            return new ResponseEntity.Builder<String>()
                    .protocol(processedEntity.getProtocol())
                    .statusCode(processedEntity.getStatusCode())
                    .statusMessage(processedEntity.getStatusMessage())
                    .businessCode(processedEntity.getBusinessCode())
                    .message(processedEntity.getMessage())
                    .headers(headers)
                    .body(jsonBody)
                    .contentType("application/json; charset=utf-8")
                    .timestamp(processedEntity.getTimestamp())
                    .protocolAttributes(protocolAttributes)
                    .build();
                    
        } catch (Exception e) {
            log.error("Failed to process ResponseEntity", e);
            // 回退到简单响应
            return createFallbackResponse(responseEntity.getStatusCode(), "Failed to serialize response");
        }
    }
    
    /**
     * 序列化业务响应字段为 JSON
     * 格式：{code, msg, data, errors}
     */
    @NotNull
    private <T> String serializeBusinessResponse(@NotNull ResponseEntity<T> entity) throws Exception {
        ApiResponse<T> apiResponse = ApiResponse.fromResponseEntity(entity);
        return objectMapper.writeValueAsString(apiResponse);
    }
    
    /**
     * 从请求头中解析 Locale 并转换响应
     */
    @NotNull
    public <T> ResponseEntity<String> convert(@NotNull ResponseEntity<T> responseEntity, @Nullable String acceptLanguage) {
        Locale locale = acceptLanguage != null 
            ? I18nMessageHandler.parseLocale(acceptLanguage) 
            : Locale.getDefault();
        return convert(responseEntity, locale);
    }
    
    /**
     * 创建回退响应
     */
    @NotNull
    private ResponseEntity<String> createFallbackResponse(int statusCode, @NotNull String message) {
        try {
            String jsonBody = objectMapper.writeValueAsString(ApiResponse.fail(statusCode, message));
            
            Map<String, Object> protocolAttributes = new HashMap<>();
            protocolAttributes.put("statusCode", statusCode);
            protocolAttributes.put("statusMessage", message);
            
            return new ResponseEntity.Builder<String>()
                    .protocol("HTTP")
                    .statusCode(statusCode)
                    .statusMessage(message)
                    .businessCode(statusCode)
                    .message(message)
                    .headers(new HashMap<>())
                    .body(jsonBody)
                    .contentType("application/json; charset=utf-8")
                    .timestamp(System.currentTimeMillis())
                    .protocolAttributes(protocolAttributes)
                    .build();
        } catch (Exception e) {
            log.error("Failed to create fallback response", e);
            Map<String, Object> protocolAttributes = new HashMap<>();
            protocolAttributes.put("statusCode", 500);
            protocolAttributes.put("statusMessage", "Internal Server Error");
            
            return new ResponseEntity.Builder<String>()
                    .protocol("HTTP")
                    .statusCode(500)
                    .statusMessage("Internal Server Error")
                    .businessCode(500)
                    .message("Internal server error")
                    .headers(new HashMap<>())
                    .body("{\"code\":500,\"msg\":\"Internal server error\",\"data\":null}")
                    .contentType("application/json; charset=utf-8")
                    .timestamp(System.currentTimeMillis())
                    .protocolAttributes(protocolAttributes)
                    .build();
        }
    }
}
