package com.dtc.core.network.mqtt.codec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 消息解码器（统一入口）
 * 
 * 根据协议版本自动选择对应的解码器
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class MqttDecoder {
    
    private static final Logger log = LoggerFactory.getLogger(MqttDecoder.class);
    
    /**
     * 解码 MQTT 消息（自动检测协议版本）
     * 
     * @param buffer 字节缓冲区
     * @return MQTT 消息，如果解码失败返回 null
     */
    @Nullable
    public static MqttMessage decode(@NotNull ByteBuf buffer) {
        if (buffer.readableBytes() < 2) {
            return null;
        }
        
        // 保存读取位置
        int readerIndex = buffer.readerIndex();
        
        // 读取固定头部
        byte fixedHeader = buffer.getByte(readerIndex);
        int messageType = (fixedHeader >> 4) & 0x0F;
        
        // 如果是 CONNECT 消息，需要检测协议版本
        if (messageType == 1) { // CONNECT
            return decodeConnectMessage(buffer);
        }
        
        // 对于非 CONNECT 消息，需要从上下文获取协议版本
        // 简化实现：先尝试 MQTT 5.0，如果失败再尝试 3.1.1
        MqttMessage message = Mqtt5Decoder.decode(buffer);
        if (message != null) {
            return message;
        }
        
        // 回退到 MQTT 3.1.1
        buffer.readerIndex(readerIndex);
        return Mqtt3Decoder.decode(buffer);
    }
    
    /**
     * 解码 CONNECT 消息（检测协议版本）
     */
    @Nullable
    private static MqttMessage decodeConnectMessage(@NotNull ByteBuf buffer) {
        int readerIndex = buffer.readerIndex();
        
        try {
            // 读取固定头部
            byte fixedHeader = buffer.readByte();
            
            // 读取剩余长度
            int remainingLength = MqttCodecUtil.readRemainingLength(buffer);
            if (remainingLength < 0) {
                return null;
            }
            
            // 读取协议名称
            String protocolName = MqttCodecUtil.readUtf8String(buffer);
            if (protocolName == null || !"MQTT".equals(protocolName)) {
                buffer.readerIndex(readerIndex);
                return null;
            }
            
            // 读取协议级别
            if (buffer.readableBytes() < 1) {
                buffer.readerIndex(readerIndex);
                return null;
            }
            
            int protocolLevel = buffer.readUnsignedByte();
            
            // 根据协议级别选择解码器
            buffer.readerIndex(readerIndex);
            
            if (protocolLevel == 5) {
                // MQTT 5.0
                return Mqtt5Decoder.decode(buffer);
            } else if (protocolLevel == 4 || protocolLevel == 3) {
                // MQTT 3.1.1 或 3.1
                return Mqtt3Decoder.decode(buffer);
            } else {
                log.warn("Unsupported protocol level: {}", protocolLevel);
                return null;
            }
        } catch (Exception e) {
            log.error("Error detecting protocol version", e);
            buffer.readerIndex(readerIndex);
            return null;
        }
    }
    
    /**
     * 根据协议版本解码消息
     * 
     * @param buffer 字节缓冲区
     * @param protocolVersion 协议版本
     * @return MQTT 消息
     */
    @Nullable
    public static MqttMessage decode(@NotNull ByteBuf buffer, @NotNull MqttProtocolVersion protocolVersion) {
        switch (protocolVersion) {
            case MQTT_5_0:
                return Mqtt5Decoder.decode(buffer);
            case MQTT_3_1_1:
            case MQTT_3_1:
                return Mqtt3Decoder.decode(buffer);
            default:
                log.warn("Unsupported protocol version: {}", protocolVersion);
                return null;
        }
    }
}
