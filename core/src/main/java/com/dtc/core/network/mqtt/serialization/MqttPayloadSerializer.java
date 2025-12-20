package com.dtc.core.network.mqtt.serialization;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.serialization.ProtobufSerializer;
import com.google.protobuf.Message;
import com.google.protobuf.MessageLite;
import com.google.protobuf.Parser;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;

/**
 * MQTT Payload 序列化器
 * 
 * 用于序列化/反序列化 MQTT 消息的 payload（载荷）部分
 * 
 * 注意：
 * - MQTT 协议层（固定头部、可变头部）必须遵循 MQTT 规范，不能使用 Protobuf
 * - 只有 payload（载荷）部分可以使用 Protobuf 序列化以提高性能
 * 
 * 支持的序列化方式：
 * 1. Protobuf（推荐，性能最高）
 * 2. JSON（兼容性好，但性能较低）
 * 3. 原始字节数组（直接传递）
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Singleton
public class MqttPayloadSerializer {
    
    private static final Logger log = LoggerFactory.getLogger(MqttPayloadSerializer.class);
    
    // Payload 类型标识（1 字节）
    private static final byte PAYLOAD_TYPE_PROTOBUF = 0x01;
    private static final byte PAYLOAD_TYPE_JSON = 0x02;
    private static final byte PAYLOAD_TYPE_RAW = 0x03;
    
    private final ProtobufSerializer protobufSerializer;
    private final ObjectMapper objectMapper;
    
    @Inject
    public MqttPayloadSerializer(@NotNull ProtobufSerializer protobufSerializer) {
        this.protobufSerializer = protobufSerializer;
        this.objectMapper = new ObjectMapper();
    }
    
    /**
     * 序列化 Protobuf 消息为 MQTT payload
     * 
     * 格式：1 字节类型标识 + Protobuf 序列化数据
     * 
     * @param message Protobuf 消息
     * @return 序列化后的字节数组（包含类型标识）
     */
    @NotNull
    public byte[] serializeProtobuf(@NotNull Message message) {
        try {
            byte[] protobufData = protobufSerializer.serialize(message);
            byte[] result = new byte[1 + protobufData.length];
            result[0] = PAYLOAD_TYPE_PROTOBUF;
            System.arraycopy(protobufData, 0, result, 1, protobufData.length);
            return result;
        } catch (Exception e) {
            log.error("Failed to serialize Protobuf message to MQTT payload", e);
            throw new RuntimeException("Protobuf serialization failed", e);
        }
    }
    
    /**
     * 序列化 Protobuf MessageLite 消息为 MQTT payload
     */
    @NotNull
    public byte[] serializeProtobuf(@NotNull MessageLite message) {
        try {
            byte[] protobufData = message.toByteArray();
            byte[] result = new byte[1 + protobufData.length];
            result[0] = PAYLOAD_TYPE_PROTOBUF;
            System.arraycopy(protobufData, 0, result, 1, protobufData.length);
            return result;
        } catch (Exception e) {
            log.error("Failed to serialize Protobuf MessageLite to MQTT payload", e);
            throw new RuntimeException("Protobuf serialization failed", e);
        }
    }
    
    /**
     * 序列化 Java 对象为 JSON MQTT payload
     * 
     * 格式：1 字节类型标识 + JSON 序列化数据
     * 
     * @param object Java 对象
     * @return 序列化后的字节数组（包含类型标识）
     */
    @NotNull
    public byte[] serializeJson(@NotNull Object object) {
        try {
            byte[] jsonData = objectMapper.writeValueAsBytes(object);
            byte[] result = new byte[1 + jsonData.length];
            result[0] = PAYLOAD_TYPE_JSON;
            System.arraycopy(jsonData, 0, result, 1, jsonData.length);
            return result;
        } catch (IOException e) {
            log.error("Failed to serialize object to JSON MQTT payload", e);
            throw new RuntimeException("JSON serialization failed", e);
        }
    }
    
    /**
     * 序列化原始字节数组为 MQTT payload
     * 
     * 格式：1 字节类型标识 + 原始数据
     * 
     * @param data 原始字节数组
     * @return 序列化后的字节数组（包含类型标识）
     */
    @NotNull
    public byte[] serializeRaw(@NotNull byte[] data) {
        byte[] result = new byte[1 + data.length];
        result[0] = PAYLOAD_TYPE_RAW;
        System.arraycopy(data, 0, result, 1, data.length);
        return result;
    }
    
    /**
     * 反序列化 MQTT payload 为 Protobuf 消息
     * 
     * @param payload MQTT payload（包含类型标识）
     * @param parser Protobuf Parser
     * @param <T> 消息类型
     * @return 反序列化后的 Protobuf 消息
     */
    @NotNull
    public <T extends Message> T deserializeProtobuf(@NotNull byte[] payload, @NotNull Parser<T> parser) {
        if (payload.length < 1) {
            throw new IllegalArgumentException("Invalid payload: too short");
        }
        
        byte payloadType = payload[0];
        if (payloadType != PAYLOAD_TYPE_PROTOBUF) {
            throw new IllegalArgumentException("Payload is not Protobuf type: " + payloadType);
        }
        
        try {
            byte[] protobufData = new byte[payload.length - 1];
            System.arraycopy(payload, 1, protobufData, 0, protobufData.length);
            return parser.parseFrom(protobufData);
        } catch (Exception e) {
            log.error("Failed to deserialize Protobuf message from MQTT payload", e);
            throw new RuntimeException("Protobuf deserialization failed", e);
        }
    }
    
    /**
     * 反序列化 MQTT payload 为 Protobuf MessageLite
     */
    @NotNull
    public <T extends MessageLite> T deserializeProtobufLite(@NotNull byte[] payload, 
                                                          @NotNull Parser<T> parser) {
        if (payload.length < 1) {
            throw new IllegalArgumentException("Invalid payload: too short");
        }
        
        byte payloadType = payload[0];
        if (payloadType != PAYLOAD_TYPE_PROTOBUF) {
            throw new IllegalArgumentException("Payload is not Protobuf type: " + payloadType);
        }
        
        try {
            byte[] protobufData = new byte[payload.length - 1];
            System.arraycopy(payload, 1, protobufData, 0, protobufData.length);
            return parser.parseFrom(protobufData);
        } catch (Exception e) {
            log.error("Failed to deserialize Protobuf MessageLite from MQTT payload", e);
            throw new RuntimeException("Protobuf deserialization failed", e);
        }
    }
    
    /**
     * 反序列化 MQTT payload 为 Java 对象（JSON）
     * 
     * @param payload MQTT payload（包含类型标识）
     * @param clazz 目标类型
     * @param <T> 对象类型
     * @return 反序列化后的对象
     */
    @NotNull
    public <T> T deserializeJson(@NotNull byte[] payload, @NotNull Class<T> clazz) {
        if (payload.length < 1) {
            throw new IllegalArgumentException("Invalid payload: too short");
        }
        
        byte payloadType = payload[0];
        if (payloadType != PAYLOAD_TYPE_JSON) {
            throw new IllegalArgumentException("Payload is not JSON type: " + payloadType);
        }
        
        try {
            byte[] jsonData = new byte[payload.length - 1];
            System.arraycopy(payload, 1, jsonData, 0, jsonData.length);
            return objectMapper.readValue(jsonData, clazz);
        } catch (IOException e) {
            log.error("Failed to deserialize JSON from MQTT payload", e);
            throw new RuntimeException("JSON deserialization failed", e);
        }
    }
    
    /**
     * 提取原始数据（移除类型标识）
     * 
     * @param payload MQTT payload（包含类型标识）
     * @return 原始数据（不包含类型标识）
     */
    @NotNull
    public byte[] extractRawData(@NotNull byte[] payload) {
        if (payload.length < 1) {
            throw new IllegalArgumentException("Invalid payload: too short");
        }
        
        byte[] data = new byte[payload.length - 1];
        System.arraycopy(payload, 1, data, 0, data.length);
        return data;
    }
    
    /**
     * 获取 payload 类型
     * 
     * @param payload MQTT payload（包含类型标识）
     * @return payload 类型
     */
    public byte getPayloadType(@NotNull byte[] payload) {
        if (payload.length < 1) {
            throw new IllegalArgumentException("Invalid payload: too short");
        }
        return payload[0];
    }
    
    /**
     * 检查 payload 是否为 Protobuf 类型
     */
    public boolean isProtobuf(@NotNull byte[] payload) {
        return getPayloadType(payload) == PAYLOAD_TYPE_PROTOBUF;
    }
    
    /**
     * 检查 payload 是否为 JSON 类型
     */
    public boolean isJson(@NotNull byte[] payload) {
        return getPayloadType(payload) == PAYLOAD_TYPE_JSON;
    }
    
    /**
     * 检查 payload 是否为原始类型
     */
    public boolean isRaw(@NotNull byte[] payload) {
        return getPayloadType(payload) == PAYLOAD_TYPE_RAW;
    }
}
