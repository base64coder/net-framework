package com.dtc.core.network.mqtt.message.mqtt5;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * MQTT 5.0 属性集合
 * 
 * 管理消息的属性列表
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt5Properties {
    
    private final Map<Mqtt5Property.PropertyIdentifier, List<Mqtt5Property>> properties = new HashMap<>();
    
    /**
     * 添加属性
     */
    public void addProperty(@NotNull Mqtt5Property property) {
        properties.computeIfAbsent(property.getIdentifier(), k -> new ArrayList<>()).add(property);
    }
    
    /**
     * 获取属性（第一个匹配的）
     */
    @Nullable
    public Mqtt5Property getProperty(@NotNull Mqtt5Property.PropertyIdentifier identifier) {
        List<Mqtt5Property> props = properties.get(identifier);
        return props != null && !props.isEmpty() ? props.get(0) : null;
    }
    
    /**
     * 获取所有指定标识符的属性
     */
    @NotNull
    public List<Mqtt5Property> getProperties(@NotNull Mqtt5Property.PropertyIdentifier identifier) {
        return properties.getOrDefault(identifier, Collections.emptyList());
    }
    
    /**
     * 获取所有属性
     */
    @NotNull
    public List<Mqtt5Property> getAllProperties() {
        List<Mqtt5Property> all = new ArrayList<>();
        for (List<Mqtt5Property> props : properties.values()) {
            all.addAll(props);
        }
        return all;
    }
    
    /**
     * 检查是否包含指定属性
     */
    public boolean hasProperty(@NotNull Mqtt5Property.PropertyIdentifier identifier) {
        return properties.containsKey(identifier) && !properties.get(identifier).isEmpty();
    }
    
    /**
     * 移除属性
     */
    public void removeProperty(@NotNull Mqtt5Property.PropertyIdentifier identifier) {
        properties.remove(identifier);
    }
    
    /**
     * 清空所有属性
     */
    public void clear() {
        properties.clear();
    }
    
    /**
     * 获取属性数量
     */
    public int size() {
        return properties.values().stream().mapToInt(List::size).sum();
    }
    
    /**
     * 检查是否为空
     */
    public boolean isEmpty() {
        return properties.isEmpty();
    }
    
    // 便捷方法：获取常用属性
    
    @Nullable
    public Integer getSessionExpiryInterval() {
        Mqtt5Property prop = getProperty(Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL);
        return prop != null ? prop.getIntValue() : null;
    }
    
    @Nullable
    public Integer getReceiveMaximum() {
        Mqtt5Property prop = getProperty(Mqtt5Property.PropertyIdentifier.RECEIVE_MAXIMUM);
        return prop != null ? prop.getIntValue() : null;
    }
    
    @Nullable
    public Integer getMaximumPacketSize() {
        Mqtt5Property prop = getProperty(Mqtt5Property.PropertyIdentifier.MAXIMUM_PACKET_SIZE);
        return prop != null ? prop.getIntValue() : null;
    }
    
    @Nullable
    public Integer getTopicAliasMaximum() {
        Mqtt5Property prop = getProperty(Mqtt5Property.PropertyIdentifier.TOPIC_ALIAS_MAXIMUM);
        return prop != null ? prop.getIntValue() : null;
    }
    
    @Nullable
    public String getAuthenticationMethod() {
        Mqtt5Property prop = getProperty(Mqtt5Property.PropertyIdentifier.AUTHENTICATION_METHOD);
        return prop != null ? prop.getStringValue() : null;
    }
    
    @Nullable
    public byte[] getAuthenticationData() {
        Mqtt5Property prop = getProperty(Mqtt5Property.PropertyIdentifier.AUTHENTICATION_DATA);
        return prop != null ? prop.getBinaryValue() : null;
    }
    
    @Nullable
    public String getReasonString() {
        Mqtt5Property prop = getProperty(Mqtt5Property.PropertyIdentifier.REASON_STRING);
        return prop != null ? prop.getStringValue() : null;
    }
    
    @NotNull
    public List<Mqtt5UserProperty> getUserProperties() {
        List<Mqtt5Property> props = getProperties(Mqtt5Property.PropertyIdentifier.USER_PROPERTY);
        List<Mqtt5UserProperty> userProps = new ArrayList<>();
        for (Mqtt5Property prop : props) {
            Object value = prop.getValue();
            if (value instanceof Mqtt5UserProperty) {
                userProps.add((Mqtt5UserProperty) value);
            }
        }
        return userProps;
    }
}
