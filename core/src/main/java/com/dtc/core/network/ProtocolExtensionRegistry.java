package com.dtc.core.network;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 协议扩展注册表
 * 管理所有协议的请求和响应扩展实现
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public class ProtocolExtensionRegistry {
    
    private static final Logger log = LoggerFactory.getLogger(ProtocolExtensionRegistry.class);
    
    private final Map<String, ProtocolRequestExtension> requestExtensions = new ConcurrentHashMap<>();
    private final Map<String, ProtocolResponseExtension> responseExtensions = new ConcurrentHashMap<>();
    
    /**
     * 注册请求扩展
     */
    public void registerRequestExtension(@NotNull ProtocolRequestExtension extension) {
        String protocol = extension.getProtocol();
        requestExtensions.put(protocol, extension);
        log.info("Registered request extension for protocol: {}", protocol);
    }
    
    /**
     * 注册响应扩展
     */
    public void registerResponseExtension(@NotNull ProtocolResponseExtension extension) {
        String protocol = extension.getProtocol();
        responseExtensions.put(protocol, extension);
        log.info("Registered response extension for protocol: {}", protocol);
    }
    
    /**
     * 获取请求扩展
     */
    @Nullable
    public ProtocolRequestExtension getRequestExtension(@NotNull String protocol) {
        return requestExtensions.get(protocol);
    }
    
    /**
     * 获取响应扩展
     */
    @Nullable
    public ProtocolResponseExtension getResponseExtension(@NotNull String protocol) {
        return responseExtensions.get(protocol);
    }
    
    /**
     * 从协议特定请求创建 RequestEntity
     */
    @NotNull
    public <T> RequestEntity<T> fromProtocolRequest(@NotNull Object protocolRequest, @NotNull String protocol) {
        ProtocolRequestExtension extension = getRequestExtension(protocol);
        if (extension == null) {
            throw new IllegalArgumentException("No request extension registered for protocol: " + protocol);
        }
        return extension.fromProtocolRequest(protocolRequest);
    }
    
    /**
     * 将 RequestEntity 转换为协议特定请求
     */
    @NotNull
    public Object toProtocolRequest(@NotNull RequestEntity<?> requestEntity) {
        String protocol = requestEntity.getProtocol();
        ProtocolRequestExtension extension = getRequestExtension(protocol);
        if (extension == null) {
            throw new IllegalArgumentException("No request extension registered for protocol: " + protocol);
        }
        return extension.toProtocolRequest(requestEntity);
    }
    
    /**
     * 从协议特定响应创建 ResponseEntity
     */
    @NotNull
    public <T> ResponseEntity<T> fromProtocolResponse(@NotNull Object protocolResponse, @NotNull String protocol) {
        ProtocolResponseExtension extension = getResponseExtension(protocol);
        if (extension == null) {
            throw new IllegalArgumentException("No response extension registered for protocol: " + protocol);
        }
        return extension.fromProtocolResponse(protocolResponse);
    }
    
    /**
     * 将 ResponseEntity 转换为协议特定响应
     */
    @NotNull
    public Object toProtocolResponse(@NotNull ResponseEntity<?> responseEntity) {
        String protocol = responseEntity.getProtocol();
        ProtocolResponseExtension extension = getResponseExtension(protocol);
        if (extension == null) {
            throw new IllegalArgumentException("No response extension registered for protocol: " + protocol);
        }
        return extension.toProtocolResponse(responseEntity);
    }
}
