package com.dtc.core.network.mqtt.message;

import com.dtc.api.annotations.NotNull;

/**
 * MQTT 协议版本枚举
 * 
 * 支持 MQTT 3.1、3.1.1 和 5.0 版本
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public enum MqttProtocolVersion {
    
    /** MQTT 3.1 - 初始版本 */
    MQTT_3_1(3, "MQTT", "3.1"),
    
    /** MQTT 3.1.1 - 当前广泛使用的版本 */
    MQTT_3_1_1(4, "MQTT", "3.1.1"),
    
    /** MQTT 5.0 - 最新版本，支持更多特性 */
    MQTT_5_0(5, "MQTT", "5.0");
    
    private final int protocolLevel;
    private final String protocolName;
    private final String versionString;
    
    MqttProtocolVersion(int protocolLevel, String protocolName, String versionString) {
        this.protocolLevel = protocolLevel;
        this.protocolName = protocolName;
        this.versionString = versionString;
    }
    
    /**
     * 根据协议级别获取协议版本
     * 
     * @param protocolLevel 协议级别 (3, 4, 5)
     * @return 协议版本枚举
     * @throws IllegalArgumentException 如果协议级别无效
     */
    @NotNull
    public static MqttProtocolVersion fromProtocolLevel(int protocolLevel) {
        switch (protocolLevel) {
            case 3:
                return MQTT_3_1;
            case 4:
                return MQTT_3_1_1;
            case 5:
                return MQTT_5_0;
            default:
                throw new IllegalArgumentException("Unsupported MQTT protocol level: " + protocolLevel);
        }
    }
    
    /**
     * 获取协议级别
     * 
     * @return 协议级别 (3, 4, 5)
     */
    public int getProtocolLevel() {
        return protocolLevel;
    }
    
    /**
     * 获取协议名称
     * 
     * @return 协议名称 ("MQTT")
     */
    @NotNull
    public String getProtocolName() {
        return protocolName;
    }
    
    /**
     * 获取版本字符串
     * 
     * @return 版本字符串 ("3.1", "3.1.1", "5.0")
     */
    @NotNull
    public String getVersionString() {
        return versionString;
    }
    
    /**
     * 检查是否为 MQTT 5.0
     */
    public boolean isMqtt5() {
        return this == MQTT_5_0;
    }
    
    /**
     * 检查是否为 MQTT 3.1.1
     */
    public boolean isMqtt311() {
        return this == MQTT_3_1_1;
    }
    
    /**
     * 检查是否为 MQTT 3.1
     */
    public boolean isMqtt31() {
        return this == MQTT_3_1;
    }
}
