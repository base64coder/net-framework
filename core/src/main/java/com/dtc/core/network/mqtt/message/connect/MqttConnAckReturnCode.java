package com.dtc.core.network.mqtt.message.connack;

import com.dtc.api.annotations.NotNull;

/**
 * MQTT 3.1/3.1.1 CONNACK 返回码
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public enum MqttConnAckReturnCode {
    
    /** 连接已接受 */
    ACCEPTED(0),
    
    /** 连接被拒绝：不支持的协议版本 */
    REFUSED_UNACCEPTABLE_PROTOCOL_VERSION(1),
    
    /** 连接被拒绝：客户端标识符被拒绝 */
    REFUSED_IDENTIFIER_REJECTED(2),
    
    /** 连接被拒绝：服务器不可用 */
    REFUSED_SERVER_UNAVAILABLE(3),
    
    /** 连接被拒绝：用户名或密码错误 */
    REFUSED_BAD_USERNAME_OR_PASSWORD(4),
    
    /** 连接被拒绝：未授权 */
    REFUSED_NOT_AUTHORIZED(5);
    
    private static final MqttConnAckReturnCode[] VALUES = values();
    
    private final int code;
    
    MqttConnAckReturnCode(int code) {
        this.code = code;
    }
    
    /**
     * 根据代码值获取返回码
     * 
     * @param code 返回码值 (0-5)
     * @return 返回码枚举
     * @throws IllegalArgumentException 如果代码值无效
     */
    @NotNull
    public static MqttConnAckReturnCode fromCode(int code) {
        if (code < 0 || code >= VALUES.length) {
            throw new IllegalArgumentException("Invalid CONNACK return code: " + code);
        }
        return VALUES[code];
    }
    
    /**
     * 获取返回码值
     * 
     * @return 返回码值 (0-5)
     */
    public int getCode() {
        return code;
    }
    
    /**
     * 检查连接是否成功
     */
    public boolean isSuccess() {
        return this == ACCEPTED;
    }
}
