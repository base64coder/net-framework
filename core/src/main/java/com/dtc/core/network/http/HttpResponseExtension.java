package com.dtc.core.network.http;

import java.util.HashMap;
import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.ProtocolResponseExtension;
import com.dtc.core.network.ResponseEntity;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * HTTP 协议响应扩展实现
 * 提供 HTTP 协议特定的响应转换功能
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public class HttpResponseExtension implements ProtocolResponseExtension {
    
    private static final ObjectMapper objectMapper = new ObjectMapper();
    
    @Override
    @NotNull
    public String getProtocol() {
        return "HTTP";
    }
    
    @Override
    @NotNull
    public <T> ResponseEntity<T> fromProtocolResponse(@NotNull Object protocolResponse) {
        // HttpResponseEx 已废弃，不再支持从废弃类型转换
        // 如果传入的是 ResponseEntity，直接返回
        if (protocolResponse instanceof ResponseEntity) {
            @SuppressWarnings("unchecked")
            ResponseEntity<T> entity = (ResponseEntity<T>) protocolResponse;
            return entity;
        }
        throw new IllegalArgumentException("Unsupported protocol response type: " + 
            (protocolResponse != null ? protocolResponse.getClass().getName() : "null") + 
            ". Use ResponseEntity instead of HttpResponseEx.");
    }
    
    @Override
    @NotNull
    public Object toProtocolResponse(@NotNull ResponseEntity<?> responseEntity) {
        if (!"HTTP".equals(responseEntity.getProtocol()) && !"UNKNOWN".equals(responseEntity.getProtocol())) {
            throw new IllegalArgumentException("Response entity protocol mismatch. Expected HTTP, got: " + 
                responseEntity.getProtocol());
        }
        
        // HttpResponseEx 已废弃，直接返回 ResponseEntity
        // 调用者应该直接使用 ResponseEntity
        return responseEntity;
    }
    
    /**
     * 序列化业务响应字段为 JSON
     * 格式：{code, msg, data, errors}
     */
    @NotNull
    private String serializeBusinessResponse(@NotNull ResponseEntity<?> entity) {
        try {
            Map<String, Object> json = new HashMap<>();
            json.put("code", entity.getBusinessCode());
            json.put("msg", entity.getMessage());
            json.put("data", entity.getBody());
            if (entity.getErrors() != null && !entity.getErrors().isEmpty()) {
                json.put("errors", entity.getErrors());
            }
            return objectMapper.writeValueAsString(json);
        } catch (Exception e) {
            // 回退到简单序列化
            return String.format("{\"code\":%d,\"msg\":\"%s\",\"data\":%s}",
                entity.getBusinessCode(),
                entity.getMessage(),
                entity.getBody() != null ? "\"" + entity.getBody().toString() + "\"" : "null");
        }
    }
    
    @Override
    @NotNull
    public Map<String, Object> getProtocolAttributes(@NotNull ResponseEntity<?> response) {
        return response.getProtocolAttributes();
    }
}
