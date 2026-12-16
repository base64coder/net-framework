package com.dtc.net.cluster.rpc.serialization;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.google.protobuf.Message;
import com.google.protobuf.MessageLite;
import com.google.protobuf.ByteString;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Singleton;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * RPC 序列化器
 * 
 * 支持多种序列化方式：
 * 1. Protobuf 消息：直接使用 Protobuf 序列化（最高效）
 * 2. 普通 Java 对象：使用 JSON 序列化（比 Java 原生序列化更高效、更安全）
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class RpcSerializer {
    
    private static final Logger log = LoggerFactory.getLogger(RpcSerializer.class);
    private final ObjectMapper objectMapper;
    
    public RpcSerializer() {
        this.objectMapper = new ObjectMapper();
    }
    
    /**
     * 序列化对象数组为字节数组
     * 
     * @param objects 要序列化的对象数组
     * @return 序列化后的字节数组
     */
    @NotNull
    public byte[] serialize(@Nullable Object[] objects) throws IOException {
        if (objects == null || objects.length == 0) {
            return new byte[0];
        }
        
        // 检查是否包含 Protobuf 消息
        boolean hasProtobuf = false;
        for (Object obj : objects) {
            if (obj instanceof Message || obj instanceof MessageLite) {
                hasProtobuf = true;
                break;
            }
        }
        
        if (hasProtobuf) {
            // 如果包含 Protobuf 消息，使用混合序列化
            return serializeMixed(objects);
        } else {
            // 普通对象，使用 JSON 序列化
            return serializeAsJson(objects);
        }
    }
    
    /**
     * 序列化单个对象
     */
    @NotNull
    public byte[] serializeObject(@Nullable Object obj) throws IOException {
        if (obj == null) {
            return new byte[0];
        }
        
        // Protobuf 消息直接序列化
        if (obj instanceof Message) {
            return ((Message) obj).toByteArray();
        }
        if (obj instanceof MessageLite) {
            return ((MessageLite) obj).toByteArray();
        }
        
        // 普通对象使用 JSON
        try {
            return objectMapper.writeValueAsBytes(obj);
        } catch (Exception e) {
            log.error("Failed to serialize single object to JSON", e);
            throw new IOException("JSON single object serialization failed", e);
        }
    }
    
    /**
     * 反序列化字节数组为对象数组
     * 
     * @param bytes 序列化的字节数组
     * @param parameterTypes 参数类型数组（用于反序列化）
     * @return 反序列化后的对象数组
     */
    @NotNull
    public Object[] deserialize(@Nullable byte[] bytes, @Nullable Class<?>[] parameterTypes) 
            throws IOException, ClassNotFoundException {
        if (bytes == null || bytes.length == 0) {
            return new Object[0];
        }
        
        if (parameterTypes == null || parameterTypes.length == 0) {
            // 如果没有类型信息，尝试从 JSON 反序列化
            return deserializeFromJson(bytes);
        }
        
        // 检查是否包含 Protobuf 类型
        boolean hasProtobuf = false;
        for (Class<?> type : parameterTypes) {
            if (Message.class.isAssignableFrom(type) || MessageLite.class.isAssignableFrom(type)) {
                hasProtobuf = true;
                break;
            }
        }
        
        if (hasProtobuf) {
            // 混合类型，需要特殊处理
            return deserializeMixed(bytes, parameterTypes);
        } else {
            // 普通类型，使用 JSON 反序列化
            return deserializeFromJsonWithTypes(bytes, parameterTypes);
        }
    }
    
    /**
     * 反序列化单个对象
     */
    @Nullable
    public Object deserializeObject(@Nullable byte[] bytes, @NotNull Class<?> returnType) 
            throws IOException, ClassNotFoundException {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        
        // Protobuf 消息直接反序列化
        if (Message.class.isAssignableFrom(returnType)) {
            return deserializeProtobuf(bytes, (Class<? extends Message>) returnType);
        }
        if (MessageLite.class.isAssignableFrom(returnType)) {
            return deserializeProtobufLite(bytes, (Class<? extends MessageLite>) returnType);
        }
        
        // 普通对象使用 JSON
        return objectMapper.readValue(bytes, returnType);
    }
    
    /**
     * 使用 JSON 序列化对象数组
     */
    private byte[] serializeAsJson(@NotNull Object[] objects) throws IOException {
        try {
            return objectMapper.writeValueAsBytes(objects);
        } catch (Exception e) {
            log.error("Failed to serialize objects to JSON", e);
            throw new IOException("JSON serialization failed", e);
        }
    }
    
    /**
     * 混合序列化（包含 Protobuf 和普通对象）
     * 使用 JSON 格式，但 Protobuf 消息先序列化为 Base64 编码的字节数组
     */
    private byte[] serializeMixed(@NotNull Object[] objects) throws IOException {
        try {
            // 将 Protobuf 消息转换为 ByteString，然后序列化为 JSON
            Object[] serializable = new Object[objects.length];
            for (int i = 0; i < objects.length; i++) {
                if (objects[i] instanceof Message) {
                    serializable[i] = ByteString.copyFrom(((Message) objects[i]).toByteArray()).toStringUtf8();
                } else if (objects[i] instanceof MessageLite) {
                    serializable[i] = ByteString.copyFrom(((MessageLite) objects[i]).toByteArray()).toStringUtf8();
                } else {
                    serializable[i] = objects[i];
                }
            }
            return objectMapper.writeValueAsBytes(serializable);
        } catch (Exception e) {
            log.error("Failed to serialize mixed objects", e);
            throw new IOException("Mixed serialization failed", e);
        }
    }
    
    /**
     * 从 JSON 反序列化对象数组
     */
    private Object[] deserializeFromJson(@NotNull byte[] bytes) throws IOException {
        try {
            Object[] result = objectMapper.readValue(bytes, Object[].class);
            return result != null ? result : new Object[0];
        } catch (Exception e) {
            log.error("Failed to deserialize from JSON", e);
            throw new IOException("JSON deserialization failed", e);
        }
    }
    
    /**
     * 从 JSON 反序列化，带类型信息
     */
    private Object[] deserializeFromJsonWithTypes(@NotNull byte[] bytes, @NotNull Class<?>[] types) 
            throws IOException, ClassNotFoundException {
        try {
            List<Object> result = new ArrayList<>();
            Object[] array = objectMapper.readValue(bytes, Object[].class);
            
            if (array == null) {
                return new Object[0];
            }
            
            for (int i = 0; i < Math.min(array.length, types.length); i++) {
                if (array[i] == null) {
                    result.add(null);
                } else {
                    Object value = objectMapper.convertValue(array[i], types[i]);
                    result.add(value);
                }
            }
            
            return result.toArray();
        } catch (Exception e) {
            log.error("Failed to deserialize from JSON with types", e);
            throw new IOException("JSON deserialization with types failed", e);
        }
    }
    
    /**
     * 混合反序列化
     */
    private Object[] deserializeMixed(@NotNull byte[] bytes, @NotNull Class<?>[] types) 
            throws IOException, ClassNotFoundException {
        try {
            Object[] array = objectMapper.readValue(bytes, Object[].class);
            if (array == null) {
                return new Object[0];
            }
            
            Object[] result = new Object[Math.min(array.length, types.length)];
            for (int i = 0; i < result.length; i++) {
                Class<?> type = types[i];
                Object value = array[i];
                
                if (value == null) {
                    result[i] = null;
                } else if (Message.class.isAssignableFrom(type)) {
                    // Protobuf 消息
                    if (value instanceof String) {
                        // 从 Base64 字符串恢复
                        ByteString byteString = ByteString.copyFromUtf8((String) value);
                        result[i] = deserializeProtobuf(byteString.toByteArray(), (Class<? extends Message>) type);
                    } else {
                        result[i] = objectMapper.convertValue(value, type);
                    }
                } else if (MessageLite.class.isAssignableFrom(type)) {
                    // Protobuf Lite 消息
                    if (value instanceof String) {
                        ByteString byteString = ByteString.copyFromUtf8((String) value);
                        result[i] = deserializeProtobufLite(byteString.toByteArray(), (Class<? extends MessageLite>) type);
                    } else {
                        result[i] = objectMapper.convertValue(value, type);
                    }
                } else {
                    // 普通对象
                    result[i] = objectMapper.convertValue(value, type);
                }
            }
            
            return result;
        } catch (Exception e) {
            log.error("Failed to deserialize mixed objects", e);
            throw new IOException("Mixed deserialization failed", e);
        }
    }
    
    /**
     * 反序列化 Protobuf 消息
     */
    @NotNull
    private <T extends Message> T deserializeProtobuf(@NotNull byte[] bytes, @NotNull Class<T> messageClass) 
            throws IOException {
        try {
            java.lang.reflect.Method newBuilderMethod = messageClass.getMethod("newBuilder");
            Message.Builder builder = (Message.Builder) newBuilderMethod.invoke(null);
            return (T) builder.mergeFrom(bytes).build();
        } catch (Exception e) {
            log.error("Failed to deserialize Protobuf message: {}", messageClass.getSimpleName(), e);
            throw new IOException("Protobuf deserialization failed", e);
        }
    }
    
    /**
     * 反序列化 Protobuf Lite 消息
     */
    @NotNull
    private <T extends MessageLite> T deserializeProtobufLite(@NotNull byte[] bytes, @NotNull Class<T> messageClass) 
            throws IOException {
        try {
            java.lang.reflect.Method newBuilderMethod = messageClass.getMethod("newBuilder");
            MessageLite.Builder builder = (MessageLite.Builder) newBuilderMethod.invoke(null);
            return (T) builder.mergeFrom(bytes).build();
        } catch (Exception e) {
            log.error("Failed to deserialize Protobuf Lite message: {}", messageClass.getSimpleName(), e);
            throw new IOException("Protobuf Lite deserialization failed", e);
        }
    }
}
