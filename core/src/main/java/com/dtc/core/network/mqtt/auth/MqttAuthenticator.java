package com.dtc.core.network.mqtt.auth;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;

/**
 * MQTT CONNECT 认证 SPI（P3）。
 */
public interface MqttAuthenticator {

    @NotNull
    MqttAuthResult authenticate(@NotNull Mqtt3Connect connect);
}
