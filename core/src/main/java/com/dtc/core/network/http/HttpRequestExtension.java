package com.dtc.core.network.http;

import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.ProtocolRequestExtension;
import com.dtc.core.network.RequestEntity;

/**
 * HTTP 协议请求扩展实现
 * 提供 HTTP 协议特定的请求转换功能
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public class HttpRequestExtension implements ProtocolRequestExtension {
    
    @Override
    @NotNull
    public String getProtocol() {
        return "HTTP";
    }
    
    @Override
    @NotNull
    public <T> RequestEntity<T> fromProtocolRequest(@NotNull Object protocolRequest) {
        // HttpRequestEx 已废弃，不再支持从废弃类型转换
        // 如果传入的是 RequestEntity，直接返回
        if (protocolRequest instanceof RequestEntity) {
            @SuppressWarnings("unchecked")
            RequestEntity<T> entity = (RequestEntity<T>) protocolRequest;
            return entity;
        }
        throw new IllegalArgumentException("Unsupported protocol request type: " + 
            (protocolRequest != null ? protocolRequest.getClass().getName() : "null") + 
            ". Use RequestEntity instead of HttpRequestEx.");
    }
    
    @Override
    @NotNull
    public Object toProtocolRequest(@NotNull RequestEntity<?> requestEntity) {
        if (!"HTTP".equals(requestEntity.getProtocol()) && !"UNKNOWN".equals(requestEntity.getProtocol())) {
            throw new IllegalArgumentException("Request entity protocol mismatch. Expected HTTP, got: " + 
                requestEntity.getProtocol());
        }
        
        // HttpRequestEx 已废弃，直接返回 RequestEntity
        // 调用者应该直接使用 RequestEntity
        return requestEntity;
    }
    
    @Override
    @NotNull
    public Map<String, Object> getProtocolAttributes(@NotNull RequestEntity<?> request) {
        return request.getProtocolAttributes();
    }
}
