package com.dtc.core.network.mqtt.message.mqtt5;

import com.dtc.api.annotations.NotNull;

/**
 * MQTT 5.0 用户属性
 * 
 * 用户属性是一个键值对，可以包含任意字符串数据
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt5UserProperty {
    
    private final @NotNull String key;
    private final @NotNull String value;
    
    public Mqtt5UserProperty(@NotNull String key, @NotNull String value) {
        this.key = key;
        this.value = value;
    }
    
    @NotNull
    public String getKey() {
        return key;
    }
    
    @NotNull
    public String getValue() {
        return value;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Mqtt5UserProperty that = (Mqtt5UserProperty) o;
        return key.equals(that.key) && value.equals(that.value);
    }
    
    @Override
    public int hashCode() {
        return key.hashCode() * 31 + value.hashCode();
    }
    
    @Override
    public String toString() {
        return key + "=" + value;
    }
}
