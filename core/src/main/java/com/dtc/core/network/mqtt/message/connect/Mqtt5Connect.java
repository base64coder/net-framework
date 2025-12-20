package com.dtc.core.network.mqtt.message.connect;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.codec.MqttCodecUtil;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 5.0 CONNECT 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt5Connect implements MqttMessage {
    
    private final @NotNull String clientIdentifier;
    private final int keepAlive;
    private final boolean cleanStart; // MQTT 5.0 使用 cleanStart 替代 cleanSession
    @Nullable
    private final String username;
    @Nullable
    private final byte[] password;
    @Nullable
    private final MqttWillPublish willPublish;
    @NotNull
    private final Mqtt5Properties properties;
    
    public Mqtt5Connect(@NotNull String clientIdentifier,
                       int keepAlive,
                       boolean cleanStart,
                       @Nullable String username,
                       @Nullable byte[] password,
                       @Nullable MqttWillPublish willPublish,
                       @NotNull Mqtt5Properties properties) {
        this.clientIdentifier = clientIdentifier;
        this.keepAlive = keepAlive;
        this.cleanStart = cleanStart;
        this.username = username;
        this.password = password;
        this.willPublish = willPublish;
        this.properties = properties;
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.CONNECT;
    }
    
    @Override
    @NotNull
    public MqttProtocolVersion getProtocolVersion() {
        return MqttProtocolVersion.MQTT_5_0;
    }
    
    @NotNull
    public String getClientIdentifier() {
        return clientIdentifier;
    }
    
    public int getKeepAlive() {
        return keepAlive;
    }
    
    public boolean isCleanStart() {
        return cleanStart;
    }
    
    @Nullable
    public String getUsername() {
        return username;
    }
    
    @Nullable
    public byte[] getPassword() {
        return password;
    }
    
    @Nullable
    public MqttWillPublish getWillPublish() {
        return willPublish;
    }
    
    @NotNull
    public Mqtt5Properties getProperties() {
        return properties;
    }
    
    @Override
    public byte getFixedHeaderByte() {
        return 0x10; // CONNECT 消息类型 = 1
    }
    
    @Override
    public int getRemainingLength() {
        int length = 0;
        
        // 协议名称: "MQTT" (2 + 4 = 6 bytes)
        length += 6;
        
        // 协议级别: 5 (1 byte)
        length += 1;
        
        // Connect Flags: 1 byte
        length += 1;
        
        // Keep Alive: 2 bytes
        length += 2;
        
        // Properties Length (可变长度编码)
        int propertiesLength = calculatePropertiesLength();
        length += MqttCodecUtil.calculateRemainingLengthBytes(propertiesLength);
        length += propertiesLength;
        
        // Client Identifier
        length += 2 + clientIdentifier.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        
        // Will Properties (if Will Flag is set)
        if (willPublish != null) {
            // Will Properties Length
            length += MqttCodecUtil.calculateRemainingLengthBytes(0); // 简化：假设 Will Properties 为空
            // Will Topic
            length += 2 + willPublish.getTopic().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            // Will Payload
            length += 2 + willPublish.getPayload().length;
        }
        
        // Username (if Username Flag is set)
        if (username != null) {
            length += 2 + username.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        }
        
        // Password (if Password Flag is set)
        if (password != null) {
            length += 2 + password.length;
        }
        
        return length;
    }
    
    private int calculatePropertiesLength() {
        // 简化实现：计算属性长度
        int length = 0;
        for (com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property prop : properties.getAllProperties()) {
            length += 1; // Property Identifier
            // 根据属性类型添加值长度
            if (prop.isIntValue()) {
                length += 4; // 假设是 4 字节整数
            } else if (prop.isStringValue()) {
                String str = prop.getStringValue();
                length += 2 + str.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            } else if (prop.isBinaryValue()) {
                length += 2 + prop.getBinaryValue().length;
            }
        }
        return length;
    }
    
    @Override
    @NotNull
    public byte[] encode() {
        ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
        try {
            // 固定头部
            buffer.writeByte(getFixedHeaderByte());
            
            // 剩余长度
            int remainingLength = getRemainingLength();
            MqttCodecUtil.writeRemainingLength(buffer, remainingLength);
            
            // 可变头部
            // 协议名称
            MqttCodecUtil.writeUtf8String(buffer, "MQTT");
            
            // 协议级别: 5
            buffer.writeByte(5);
            
            // 连接标志
            byte connectFlags = 0;
            if (cleanStart) {
                connectFlags |= 0x02; // Clean Start
            }
            if (willPublish != null) {
                connectFlags |= 0x04; // Will Flag
                connectFlags |= (willPublish.getQos().getValue() << 3); // Will QoS
                if (willPublish.isRetain()) {
                    connectFlags |= 0x20; // Will Retain
                }
            }
            if (password != null) {
                connectFlags |= 0x40; // Password Flag
            }
            if (username != null) {
                connectFlags |= 0x80; // Username Flag
            }
            buffer.writeByte(connectFlags);
            
            // Keep Alive
            buffer.writeShort(keepAlive);
            
            // Properties Length
            int propertiesLength = calculatePropertiesLength();
            MqttCodecUtil.writeRemainingLength(buffer, propertiesLength);
            
            // Properties
            for (com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property prop : properties.getAllProperties()) {
                buffer.writeByte(prop.getIdentifier().getValue());
                if (prop.isIntValue()) {
                    buffer.writeInt(prop.getIntValue());
                } else if (prop.isStringValue()) {
                    MqttCodecUtil.writeUtf8String(buffer, prop.getStringValue());
                } else if (prop.isBinaryValue()) {
                    byte[] data = prop.getBinaryValue();
                    buffer.writeShort(data.length);
                    buffer.writeBytes(data);
                }
            }
            
            // 载荷
            // Client Identifier
            MqttCodecUtil.writeUtf8String(buffer, clientIdentifier);
            
            // Will Properties and Will Payload
            if (willPublish != null) {
                // Will Properties Length (简化：假设为空)
                MqttCodecUtil.writeRemainingLength(buffer, 0);
                // Will Topic
                MqttCodecUtil.writeUtf8String(buffer, willPublish.getTopic());
                // Will Payload
                byte[] willPayload = willPublish.getPayload();
                buffer.writeShort(willPayload.length);
                buffer.writeBytes(willPayload);
            }
            
            // Username
            if (username != null) {
                MqttCodecUtil.writeUtf8String(buffer, username);
            }
            
            // Password
            if (password != null) {
                buffer.writeShort(password.length);
                buffer.writeBytes(password);
            }
            
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }
}
