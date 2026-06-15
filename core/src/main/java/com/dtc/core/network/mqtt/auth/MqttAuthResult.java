package com.dtc.core.network.mqtt.auth;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;

/**
 * CONNECT 认证结果。
 */
public record MqttAuthResult(
        boolean accepted,
        @NotNull MqttConnAckReturnCode failureCode) {

    @NotNull
    public static MqttAuthResult ok() {
        return new MqttAuthResult(true, MqttConnAckReturnCode.ACCEPTED);
    }

    @NotNull
    public static MqttAuthResult badCredentials() {
        return new MqttAuthResult(false, MqttConnAckReturnCode.REFUSED_BAD_USERNAME_OR_PASSWORD);
    }
}
