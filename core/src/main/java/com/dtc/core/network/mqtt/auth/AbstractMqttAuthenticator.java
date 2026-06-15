package com.dtc.core.network.mqtt.auth;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;

/**
 * 认证 SPI 模板基类。
 */
public abstract class AbstractMqttAuthenticator implements MqttAuthenticator {

    @Override
    @NotNull
    public final MqttAuthResult authenticate(@NotNull Mqtt3Connect connect) {
        return doAuthenticate(connect);
    }

    @NotNull
    protected abstract MqttAuthResult doAuthenticate(@NotNull Mqtt3Connect connect);
}
