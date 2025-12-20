package com.dtc.core.network.mqtt.codec;

import java.nio.charset.StandardCharsets;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 编解码工具类
 * 
 * 提供 MQTT 协议编解码的通用工具方法
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class MqttCodecUtil {
    
    /**
     * 读取 MQTT UTF-8 编码字符串
     * 
     * MQTT 协议规定：字符串前 2 字节表示长度（大端序），后跟 UTF-8 编码的字符串
     * 
     * @param buffer 字节缓冲区
     * @return UTF-8 字符串，如果读取失败返回 null
     */
    @Nullable
    public static String readUtf8String(@NotNull ByteBuf buffer) {
        if (buffer.readableBytes() < 2) {
            return null;
        }
        
        int length = buffer.readUnsignedShort();
        if (length == 0) {
            return "";
        }
        
        if (buffer.readableBytes() < length) {
            return null;
        }
        
        byte[] bytes = new byte[length];
        buffer.readBytes(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }
    
    /**
     * 写入 MQTT UTF-8 编码字符串
     * 
     * @param buffer 字节缓冲区
     * @param value UTF-8 字符串
     */
    public static void writeUtf8String(@NotNull ByteBuf buffer, @NotNull String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        buffer.writeShort(bytes.length);
        buffer.writeBytes(bytes);
    }
    
    /**
     * 读取 MQTT 剩余长度字段
     * 
     * MQTT 协议规定：剩余长度使用变长编码，最多 4 字节
     * 每个字节的最高位（bit 7）表示是否还有后续字节
     * 
     * @param buffer 字节缓冲区
     * @return 剩余长度值，如果读取失败返回 -1
     */
    public static int readRemainingLength(@NotNull ByteBuf buffer) {
        int multiplier = 1;
        int value = 0;
        int encodedByte;
        
        do {
            if (buffer.readableBytes() < 1) {
                return -1;
            }
            
            encodedByte = buffer.readByte();
            value += (encodedByte & 0x7F) * multiplier;
            
            if (multiplier > 128 * 128 * 128) {
                return -1; // 无效的剩余长度
            }
            
            multiplier *= 128;
        } while ((encodedByte & 0x80) != 0);
        
        return value;
    }
    
    /**
     * 写入 MQTT 剩余长度字段
     * 
     * @param buffer 字节缓冲区
     * @param length 剩余长度值
     * @return 写入的字节数 (1-4)
     */
    public static int writeRemainingLength(@NotNull ByteBuf buffer, int length) {
        int bytesWritten = 0;
        
        do {
            int digit = length % 128;
            length /= 128;
            
            if (length > 0) {
                digit |= 0x80;
            }
            
            buffer.writeByte(digit);
            bytesWritten++;
        } while (length > 0);
        
        return bytesWritten;
    }
    
    /**
     * 计算剩余长度字段的字节数
     * 
     * @param length 剩余长度值
     * @return 需要的字节数 (1-4)
     */
    public static int calculateRemainingLengthBytes(int length) {
        if (length < 0) {
            return 0;
        }
        if (length < 128) {
            return 1;
        }
        if (length < 16384) {
            return 2;
        }
        if (length < 2097152) {
            return 3;
        }
        return 4;
    }
    
    /**
     * 读取 2 字节的包标识符（大端序）
     * 
     * @param buffer 字节缓冲区
     * @return 包标识符，如果读取失败返回 -1
     */
    public static int readPacketIdentifier(@NotNull ByteBuf buffer) {
        if (buffer.readableBytes() < 2) {
            return -1;
        }
        return buffer.readUnsignedShort();
    }
    
    /**
     * 写入 2 字节的包标识符（大端序）
     * 
     * @param buffer 字节缓冲区
     * @param packetId 包标识符
     */
    public static void writePacketIdentifier(@NotNull ByteBuf buffer, int packetId) {
        buffer.writeShort(packetId);
    }
    
    /**
     * 验证 UTF-8 字符串是否符合 MQTT 规范
     * 
     * MQTT 规范要求：
     * - 不能包含 U+0000 (NULL)
     * - 不能包含 U+D800 到 U+DFFF (代理对)
     * 
     * @param str 待验证的字符串
     * @return 如果符合规范返回 true，否则返回 false
     */
    public static boolean isValidMqttUtf8String(@NotNull String str) {
        if (str.isEmpty()) {
            return true;
        }
        
        // 检查是否包含 NULL 字符
        if (str.indexOf('\u0000') >= 0) {
            return false;
        }
        
        // 检查是否包含代理对（MQTT 3.1.1 和 5.0 不允许）
        for (int i = 0; i < str.length(); i++) {
            char c = str.charAt(i);
            if (c >= 0xD800 && c <= 0xDFFF) {
                return false;
            }
        }
        
        return true;
    }
}
