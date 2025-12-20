package com.dtc.core.network.mqtt.message.connect;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;

/**
 * MQTT 3.1/3.1.1 CONNECT 消息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3Connect implements MqttMessage {
    
    private final @NotNull MqttProtocolVersion protocolVersion;
    private final @NotNull String clientIdentifier;
    private final int keepAlive;
    private final boolean cleanSession;
    @Nullable
    private final String username;
    @Nullable
    private final byte[] password;
    @Nullable
    private final MqttWillPublish willPublish;
    
    public Mqtt3Connect(@NotNull MqttProtocolVersion protocolVersion,
                       @NotNull String clientIdentifier,
                       int keepAlive,
                       boolean cleanSession,
                       @Nullable String username,
                       @Nullable byte[] password,
                       @Nullable MqttWillPublish willPublish) {
        this.protocolVersion = protocolVersion;
        this.clientIdentifier = clientIdentifier;
        this.keepAlive = keepAlive;
        this.cleanSession = cleanSession;
        this.username = username;
        this.password = password;
        this.willPublish = willPublish;
    }
    
    @Override
    @NotNull
    public MqttMessageType getMessageType() {
        return MqttMessageType.CONNECT;
    }
    
    @Override
    @NotNull
    public MqttProtocolVersion getProtocolVersion() {
        return protocolVersion;
    }
    
    @NotNull
    public String getClientIdentifier() {
        return clientIdentifier;
    }
    
    public int getKeepAlive() {
        return keepAlive;
    }
    
    public boolean isCleanSession() {
        return cleanSession;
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
    
    @Override
    public byte getFixedHeaderByte() {
        // CONNECT 消息类型 = 1, 固定头部 = 0x10
        return 0x10;
    }
    
    @Override
    public int getRemainingLength() {
        // 计算可变头部和载荷的长度
        int length = 0;
        
        // 协议名称: "MQTT" (2 + 4 = 6 bytes)
        length += 6;
        
        // 协议级别: 1 byte
        length += 1;
        
        // 连接标志: 1 byte
        length += 1;
        
        // Keep Alive: 2 bytes
        length += 2;
        
        // Client Identifier
        length += 2 + clientIdentifier.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        
        // Will Topic (if Will Flag is set)
        if (willPublish != null) {
            length += 2 + willPublish.getTopic().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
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
    
    @Override
    @NotNull
    public byte[] encode() {
        io.netty.buffer.ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
        try {
            // 固定头部
            buffer.writeByte(getFixedHeaderByte());
            
            // 剩余长度
            int remainingLength = getRemainingLength();
            com.dtc.core.network.mqtt.codec.MqttCodecUtil.writeRemainingLength(buffer, remainingLength);
            
            // 可变头部
            // 协议名称
            com.dtc.core.network.mqtt.codec.MqttCodecUtil.writeUtf8String(buffer, "MQTT");
            
            // 协议级别
            buffer.writeByte(protocolVersion.getProtocolLevel());
            
            // 连接标志
            byte connectFlags = 0;
            if (cleanSession) {
                connectFlags |= 0x02; // Clean Session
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
            
            // 载荷
            // Client Identifier
            com.dtc.core.network.mqtt.codec.MqttCodecUtil.writeUtf8String(buffer, clientIdentifier);
            
            // Will Topic and Message
            if (willPublish != null) {
                com.dtc.core.network.mqtt.codec.MqttCodecUtil.writeUtf8String(buffer, willPublish.getTopic());
                byte[] willPayload = willPublish.getPayload();
                buffer.writeShort(willPayload.length);
                buffer.writeBytes(willPayload);
            }
            
            // Username
            if (username != null) {
                com.dtc.core.network.mqtt.codec.MqttCodecUtil.writeUtf8String(buffer, username);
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
