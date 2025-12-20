package com.dtc.core.network.mqtt.message;

import com.dtc.api.annotations.NotNull;

/**
 * MQTT 消息基础接口
 * 
 * 所有 MQTT 消息类型都应实现此接口
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface MqttMessage {
    
    /**
     * 获取消息类型
     * 
     * @return 消息类型
     */
    @NotNull
    MqttMessageType getMessageType();
    
    /**
     * 获取协议版本
     * 
     * @return 协议版本
     */
    @NotNull
    MqttProtocolVersion getProtocolVersion();
    
    /**
     * 将消息编码为字节数组
     * 
     * @return 编码后的字节数组
     */
    @NotNull
    byte[] encode();
    
    /**
     * 获取消息的固定头部字节
     * 
     * @return 固定头部字节
     */
    byte getFixedHeaderByte();
    
    /**
     * 获取消息的剩余长度（可变头部 + 载荷）
     * 
     * @return 剩余长度
     */
    int getRemainingLength();
}
