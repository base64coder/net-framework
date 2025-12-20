package com.dtc.core.network;

import java.util.Map;

import com.dtc.api.annotations.NotNull;

/**
 * 协议请求扩展接口
 * 不同协议可以实现此接口添加特定功能
 * 
 * <p>实现此接口的类应该：
 * <ul>
 *   <li>提供协议特定的请求转换逻辑</li>
 *   <li>处理协议特定的属性</li>
 *   <li>支持双向转换（协议特定请求 ↔ RequestEntity）</li>
 * </ul>
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public interface ProtocolRequestExtension {
    
    /**
     * 获取协议名称
     * 
     * @return 协议名称（如 "HTTP", "TCP", "UDP" 等）
     */
    @NotNull
    String getProtocol();
    
    /**
     * 从协议特定请求创建 RequestEntity
     * 
     * @param protocolRequest 协议特定的请求对象（如 RequestEntity, TcpMessage 等）
     * @return RequestEntity 通用请求实体
     * @throws IllegalArgumentException 如果协议请求类型不支持
     */
    @NotNull
    <T> RequestEntity<T> fromProtocolRequest(@NotNull Object protocolRequest);
    
    /**
     * 将 RequestEntity 转换为协议特定请求
     * 
     * @param requestEntity 通用请求实体
     * @return 协议特定的请求对象
     * @throws IllegalArgumentException 如果协议不匹配
     */
    @NotNull
    Object toProtocolRequest(@NotNull RequestEntity<?> requestEntity);
    
    /**
     * 获取协议特定属性
     * 
     * @param request 请求实体
     * @return 协议特定属性的映射
     */
    @NotNull
    Map<String, Object> getProtocolAttributes(@NotNull RequestEntity<?> request);
}
