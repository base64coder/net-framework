package com.dtc.core.network.mqtt.codec;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT 编解码工具类测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttCodecUtilTest {
    
    @Test
    void testReadWriteUTF8String() {
        String original = "test/topic";
        ByteBuf buffer = Unpooled.buffer();
        
        MqttCodecUtil.writeUtf8String(buffer, original);
        String decoded = MqttCodecUtil.readUtf8String(buffer);
        
        assertEquals(original, decoded);
    }
    
    @Test
    void testReadWriteUTF8StringEmpty() {
        String original = "";
        ByteBuf buffer = Unpooled.buffer();
        
        MqttCodecUtil.writeUtf8String(buffer, original);
        String decoded = MqttCodecUtil.readUtf8String(buffer);
        
        assertEquals(original, decoded);
    }
    
    @Test
    void testReadWriteUTF8StringLong() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            sb.append("a");
        }
        String original = sb.toString();
        ByteBuf buffer = Unpooled.buffer();
        
        MqttCodecUtil.writeUtf8String(buffer, original);
        String decoded = MqttCodecUtil.readUtf8String(buffer);
        
        assertEquals(original, decoded);
    }
    
    @Test
    void testVariableByteInteger() {
        int[] testValues = {0, 1, 127, 128, 16383, 16384, 2097151, 2097152, 268435455};
        
        for (int value : testValues) {
            ByteBuf buffer = Unpooled.buffer();
            MqttCodecUtil.writeRemainingLength(buffer, value);
            int decoded = MqttCodecUtil.readRemainingLength(buffer);
            
            assertEquals(value, decoded, "Failed for value: " + value);
        }
    }
    
    @Test
    void testReadWritePacketIdentifier() {
        int[] testIds = {1, 100, 1000, 65535};
        
        for (int id : testIds) {
            ByteBuf buffer = Unpooled.buffer();
            MqttCodecUtil.writePacketIdentifier(buffer, id);
            int decoded = MqttCodecUtil.readPacketIdentifier(buffer);
            
            assertEquals(id, decoded);
        }
    }
    
    @Test
    void testValidateUTF8String() {
        assertTrue(MqttCodecUtil.isValidMqttUtf8String("valid-string"));
        assertTrue(MqttCodecUtil.isValidMqttUtf8String("test/topic"));
        assertTrue(MqttCodecUtil.isValidMqttUtf8String(""));
        
        // 包含无效字符
        assertFalse(MqttCodecUtil.isValidMqttUtf8String("\u0000")); // NULL
        assertFalse(MqttCodecUtil.isValidMqttUtf8String("test\u0000topic")); // NULL in middle
        assertFalse(MqttCodecUtil.isValidMqttUtf8String("\uD800")); // 无效的 UTF-16 代理对
    }
    
    @Test
    void testVariableByteIntegerMaxValue() {
        int maxValue = 268435455; // MQTT 最大剩余长度
        ByteBuf buffer = Unpooled.buffer();
        
        MqttCodecUtil.writeRemainingLength(buffer, maxValue);
        int decoded = MqttCodecUtil.readRemainingLength(buffer);
        
        assertEquals(maxValue, decoded);
    }
    
    @Test
    void testRemainingLengthBytes() {
        assertEquals(1, MqttCodecUtil.calculateRemainingLengthBytes(0));
        assertEquals(1, MqttCodecUtil.calculateRemainingLengthBytes(127));
        assertEquals(2, MqttCodecUtil.calculateRemainingLengthBytes(128));
        assertEquals(2, MqttCodecUtil.calculateRemainingLengthBytes(16383));
        assertEquals(3, MqttCodecUtil.calculateRemainingLengthBytes(16384));
        assertEquals(4, MqttCodecUtil.calculateRemainingLengthBytes(2097152));
    }
}
