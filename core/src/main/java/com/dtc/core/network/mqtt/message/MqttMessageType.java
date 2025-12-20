package com.dtc.core.network.mqtt.message;

import com.dtc.api.annotations.NotNull;

/**
 * MQTT 消息类型枚举
 * 
 * 根据 MQTT 协议规范定义所有消息类型
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public enum MqttMessageType {
    
    /** 保留值 0 - 不应使用 */
    RESERVED_ZERO(0),
    
    /** CONNECT - 客户端连接请求 */
    CONNECT(1),
    
    /** CONNACK - 连接确认 */
    CONNACK(2),
    
    /** PUBLISH - 发布消息 */
    PUBLISH(3),
    
    /** PUBACK - 发布确认 (QoS 1) */
    PUBACK(4),
    
    /** PUBREC - 发布收到 (QoS 2) */
    PUBREC(5),
    
    /** PUBREL - 发布释放 (QoS 2) */
    PUBREL(6),
    
    /** PUBCOMP - 发布完成 (QoS 2) */
    PUBCOMP(7),
    
    /** SUBSCRIBE - 订阅请求 */
    SUBSCRIBE(8),
    
    /** SUBACK - 订阅确认 */
    SUBACK(9),
    
    /** UNSUBSCRIBE - 取消订阅 */
    UNSUBSCRIBE(10),
    
    /** UNSUBACK - 取消订阅确认 */
    UNSUBACK(11),
    
    /** PINGREQ - 心跳请求 */
    PINGREQ(12),
    
    /** PINGRESP - 心跳响应 */
    PINGRESP(13),
    
    /** DISCONNECT - 断开连接 */
    DISCONNECT(14),
    
    /** AUTH - 认证 (MQTT 5.0) */
    AUTH(15);
    
    private static final MqttMessageType[] VALUES = values();
    
    private final int type;
    
    MqttMessageType(int type) {
        this.type = type;
    }
    
    /**
     * 根据类型值获取消息类型
     * 
     * @param type 消息类型值 (0-15)
     * @return 消息类型枚举
     * @throws IllegalArgumentException 如果类型值无效
     */
    @NotNull
    public static MqttMessageType valueOf(int type) {
        if (type < 0 || type >= VALUES.length) {
            throw new IllegalArgumentException("Invalid MQTT message type: " + type);
        }
        return VALUES[type];
    }
    
    /**
     * 获取消息类型值
     * 
     * @return 消息类型值 (0-15)
     */
    public int getType() {
        return type;
    }
    
    /**
     * 获取消息类型名称
     */
    @NotNull
    public String getName() {
        return name();
    }
}
