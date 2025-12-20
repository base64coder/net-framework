package com.dtc.core.network.mqtt.codec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.connect.MqttWillPublish;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 3.1/3.1.1 消息解码器
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt3Decoder {
    
    private static final Logger log = LoggerFactory.getLogger(Mqtt3Decoder.class);
    
    private static final String PROTOCOL_NAME_MQTT = "MQTT";
    
    /**
     * 解码 MQTT 消息
     * 
     * @param buffer 字节缓冲区
     * @return MQTT 消息，如果解码失败返回 null
     */
    @Nullable
    public static MqttMessage decode(@NotNull ByteBuf buffer) {
        if (buffer.readableBytes() < 2) {
            return null; // 至少需要固定头部（1字节）+ 剩余长度（1字节）
        }
        
        // 读取固定头部
        byte fixedHeader = buffer.readByte();
        int messageType = (fixedHeader >> 4) & 0x0F;
        
        // 读取剩余长度
        int remainingLength = MqttCodecUtil.readRemainingLength(buffer);
        if (remainingLength < 0) {
            log.warn("Invalid remaining length in MQTT message");
            return null;
        }
        
        // 检查是否有足够的数据
        if (buffer.readableBytes() < remainingLength) {
            log.warn("Insufficient data for MQTT message. Expected: {}, Available: {}", 
                remainingLength, buffer.readableBytes());
            return null;
        }
        
        // 根据消息类型解码
        MqttMessageType type = MqttMessageType.valueOf(messageType);
        
        try {
            switch (type) {
                case CONNECT:
                    return decodeConnect(buffer, remainingLength);
                case CONNACK:
                    return decodeConnAck(buffer, remainingLength);
                case PUBLISH:
                    return decodePublish(buffer, fixedHeader, remainingLength);
                case PUBACK:
                    return decodePubAck(buffer, remainingLength);
                case PUBREC:
                    return decodePubRec(buffer, remainingLength);
                case PUBREL:
                    return decodePubRel(buffer, remainingLength);
                case PUBCOMP:
                    return decodePubComp(buffer, remainingLength);
                case SUBSCRIBE:
                    return decodeSubscribe(buffer, remainingLength);
                case SUBACK:
                    return decodeSubAck(buffer, remainingLength);
                case UNSUBSCRIBE:
                    return decodeUnsubscribe(buffer, remainingLength);
                case UNSUBACK:
                    return decodeUnsubAck(buffer, remainingLength);
                case PINGREQ:
                    return decodePingReq(buffer, remainingLength);
                case PINGRESP:
                    return decodePingResp(buffer, remainingLength);
                case DISCONNECT:
                    return decodeDisconnect(buffer, remainingLength);
                default:
                    log.warn("Unsupported MQTT message type: {}", type);
                    return null;
            }
        } catch (Exception e) {
            log.error("Error decoding MQTT message type: {}", type, e);
            return null;
        }
    }
    
    /**
     * 解码 CONNECT 消息
     */
    @Nullable
    private static Mqtt3Connect decodeConnect(@NotNull ByteBuf buffer, int remainingLength) {
        // 读取协议名称
        String protocolName = MqttCodecUtil.readUtf8String(buffer);
        if (protocolName == null || !PROTOCOL_NAME_MQTT.equals(protocolName)) {
            log.warn("Invalid protocol name: {}", protocolName);
            return null;
        }
        
        // 读取协议级别
        int protocolLevel = buffer.readUnsignedByte();
        MqttProtocolVersion protocolVersion;
        try {
            protocolVersion = MqttProtocolVersion.fromProtocolLevel(protocolLevel);
        } catch (IllegalArgumentException e) {
            log.warn("Unsupported protocol level: {}", protocolLevel);
            return null;
        }
        
        // 读取连接标志
        byte connectFlags = buffer.readByte();
        boolean cleanSession = (connectFlags & 0x02) != 0;
        boolean willFlag = (connectFlags & 0x04) != 0;
        int willQoS = (connectFlags & 0x18) >> 3;
        boolean willRetain = (connectFlags & 0x20) != 0;
        boolean passwordFlag = (connectFlags & 0x40) != 0;
        boolean usernameFlag = (connectFlags & 0x80) != 0;
        
        // 验证连接标志
        if ((connectFlags & 0x01) != 0) {
            log.warn("Reserved bit in connect flags is set");
            return null;
        }
        
        if (passwordFlag && !usernameFlag) {
            log.warn("Password flag set without username flag");
            return null;
        }
        
        // 读取 Keep Alive
        int keepAlive = buffer.readUnsignedShort();
        
        // 读取 Client Identifier
        String clientId = MqttCodecUtil.readUtf8String(buffer);
        if (clientId == null) {
            log.warn("Invalid client identifier");
            return null;
        }
        
        // 如果 Client ID 为空且 Clean Session = false，需要生成或拒绝
        if (clientId.isEmpty() && !cleanSession) {
            log.warn("Empty client ID with persistent session not allowed");
            return null;
        }
        
        // 读取 Will Topic 和 Will Message
        MqttWillPublish willPublish = null;
        if (willFlag) {
            String willTopic = MqttCodecUtil.readUtf8String(buffer);
            if (willTopic == null) {
                log.warn("Invalid will topic");
                return null;
            }
            
            int willMessageLength = buffer.readUnsignedShort();
            if (buffer.readableBytes() < willMessageLength) {
                log.warn("Insufficient data for will message");
                return null;
            }
            byte[] willMessage = new byte[willMessageLength];
            buffer.readBytes(willMessage);
            
            MqttQoS willQoSLevel = MqttQoS.fromValue(willQoS);
            willPublish = new MqttWillPublish(willTopic, willMessage, willQoSLevel, willRetain);
        }
        
        // 读取 Username
        String username = null;
        if (usernameFlag) {
            username = MqttCodecUtil.readUtf8String(buffer);
            if (username == null) {
                log.warn("Invalid username");
                return null;
            }
        }
        
        // 读取 Password
        byte[] password = null;
        if (passwordFlag) {
            int passwordLength = buffer.readUnsignedShort();
            if (buffer.readableBytes() < passwordLength) {
                log.warn("Insufficient data for password");
                return null;
            }
            password = new byte[passwordLength];
            buffer.readBytes(password);
        }
        
        return new Mqtt3Connect(protocolVersion, clientId, keepAlive, cleanSession, 
                               username, password, willPublish);
    }
    
    /**
     * 解码 CONNACK 消息
     */
    @Nullable
    private static Mqtt3ConnAck decodeConnAck(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength != 2) {
            log.warn("Invalid CONNACK remaining length: {}", remainingLength);
            return null;
        }
        
        byte flags = buffer.readByte();
        boolean sessionPresent = (flags & 0x01) != 0;
        
        int returnCode = buffer.readUnsignedByte();
        MqttConnAckReturnCode code = MqttConnAckReturnCode.fromCode(returnCode);
        
        // 默认使用 MQTT 3.1.1（CONNACK 通常是服务器发送的，协议版本应该在连接时确定）
        return new Mqtt3ConnAck(MqttProtocolVersion.MQTT_3_1_1, sessionPresent, code);
    }
    
    /**
     * 解码 PUBLISH 消息
     */
    @Nullable
    private static MqttMessage decodePublish(@NotNull ByteBuf buffer, byte fixedHeader, int remainingLength) {
        // 解析固定头部标志
        boolean duplicate = (fixedHeader & 0x08) != 0;
        int qosValue = (fixedHeader & 0x06) >> 1;
        boolean retain = (fixedHeader & 0x01) != 0;
        
        MqttQoS qos = MqttQoS.valueOf(qosValue);
        if (qos == null) {
            log.warn("Invalid QoS value in PUBLISH: {}", qosValue);
            return null;
        }
        
        // 读取 Topic Name
        String topic = MqttCodecUtil.readUtf8String(buffer);
        if (topic == null) {
            log.warn("Invalid topic name in PUBLISH");
            return null;
        }
        
        // 读取 Packet Identifier (only if QoS > 0)
        int packetIdentifier = 0;
        if (qos.getValue() > 0) {
            packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
            if (packetIdentifier < 0) {
                log.warn("Invalid packet identifier in PUBLISH");
                return null;
            }
        }
        
        // 读取 Payload
        int payloadLength = remainingLength - 
            (2 + topic.getBytes(java.nio.charset.StandardCharsets.UTF_8).length) -
            (qos.getValue() > 0 ? 2 : 0);
        
        if (payloadLength < 0 || buffer.readableBytes() < payloadLength) {
            log.warn("Invalid payload length in PUBLISH");
            return null;
        }
        
        byte[] payload = new byte[payloadLength];
        buffer.readBytes(payload);
        
        return new com.dtc.core.network.mqtt.message.publish.Mqtt3Publish(
            topic, payload, qos, retain, duplicate, packetIdentifier);
    }
    
    /**
     * 解码 PUBACK 消息
     */
    @Nullable
    private static MqttMessage decodePubAck(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength != 2) {
            log.warn("Invalid PUBACK remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in PUBACK");
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.publish.Mqtt3PubAck(packetIdentifier);
    }
    
    /**
     * 解码 SUBSCRIBE 消息
     */
    @Nullable
    private static MqttMessage decodeSubscribe(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 2) {
            log.warn("Invalid SUBSCRIBE remaining length: {}", remainingLength);
            return null;
        }
        
        // 读取 Packet Identifier
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in SUBSCRIBE");
            return null;
        }
        
        // 读取订阅列表
        java.util.List<com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe.SubscriptionRequest> subscriptions = 
            new java.util.ArrayList<>();
        
        while (buffer.readableBytes() > 0) {
            // 读取 Topic Filter
            String topicFilter = MqttCodecUtil.readUtf8String(buffer);
            if (topicFilter == null) {
                log.warn("Invalid topic filter in SUBSCRIBE");
                return null;
            }
            
            // 读取 Requested QoS
            if (buffer.readableBytes() < 1) {
                log.warn("Insufficient data for QoS in SUBSCRIBE");
                return null;
            }
            int qosValue = buffer.readUnsignedByte();
            if (qosValue > 2) {
                log.warn("Invalid QoS value in SUBSCRIBE: {}", qosValue);
                return null;
            }
            
            MqttQoS qos = MqttQoS.fromValue(qosValue);
            subscriptions.add(new com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe.SubscriptionRequest(topicFilter, qos));
        }
        
        if (subscriptions.isEmpty()) {
            log.warn("SUBSCRIBE message contains no subscriptions");
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe(packetIdentifier, subscriptions);
    }
    
    /**
     * 解码 UNSUBSCRIBE 消息
     */
    @Nullable
    private static MqttMessage decodeUnsubscribe(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 2) {
            log.warn("Invalid UNSUBSCRIBE remaining length: {}", remainingLength);
            return null;
        }
        
        // 读取 Packet Identifier
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in UNSUBSCRIBE");
            return null;
        }
        
        // 读取主题过滤器列表
        java.util.List<String> topicFilters = new java.util.ArrayList<>();
        
        while (buffer.readableBytes() > 0) {
            String topicFilter = MqttCodecUtil.readUtf8String(buffer);
            if (topicFilter == null) {
                log.warn("Invalid topic filter in UNSUBSCRIBE");
                return null;
            }
            topicFilters.add(topicFilter);
        }
        
        if (topicFilters.isEmpty()) {
            log.warn("UNSUBSCRIBE message contains no topic filters");
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.unsubscribe.Mqtt3Unsubscribe(packetIdentifier, topicFilters);
    }
    
    /**
     * 解码 PINGREQ 消息
     */
    @Nullable
    private static MqttMessage decodePingReq(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength != 0) {
            log.warn("Invalid PINGREQ remaining length: {}", remainingLength);
            return null;
        }
        return new com.dtc.core.network.mqtt.message.ping.Mqtt3PingReq();
    }
    
    /**
     * 解码 PUBREC 消息
     */
    @Nullable
    private static MqttMessage decodePubRec(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength != 2) {
            log.warn("Invalid PUBREC remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in PUBREC");
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.publish.Mqtt3PubRec(packetIdentifier);
    }
    
    /**
     * 解码 PUBREL 消息
     */
    @Nullable
    private static MqttMessage decodePubRel(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength != 2) {
            log.warn("Invalid PUBREL remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in PUBREL");
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.publish.Mqtt3PubRel(packetIdentifier);
    }
    
    /**
     * 解码 PUBCOMP 消息
     */
    @Nullable
    private static MqttMessage decodePubComp(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength != 2) {
            log.warn("Invalid PUBCOMP remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in PUBCOMP");
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.publish.Mqtt3PubComp(packetIdentifier);
    }
    
    /**
     * 解码 SUBACK 消息
     */
    @Nullable
    private static MqttMessage decodeSubAck(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 2) {
            log.warn("Invalid SUBACK remaining length: {}", remainingLength);
            return null;
        }
        
        // 读取 Packet Identifier
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in SUBACK");
            return null;
        }
        
        // 读取 Granted QoS 列表
        int qosCount = remainingLength - 2;
        if (qosCount < 0 || buffer.readableBytes() < qosCount) {
            log.warn("Invalid QoS count in SUBACK: {}", qosCount);
            return null;
        }
        
        java.util.List<MqttQoS> grantedQosLevels = new java.util.ArrayList<>();
        for (int i = 0; i < qosCount; i++) {
            int qosValue = buffer.readUnsignedByte();
            if (qosValue > 2) {
                log.warn("Invalid QoS value in SUBACK: {}", qosValue);
                return null;
            }
            MqttQoS qos = MqttQoS.fromValue(qosValue);
            grantedQosLevels.add(qos);
        }
        
        if (grantedQosLevels.isEmpty()) {
            log.warn("SUBACK message contains no QoS levels");
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.suback.Mqtt3SubAck(packetIdentifier, grantedQosLevels);
    }
    
    /**
     * 解码 UNSUBACK 消息
     */
    @Nullable
    private static MqttMessage decodeUnsubAck(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength != 2) {
            log.warn("Invalid UNSUBACK remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in UNSUBACK");
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.unsuback.Mqtt3UnsubAck(packetIdentifier);
    }
    
    /**
     * 解码 PINGRESP 消息
     */
    @Nullable
    private static MqttMessage decodePingResp(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength != 0) {
            log.warn("Invalid PINGRESP remaining length: {}", remainingLength);
            return null;
        }
        return new com.dtc.core.network.mqtt.message.ping.Mqtt3PingResp();
    }
    
    /**
     * 解码 DISCONNECT 消息
     */
    @Nullable
    private static MqttMessage decodeDisconnect(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength != 0) {
            log.warn("Invalid DISCONNECT remaining length: {}", remainingLength);
            return null;
        }
        return new com.dtc.core.network.mqtt.message.disconnect.Mqtt3Disconnect();
    }
}
