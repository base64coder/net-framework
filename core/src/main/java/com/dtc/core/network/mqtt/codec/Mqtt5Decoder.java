package com.dtc.core.network.mqtt.codec;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.auth.Mqtt5Auth;
import com.dtc.core.network.mqtt.message.connack.Mqtt5ConnAck;
import com.dtc.core.network.mqtt.message.connect.Mqtt5Connect;
import com.dtc.core.network.mqtt.message.connect.MqttWillPublish;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt5Disconnect;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5ReasonCode;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubAck;
import com.dtc.core.network.mqtt.message.publish.Mqtt5Publish;
import com.dtc.core.network.mqtt.message.suback.Mqtt5SubAck;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt5Subscribe;

import io.netty.buffer.ByteBuf;

/**
 * MQTT 5.0 消息解码器
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class Mqtt5Decoder {
    
    private static final Logger log = LoggerFactory.getLogger(Mqtt5Decoder.class);
    
    private static final String PROTOCOL_NAME_MQTT = "MQTT";
    
    /**
     * 解码 MQTT 5.0 消息
     */
    @Nullable
    public static MqttMessage decode(@NotNull ByteBuf buffer) {
        if (buffer.readableBytes() < 2) {
            return null;
        }
        
        // 读取固定头部
        byte fixedHeader = buffer.readByte();
        int messageType = (fixedHeader >> 4) & 0x0F;
        
        // 读取剩余长度
        int remainingLength = MqttCodecUtil.readRemainingLength(buffer);
        if (remainingLength < 0) {
            log.warn("Invalid remaining length in MQTT 5.0 message");
            return null;
        }
        
        if (buffer.readableBytes() < remainingLength) {
            log.warn("Insufficient data for MQTT 5.0 message");
            return null;
        }
        
        MqttMessageType type = MqttMessageType.valueOf(messageType);
        int payloadStart = buffer.readerIndex();

        try {
            MqttMessage decoded = switch (type) {
                case CONNECT -> decodeConnect(buffer, remainingLength);
                case CONNACK -> decodeConnAck(buffer, remainingLength);
                case PUBLISH -> decodePublish(buffer, fixedHeader, remainingLength);
                case PUBACK -> decodePubAck(buffer, remainingLength);
                case PUBREC -> decodePubRec(buffer, remainingLength);
                case PUBREL -> decodePubRel(buffer, remainingLength);
                case PUBCOMP -> decodePubComp(buffer, remainingLength);
                case SUBSCRIBE -> decodeSubscribe(buffer, remainingLength);
                case SUBACK -> decodeSubAck(buffer, remainingLength);
                case UNSUBSCRIBE -> decodeUnsubscribe(buffer, remainingLength);
                case UNSUBACK -> decodeUnsubAck(buffer, remainingLength);
                case DISCONNECT -> decodeDisconnect(buffer, remainingLength);
                case AUTH -> decodeAuth(buffer, remainingLength);
                default -> {
                    log.warn("Unsupported MQTT 5.0 message type: {}", type);
                    yield null;
                }
            };
            if (decoded == null) {
                buffer.readerIndex(payloadStart);
            }
            return decoded;
        } catch (Exception e) {
            buffer.readerIndex(payloadStart);
            log.error("Error decoding MQTT 5.0 message type: {}", type, e);
            return null;
        }
    }
    
    /**
     * 解码 CONNECT 消息
     */
    @Nullable
    private static Mqtt5Connect decodeConnect(@NotNull ByteBuf buffer, int remainingLength) {
        // 读取协议名称
        String protocolName = MqttCodecUtil.readUtf8String(buffer);
        if (protocolName == null || !PROTOCOL_NAME_MQTT.equals(protocolName)) {
            log.warn("Invalid protocol name: {}", protocolName);
            return null;
        }
        
        // 读取协议级别
        int protocolLevel = buffer.readUnsignedByte();
        if (protocolLevel != 5) {
            log.warn("Invalid protocol level for MQTT 5.0: {}", protocolLevel);
            return null;
        }
        
        // 读取连接标志
        byte connectFlags = buffer.readByte();
        boolean cleanStart = (connectFlags & 0x02) != 0;
        boolean willFlag = (connectFlags & 0x04) != 0;
        int willQoS = (connectFlags & 0x18) >> 3;
        boolean willRetain = (connectFlags & 0x20) != 0;
        boolean passwordFlag = (connectFlags & 0x40) != 0;
        boolean usernameFlag = (connectFlags & 0x80) != 0;
        
        // 读取 Keep Alive
        int keepAlive = buffer.readUnsignedShort();
        
        // 读取 Properties
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        // 读取 Client Identifier
        String clientId = MqttCodecUtil.readUtf8String(buffer);
        if (clientId == null) {
            log.warn("Invalid client identifier");
            return null;
        }
        
        // 读取 Will Properties and Will Payload
        MqttWillPublish willPublish = null;
        if (willFlag) {
            // Will Properties Length
            int willPropertiesLength = MqttCodecUtil.readRemainingLength(buffer);
            if (willPropertiesLength > 0) {
                // 跳过 Will Properties（简化实现）
                buffer.skipBytes(willPropertiesLength);
            }
            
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
        
        return new Mqtt5Connect(clientId, keepAlive, cleanStart, username, password, willPublish, properties);
    }
    
    /**
     * 解码 CONNACK 消息
     */
    @Nullable
    private static Mqtt5ConnAck decodeConnAck(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 3) {
            // MQTT 3.1.1 CONNACK 固定 2 字节；MQTT 5.0 至少含 Property Length
            return null;
        }
        
        if (remainingLength < 2) {
            log.warn("Invalid CONNACK remaining length: {}", remainingLength);
            return null;
        }
        
        byte flags = buffer.readByte();
        boolean sessionPresent = (flags & 0x01) != 0;
        
        int reasonCodeValue = buffer.readUnsignedByte();
        Mqtt5ReasonCode reasonCode = Mqtt5ReasonCode.fromConnAckValue(reasonCodeValue);
        
        // 读取 Properties
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        return new Mqtt5ConnAck(sessionPresent, reasonCode, properties);
    }
    
    /**
     * 解码 PUBLISH 消息
     */
    @Nullable
    private static Mqtt5Publish decodePublish(@NotNull ByteBuf buffer, byte fixedHeader, int remainingLength) {
        boolean duplicate = (fixedHeader & 0x08) != 0;
        int qosValue = (fixedHeader & 0x06) >> 1;
        boolean retain = (fixedHeader & 0x01) != 0;
        
        MqttQoS qos = MqttQoS.valueOf(qosValue);
        if (qos == null) {
            log.warn("Invalid QoS value in PUBLISH: {}", qosValue);
            return null;
        }
        
        int varHeaderStart = buffer.readerIndex();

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
        
        // 读取 Properties
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }

        int payloadLength = remainingLength - (buffer.readerIndex() - varHeaderStart);

        if (payloadLength < 0 || buffer.readableBytes() < payloadLength) {
            log.warn("Invalid payload length in PUBLISH: remaining={}, consumed={}, payload={}",
                    remainingLength, buffer.readerIndex() - varHeaderStart, payloadLength);
            return null;
        }
        
        byte[] payload = new byte[payloadLength];
        buffer.readBytes(payload);
        
        return new Mqtt5Publish(topic, payload, qos, retain, duplicate, packetIdentifier, properties);
    }
    
    /**
     * 解码 PUBACK 消息
     */
    @Nullable
    private static Mqtt5PubAck decodePubAck(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 3) {
            log.warn("Invalid PUBACK remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in PUBACK");
            return null;
        }
        
        int reasonCodeValue = buffer.readUnsignedByte();
        Mqtt5ReasonCode reasonCode = Mqtt5ReasonCode.fromPubAckValue(reasonCodeValue);
        
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        return new Mqtt5PubAck(packetIdentifier, reasonCode, properties);
    }
    
    /**
     * 解码 SUBSCRIBE 消息
     */
    @Nullable
    private static Mqtt5Subscribe decodeSubscribe(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 2) {
            log.warn("Invalid SUBSCRIBE remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in SUBSCRIBE");
            return null;
        }
        
        // 读取 Properties
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        // 读取订阅列表
        List<Mqtt5Subscribe.SubscriptionRequest> subscriptions = new ArrayList<>();
        
        while (buffer.readableBytes() > 0) {
            String topicFilter = MqttCodecUtil.readUtf8String(buffer);
            if (topicFilter == null) {
                break;
            }
            
            if (buffer.readableBytes() < 1) {
                log.warn("Insufficient data for subscription options");
                return null;
            }
            
            byte options = buffer.readByte();
            int qosValue = options & 0x03;
            MqttQoS qos = MqttQoS.fromValue(qosValue);
            if (qos == null) {
                log.warn("Invalid QoS value in SUBSCRIBE: {}", qosValue);
                return null;
            }
            
            subscriptions.add(new Mqtt5Subscribe.SubscriptionRequest(topicFilter, qos));
        }
        
        if (subscriptions.isEmpty()) {
            log.warn("SUBSCRIBE message contains no subscriptions");
            return null;
        }
        
        return new Mqtt5Subscribe(packetIdentifier, subscriptions, properties);
    }
    
    /**
     * 解码 SUBACK 消息
     */
    @Nullable
    private static Mqtt5SubAck decodeSubAck(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 2) {
            log.warn("Invalid SUBACK remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in SUBACK");
            return null;
        }
        
        // 读取 Properties
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        // 读取 Reason Codes
        List<Mqtt5ReasonCode> reasonCodes = new ArrayList<>();
        while (buffer.readableBytes() > 0) {
            int reasonCodeValue = buffer.readUnsignedByte();
            Mqtt5ReasonCode reasonCode = Mqtt5ReasonCode.fromSubAckValue(reasonCodeValue);
            reasonCodes.add(reasonCode);
        }
        
        return new Mqtt5SubAck(packetIdentifier, reasonCodes, properties);
    }
    
    /**
     * 解码 DISCONNECT 消息
     */
    @Nullable
    private static Mqtt5Disconnect decodeDisconnect(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 1) {
            log.warn("Invalid DISCONNECT remaining length: {}", remainingLength);
            return null;
        }
        
        int reasonCodeValue = buffer.readUnsignedByte();
        Mqtt5ReasonCode reasonCode = Mqtt5ReasonCode.fromDisconnectValue(reasonCodeValue);
        
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        return new Mqtt5Disconnect(reasonCode, properties);
    }
    
    /**
     * 解码 PUBREC 消息
     */
    @Nullable
    private static MqttMessage decodePubRec(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 3) {
            log.warn("Invalid PUBREC remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in PUBREC");
            return null;
        }
        
        int reasonCodeValue = buffer.readUnsignedByte();
        Mqtt5ReasonCode reasonCode = Mqtt5ReasonCode.fromPubAckValue(reasonCodeValue);
        
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.publish.Mqtt5PubRec(packetIdentifier, reasonCode, properties);
    }
    
    /**
     * 解码 PUBREL 消息
     */
    @Nullable
    private static MqttMessage decodePubRel(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 3) {
            log.warn("Invalid PUBREL remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in PUBREL");
            return null;
        }
        
        int reasonCodeValue = buffer.readUnsignedByte();
        Mqtt5ReasonCode reasonCode = Mqtt5ReasonCode.fromPubAckValue(reasonCodeValue);
        
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.publish.Mqtt5PubRel(packetIdentifier, reasonCode, properties);
    }
    
    /**
     * 解码 PUBCOMP 消息
     */
    @Nullable
    private static MqttMessage decodePubComp(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 3) {
            log.warn("Invalid PUBCOMP remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in PUBCOMP");
            return null;
        }
        
        int reasonCodeValue = buffer.readUnsignedByte();
        Mqtt5ReasonCode reasonCode = Mqtt5ReasonCode.fromPubAckValue(reasonCodeValue);
        
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.publish.Mqtt5PubComp(packetIdentifier, reasonCode, properties);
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
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in UNSUBSCRIBE");
            return null;
        }
        
        // 读取 Properties
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        // 读取主题过滤器列表
        List<String> topicFilters = new ArrayList<>();
        
        while (buffer.readableBytes() > 0) {
            String topicFilter = MqttCodecUtil.readUtf8String(buffer);
            if (topicFilter == null) {
                break;
            }
            topicFilters.add(topicFilter);
        }
        
        if (topicFilters.isEmpty()) {
            log.warn("UNSUBSCRIBE message contains no topic filters");
            return null;
        }
        
        return new com.dtc.core.network.mqtt.message.unsubscribe.Mqtt5Unsubscribe(packetIdentifier, topicFilters, properties);
    }
    
    /**
     * 解码 UNSUBACK 消息
     */
    @Nullable
    private static MqttMessage decodeUnsubAck(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength == 2) {
            // MQTT 3.1.1 UNSUBACK 仅含 Packet Identifier
            return null;
        }

        if (remainingLength < 2) {
            log.warn("Invalid UNSUBACK remaining length: {}", remainingLength);
            return null;
        }
        
        int packetIdentifier = MqttCodecUtil.readPacketIdentifier(buffer);
        if (packetIdentifier < 0) {
            log.warn("Invalid packet identifier in UNSUBACK");
            return null;
        }
        
        // 读取 Properties
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        // 读取 Reason Codes
        List<Mqtt5ReasonCode> reasonCodes = new ArrayList<>();
        while (buffer.readableBytes() > 0) {
            int reasonCodeValue = buffer.readUnsignedByte();
            Mqtt5ReasonCode reasonCode = Mqtt5ReasonCode.fromUnsubAckValue(reasonCodeValue);
            reasonCodes.add(reasonCode);
        }
        
        return new com.dtc.core.network.mqtt.message.unsuback.Mqtt5UnsubAck(packetIdentifier, reasonCodes, properties);
    }
    
    /**
     * 解码 AUTH 消息
     */
    @Nullable
    private static Mqtt5Auth decodeAuth(@NotNull ByteBuf buffer, int remainingLength) {
        if (remainingLength < 1) {
            log.warn("Invalid AUTH remaining length: {}", remainingLength);
            return null;
        }
        
        int reasonCodeValue = buffer.readUnsignedByte();
        Mqtt5ReasonCode reasonCode = Mqtt5ReasonCode.fromAuthValue(reasonCodeValue);
        
        Mqtt5Properties properties = decodeProperties(buffer);
        if (properties == null) {
            return null;
        }
        
        return new Mqtt5Auth(reasonCode, properties);
    }
    
    /**
     * 解码 Properties
     */
    @Nullable
    private static Mqtt5Properties decodeProperties(@NotNull ByteBuf buffer) {
        Mqtt5Properties properties = new Mqtt5Properties();

        if (buffer.readableBytes() < 1) {
            return properties;
        }

        int propsStart = buffer.readerIndex();
        int propertiesLength = MqttCodecUtil.readRemainingLength(buffer);
        if (propertiesLength < 0) {
            buffer.readerIndex(propsStart);
            return null;
        }
        if (propertiesLength == 0) {
            return properties;
        }
        if (buffer.readableBytes() < propertiesLength) {
            buffer.readerIndex(propsStart);
            return null;
        }
        
        int endPos = buffer.readerIndex() + propertiesLength;
        
        while (buffer.readerIndex() < endPos) {
            int propertyId = buffer.readUnsignedByte();
            Mqtt5Property.PropertyIdentifier identifier = 
                Mqtt5Property.PropertyIdentifier.fromValue(propertyId);
            
            if (identifier == null) {
                log.warn("Unknown property identifier: {}", propertyId);
                break; // 跳过未知属性
            }
            
            Object value = null;
            
            // 根据属性类型读取值（简化实现）
            switch (identifier) {
                case SESSION_EXPIRY_INTERVAL:
                case RECEIVE_MAXIMUM:
                case MAXIMUM_PACKET_SIZE:
                case TOPIC_ALIAS_MAXIMUM:
                case TOPIC_ALIAS:
                case MAXIMUM_QOS:
                case RETAIN_AVAILABLE:
                case WILDCARD_SUBSCRIPTION_AVAILABLE:
                case SUBSCRIPTION_IDENTIFIER_AVAILABLE:
                case SHARED_SUBSCRIPTION_AVAILABLE:
                case MESSAGE_EXPIRY_INTERVAL:
                case WILL_DELAY_INTERVAL:
                case SUBSCRIPTION_IDENTIFIER:
                    value = buffer.readInt();
                    break;
                case CONTENT_TYPE:
                case RESPONSE_TOPIC:
                case ASSIGNED_CLIENT_IDENTIFIER:
                case AUTHENTICATION_METHOD:
                case RESPONSE_INFORMATION:
                case SERVER_REFERENCE:
                case REASON_STRING:
                    value = MqttCodecUtil.readUtf8String(buffer);
                    break;
                case CORRELATION_DATA:
                case AUTHENTICATION_DATA:
                    int length = buffer.readUnsignedShort();
                    byte[] data = new byte[length];
                    buffer.readBytes(data);
                    value = data;
                    break;
                case USER_PROPERTY:
                    String key = MqttCodecUtil.readUtf8String(buffer);
                    String val = MqttCodecUtil.readUtf8String(buffer);
                    if (key != null && val != null) {
                        value = new com.dtc.core.network.mqtt.message.mqtt5.Mqtt5UserProperty(key, val);
                    }
                    break;
                default:
                    log.warn("Unhandled property type: {}", identifier);
                    break;
            }
            
            if (value != null) {
                properties.addProperty(new Mqtt5Property(identifier, value));
            }
        }
        
        return properties;
    }
    
    /**
     * 计算属性长度
     */
    private static int calculatePropertiesLength(@NotNull Mqtt5Properties properties) {
        int length = MqttCodecUtil.calculateRemainingLengthBytes(0); // Properties Length 编码长度
        for (Mqtt5Property prop : properties.getAllProperties()) {
            length += 1; // Property Identifier
            if (prop.isIntValue()) {
                length += 4;
            } else if (prop.isStringValue()) {
                String str = prop.getStringValue();
                length += 2 + str.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            } else if (prop.isBinaryValue()) {
                length += 2 + prop.getBinaryValue().length;
            } else if (prop.getValue() instanceof com.dtc.core.network.mqtt.message.mqtt5.Mqtt5UserProperty userProp) {
                length += 2 + userProp.getKey().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                length += 2 + userProp.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            }
        }
        return length;
    }
}
