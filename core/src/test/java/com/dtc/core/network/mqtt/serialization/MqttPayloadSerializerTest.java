package com.dtc.core.network.mqtt.serialization;

import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.serialization.ProtobufSerializer;
import com.google.protobuf.Message;
import com.google.protobuf.MessageLite;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT Payload 序列化器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttPayloadSerializerTest {
    
    private MqttPayloadSerializer serializer;
    private ProtobufSerializer protobufSerializer;
    
    @BeforeEach
    void setUp() {
        protobufSerializer = new ProtobufSerializer();
        serializer = new MqttPayloadSerializer(protobufSerializer);
    }
    
    @Test
    void testSerializeAndDeserializeJson() {
        // 测试对象
        TestData testData = new TestData("test-id", 123, 45.67);
        
        // 序列化
        byte[] payload = serializer.serializeJson(testData);
        assertNotNull(payload);
        assertTrue(payload.length > 0);
        assertTrue(serializer.isJson(payload));
        
        // 反序列化
        TestData deserialized = serializer.deserializeJson(payload, TestData.class);
        assertNotNull(deserialized);
        assertEquals(testData.getId(), deserialized.getId());
        assertEquals(testData.getValue(), deserialized.getValue());
        assertEquals(testData.getPrice(), deserialized.getPrice(), 0.001);
    }
    
    @Test
    void testSerializeRaw() {
        byte[] originalData = "Hello MQTT".getBytes();
        
        // 序列化
        byte[] payload = serializer.serializeRaw(originalData);
        assertNotNull(payload);
        assertEquals(originalData.length + 1, payload.length);
        assertTrue(serializer.isRaw(payload));
        
        // 提取原始数据
        byte[] extracted = serializer.extractRawData(payload);
        assertArrayEquals(originalData, extracted);
    }
    
    @Test
    void testGetPayloadType() {
        byte[] jsonPayload = serializer.serializeJson(new TestData("test", 1, 1.0));
        assertEquals(0x02, serializer.getPayloadType(jsonPayload));
        
        byte[] rawPayload = serializer.serializeRaw("test".getBytes());
        assertEquals(0x03, serializer.getPayloadType(rawPayload));
    }
    
    @Test
    void testInvalidPayload() {
        byte[] invalidPayload = new byte[0];
        
        assertThrows(IllegalArgumentException.class, () -> {
            serializer.getPayloadType(invalidPayload);
        });
        
        assertThrows(IllegalArgumentException.class, () -> {
            serializer.extractRawData(invalidPayload);
        });
    }
    
    @Test
    void testWrongPayloadType() {
        byte[] jsonPayload = serializer.serializeJson(new TestData("test", 1, 1.0));
        
        // 检查 payload 类型
        assertFalse(serializer.isProtobuf(jsonPayload));
        assertTrue(serializer.isJson(jsonPayload));
        assertFalse(serializer.isRaw(jsonPayload));
    }
    
    /**
     * 测试数据类
     */
    static class TestData {
        private String id;
        private int value;
        private double price;
        
        public TestData() {
        }
        
        public TestData(String id, int value, double price) {
            this.id = id;
            this.value = value;
            this.price = price;
        }
        
        public String getId() {
            return id;
        }
        
        public void setId(String id) {
            this.id = id;
        }
        
        public int getValue() {
            return value;
        }
        
        public void setValue(int value) {
            this.value = value;
        }
        
        public double getPrice() {
            return price;
        }
        
        public void setPrice(double price) {
            this.price = price;
        }
    }
}
