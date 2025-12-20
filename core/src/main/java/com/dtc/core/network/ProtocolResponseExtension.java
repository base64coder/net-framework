package com.dtc.core.network;

import java.util.Map;

import com.dtc.api.annotations.NotNull;

/**
 * 协议响应扩展接口
 * 不同协议可以实现此接口添加特定功能
 * 
 * <p>实现此接口的类应该：
 * <ul>
 *   <li>提供协议特定的响应转换逻辑</li>
 *   <li>处理协议特定的属性</li>
 *   <li>支持双向转换（协议特定响应 ↔ ResponseEntity）</li>
 * </ul>
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public interface ProtocolResponseExtension {
    
    /**
     * 获取协议名称
     * 
     * @return 协议名称（如 "HTTP", "TCP", "UDP" 等）
     */
    @NotNull
    String getProtocol();
    
    /**
     * 从协议特定响应创建 ResponseEntity
     * 
     * @param protocolResponse 协议特定的响应对象（如 ResponseEntity, TcpMessage 等）
     * @return ResponseEntity 通用响应实体
     * @throws IllegalArgumentException 如果协议响应类型不支持
     */
    @NotNull
    <T> ResponseEntity<T> fromProtocolResponse(@NotNull Object protocolResponse);
    
    /**
     * 将 ResponseEntity 转换为协议特定响应
     * 
     * @param responseEntity 通用响应实体
     * @return 协议特定的响应对象
     * @throws IllegalArgumentException 如果协议不匹配
     */
    @NotNull
    Object toProtocolResponse(@NotNull ResponseEntity<?> responseEntity);
    
    /**
     * 获取协议特定属性
     * 
     * @param response 响应实体
     * @return 协议特定属性的映射
     */
    @NotNull
    Map<String, Object> getProtocolAttributes(@NotNull ResponseEntity<?> response);
}
