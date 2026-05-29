package com.dtc.core.network.mqtt.message.mqtt5;

import com.dtc.api.annotations.Nullable;

/**
 * MQTT 5.0 原因码
 * 
 * MQTT 5.0 使用原因码替代了 3.1.1 的返回码，提供了更详细的错误信息
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public enum Mqtt5ReasonCode {
    
    // 成功 (0x00)
    SUCCESS(0x00),
    
    // 正常断开 (0x00 for DISCONNECT)
    NORMAL_DISCONNECTION(0x00),
    
    // 授予 QoS 0 (0x00 for SUBACK)
    GRANTED_QOS_0(0x00),
    
    // 授予 QoS 1 (0x01 for SUBACK)
    GRANTED_QOS_1(0x01),
    
    // 授予 QoS 2 (0x02 for SUBACK)
    GRANTED_QOS_2(0x02),
    
    // 断开连接，带 Will 消息 (0x04 for DISCONNECT)
    DISCONNECT_WITH_WILL_MESSAGE(0x04),
    
    // 无匹配订阅 (0x10 for SUBACK, UNSUBACK)
    NO_MATCHING_SUBSCRIBERS(0x10),
    
    // 无订阅存在 (0x11 for UNSUBACK)
    NO_SUBSCRIPTION_EXISTED(0x11),
    
    // 继续认证 (0x18 for AUTH)
    CONTINUE_AUTHENTICATION(0x18),
    
    // 重新认证 (0x19 for AUTH)
    RE_AUTHENTICATE(0x19),
    
    // 未指定错误 (0x80)
    UNSPECIFIED_ERROR(0x80),
    
    // 格式错误 (0x81)
    MALFORMED_PACKET(0x81),
    
    // 协议错误 (0x82)
    PROTOCOL_ERROR(0x82),
    
    // 实现特定错误 (0x83)
    IMPLEMENTATION_SPECIFIC_ERROR(0x83),
    
    // 不支持的协议版本 (0x84)
    UNSUPPORTED_PROTOCOL_VERSION(0x84),
    
    // 客户端标识符无效 (0x85)
    CLIENT_IDENTIFIER_NOT_VALID(0x85),
    
    // 用户名或密码错误 (0x86)
    BAD_USER_NAME_OR_PASSWORD(0x86),
    
    // 未授权 (0x87)
    NOT_AUTHORIZED(0x87),
    
    // 服务器不可用 (0x88)
    SERVER_UNAVAILABLE(0x88),
    
    // 服务器繁忙 (0x89)
    SERVER_BUSY(0x89),
    
    // 禁止 (0x8A)
    BANNED(0x8A),
    
    // 服务器正在关闭 (0x8B)
    SERVER_SHUTTING_DOWN(0x8B),
    
    // 错误认证方法 (0x8C)
    BAD_AUTHENTICATION_METHOD(0x8C),
    
    // 保持连接超时 (0x8D)
    KEEP_ALIVE_TIMEOUT(0x8D),
    
    // 会话被占用 (0x8E)
    SESSION_TAKEN_OVER(0x8E),
    
    // 主题过滤器无效 (0x8F)
    TOPIC_FILTER_INVALID(0x8F),
    
    // 主题名无效 (0x90)
    TOPIC_NAME_INVALID(0x90),
    
    // 包标识符已在使用 (0x91)
    PACKET_IDENTIFIER_IN_USE(0x91),
    
    // 包标识符未找到 (0x92)
    PACKET_IDENTIFIER_NOT_FOUND(0x92),
    
    // 接收最大值 (0x93)
    RECEIVE_MAXIMUM_EXCEEDED(0x93),
    
    // 主题别名无效 (0x94)
    TOPIC_ALIAS_INVALID(0x94),
    
    // 包过大 (0x95)
    PACKET_TOO_LARGE(0x95),
    
    // 消息速率过高 (0x96)
    MESSAGE_RATE_TOO_HIGH(0x96),
    
    // 配额超出 (0x97)
    QUOTA_EXCEEDED(0x97),
    
    // 管理操作 (0x98)
    ADMINISTRATIVE_ACTION(0x98),
    
    // 载荷格式无效 (0x99)
    PAYLOAD_FORMAT_INVALID(0x99),
    
    // 保留不支持 (0x9A)
    RETAIN_NOT_SUPPORTED(0x9A),
    
    // QoS 不支持 (0x9B)
    QOS_NOT_SUPPORTED(0x9B),
    
    // 使用另一个服务器 (0x9C)
    USE_ANOTHER_SERVER(0x9C),
    
    // 服务器已移动 (0x9D)
    SERVER_MOVED(0x9D),
    
    // 共享订阅不支持 (0x9E)
    SHARED_SUBSCRIPTION_NOT_SUPPORTED(0x9E),
    
    // 连接速率超出 (0x9F)
    CONNECTION_RATE_EXCEEDED(0x9F),
    
    // 最大连接时间 (0xA0)
    MAXIMUM_CONNECT_TIME(0xA0),
    
    // 订阅标识符不支持 (0xA1)
    SUBSCRIPTION_IDENTIFIER_NOT_SUPPORTED(0xA1),
    
    // 通配符订阅不支持 (0xA2)
    WILDCARD_SUBSCRIPTION_NOT_SUPPORTED(0xA2);
    
    private final int value;
    
    Mqtt5ReasonCode(int value) {
        this.value = value;
    }
    
    public int getValue() {
        return value;
    }
    
    @Nullable
    public static Mqtt5ReasonCode fromValue(int value) {
        for (Mqtt5ReasonCode code : values()) {
            if (code.value == value) {
                return code;
            }
        }
        return null;
    }

    /** CONNACK / PUBACK 等：0x00 表示成功 */
    public static Mqtt5ReasonCode fromConnAckValue(int value) {
        if (value == SUCCESS.value) {
            return SUCCESS;
        }
        Mqtt5ReasonCode code = fromValue(value);
        return code != null ? code : UNSPECIFIED_ERROR;
    }

    /** DISCONNECT：0x00 表示正常断开 */
    public static Mqtt5ReasonCode fromDisconnectValue(int value) {
        if (value == NORMAL_DISCONNECTION.value) {
            return NORMAL_DISCONNECTION;
        }
        Mqtt5ReasonCode code = fromValue(value);
        return code != null ? code : NORMAL_DISCONNECTION;
    }

    /** PUBACK / PUBREC / PUBREL / PUBCOMP 等：0x00 表示成功 */
    public static Mqtt5ReasonCode fromPubAckValue(int value) {
        if (value == SUCCESS.value) {
            return SUCCESS;
        }
        Mqtt5ReasonCode code = fromValue(value);
        return code != null ? code : SUCCESS;
    }

    /** SUBACK / UNSUBACK 单条 reason：按 QoS 授予语义解析 0x00–0x02 */
    public static Mqtt5ReasonCode fromSubAckValue(int value) {
        return switch (value) {
            case 0x00 -> GRANTED_QOS_0;
            case 0x01 -> GRANTED_QOS_1;
            case 0x02 -> GRANTED_QOS_2;
            default -> {
                Mqtt5ReasonCode code = fromValue(value);
                yield code != null ? code : UNSPECIFIED_ERROR;
            }
        };
    }

    /** AUTH：0x00 继续认证，0x18 继续认证，0x19 重新认证 */
    public static Mqtt5ReasonCode fromAuthValue(int value) {
        if (value == CONTINUE_AUTHENTICATION.value) {
            return CONTINUE_AUTHENTICATION;
        }
        if (value == RE_AUTHENTICATE.value) {
            return RE_AUTHENTICATE;
        }
        Mqtt5ReasonCode code = fromValue(value);
        return code != null ? code : CONTINUE_AUTHENTICATION;
    }

    /** UNSUBACK：0x00 成功，0x11 无订阅 */
    public static Mqtt5ReasonCode fromUnsubAckValue(int value) {
        if (value == SUCCESS.value) {
            return SUCCESS;
        }
        if (value == NO_SUBSCRIPTION_EXISTED.value) {
            return NO_SUBSCRIPTION_EXISTED;
        }
        Mqtt5ReasonCode code = fromValue(value);
        return code != null ? code : SUCCESS;
    }
    
    /**
     * 检查是否为成功码
     */
    public boolean isSuccess() {
        return value < 0x80;
    }
    
    /**
     * 检查是否为错误码
     */
    public boolean isError() {
        return value >= 0x80;
    }
}
