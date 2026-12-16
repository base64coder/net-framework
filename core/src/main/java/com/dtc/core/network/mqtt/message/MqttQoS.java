package com.dtc.core.network.mqtt.message;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * MQTT 服务质量等级 (Quality of Service)
 * 
 * 定义 MQTT 消息的三种服务质量级别
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public enum MqttQoS {
    
    /** QoS 0 - 最多一次 (At most once) - 消息可能丢失，但不会重复 */
    AT_MOST_ONCE(0, "At most once"),
    
    /** QoS 1 - 至少一次 (At least once) - 消息至少送达一次，可能重复 */
    AT_LEAST_ONCE(1, "At least once"),
    
    /** QoS 2 - 恰好一次 (Exactly once) - 消息恰好送达一次，不会丢失也不会重复 */
    EXACTLY_ONCE(2, "Exactly once"),

    /** SUBACK 失败码 0x80（MQTT 3.1.1） */
    FAILURE(0x80, "Failure");
    
    private static final MqttQoS[] VALUES = values();
    
    private final int value;
    private final String description;
    
    MqttQoS(int value, String description) {
        this.value = value;
        this.description = description;
    }
    
    /**
     * 根据值获取 QoS 等级
     * 
     * @param value QoS 值 (0, 1, 2)
     * @return QoS 枚举，如果值无效返回 null
     */
    @Nullable
    public static MqttQoS valueOf(int value) {
        if (value == FAILURE.value) {
            return FAILURE;
        }
        if (value >= 0 && value < 3) {
            return VALUES[value];
        }
        return null;
    }
    
    /**
     * 根据值获取 QoS 等级（严格模式，无效值抛出异常）
     * 
     * @param value QoS 值 (0, 1, 2)
     * @return QoS 枚举
     * @throws IllegalArgumentException 如果值无效
     */
    @NotNull
    public static MqttQoS fromValue(int value) {
        MqttQoS qos = valueOf(value);
        if (qos == null) {
            throw new IllegalArgumentException("Invalid QoS value: " + value + ". Must be 0, 1, or 2.");
        }
        return qos;
    }
    
    /**
     * 获取 QoS 值
     * 
     * @return QoS 值 (0, 1, 2)
     */
    public int getValue() {
        return value;
    }
    
    /**
     * 获取描述
     * 
     * @return QoS 描述
     */
    @NotNull
    public String getDescription() {
        return description;
    }
    
    /**
     * 获取两个 QoS 中的最小值
     * 
     * @param qos1 第一个 QoS
     * @param qos2 第二个 QoS
     * @return 较小的 QoS
     */
    @NotNull
    public static MqttQoS min(@NotNull MqttQoS qos1, @NotNull MqttQoS qos2) {
        return qos1.value < qos2.value ? qos1 : qos2;
    }
    
    /**
     * 获取两个 QoS 中的最大值
     * 
     * @param qos1 第一个 QoS
     * @param qos2 第二个 QoS
     * @return 较大的 QoS
     */
    @NotNull
    public static MqttQoS max(@NotNull MqttQoS qos1, @NotNull MqttQoS qos2) {
        return qos1.value > qos2.value ? qos1 : qos2;
    }
}
