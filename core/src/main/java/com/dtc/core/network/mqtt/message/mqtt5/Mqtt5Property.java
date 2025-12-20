package com.dtc.core.network.mqtt.message.mqtt5;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * MQTT 5.0 属性
 * 
 * MQTT 5.0 引入了属性机制，允许在消息中包含额外的元数据
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt5Property {
    
    /**
     * 属性标识符
     */
    public enum PropertyIdentifier {
        // Payload Format Indicator
        PAYLOAD_FORMAT_INDICATOR(1),
        
        // Message Expiry Interval
        MESSAGE_EXPIRY_INTERVAL(2),
        
        // Content Type
        CONTENT_TYPE(3),
        
        // Response Topic
        RESPONSE_TOPIC(8),
        
        // Correlation Data
        CORRELATION_DATA(9),
        
        // Subscription Identifier
        SUBSCRIPTION_IDENTIFIER(11),
        
        // Session Expiry Interval
        SESSION_EXPIRY_INTERVAL(17),
        
        // Assigned Client Identifier
        ASSIGNED_CLIENT_IDENTIFIER(18),
        
        // Server Keep Alive
        SERVER_KEEP_ALIVE(19),
        
        // Authentication Method
        AUTHENTICATION_METHOD(21),
        
        // Authentication Data
        AUTHENTICATION_DATA(22),
        
        // Request Problem Information
        REQUEST_PROBLEM_INFORMATION(23),
        
        // Will Delay Interval
        WILL_DELAY_INTERVAL(24),
        
        // Request Response Information
        REQUEST_RESPONSE_INFORMATION(25),
        
        // Response Information
        RESPONSE_INFORMATION(26),
        
        // Server Reference
        SERVER_REFERENCE(28),
        
        // Reason String
        REASON_STRING(31),
        
        // Receive Maximum
        RECEIVE_MAXIMUM(33),
        
        // Topic Alias Maximum
        TOPIC_ALIAS_MAXIMUM(34),
        
        // Topic Alias
        TOPIC_ALIAS(35),
        
        // Maximum QoS
        MAXIMUM_QOS(36),
        
        // Retain Available
        RETAIN_AVAILABLE(37),
        
        // User Property
        USER_PROPERTY(38),
        
        // Maximum Packet Size
        MAXIMUM_PACKET_SIZE(39),
        
        // Wildcard Subscription Available
        WILDCARD_SUBSCRIPTION_AVAILABLE(40),
        
        // Subscription Identifier Available
        SUBSCRIPTION_IDENTIFIER_AVAILABLE(41),
        
        // Shared Subscription Available
        SHARED_SUBSCRIPTION_AVAILABLE(42);
        
        private final int value;
        
        PropertyIdentifier(int value) {
            this.value = value;
        }
        
        public int getValue() {
            return value;
        }
        
        @Nullable
        public static PropertyIdentifier fromValue(int value) {
            for (PropertyIdentifier id : values()) {
                if (id.value == value) {
                    return id;
                }
            }
            return null;
        }
    }
    
    private final @NotNull PropertyIdentifier identifier;
    private final @NotNull Object value;
    
    public Mqtt5Property(@NotNull PropertyIdentifier identifier, @NotNull Object value) {
        this.identifier = identifier;
        this.value = value;
    }
    
    @NotNull
    public PropertyIdentifier getIdentifier() {
        return identifier;
    }
    
    @NotNull
    public Object getValue() {
        return value;
    }
    
    /**
     * 获取整数值
     */
    public int getIntValue() {
        return (Integer) value;
    }
    
    /**
     * 获取字符串值
     */
    @NotNull
    public String getStringValue() {
        return (String) value;
    }
    
    /**
     * 获取字节数组值
     */
    @NotNull
    public byte[] getBinaryValue() {
        return (byte[]) value;
    }
    
    /**
     * 检查值类型
     */
    public boolean isIntValue() {
        return value instanceof Integer;
    }
    
    public boolean isStringValue() {
        return value instanceof String;
    }
    
    public boolean isBinaryValue() {
        return value instanceof byte[];
    }
}
