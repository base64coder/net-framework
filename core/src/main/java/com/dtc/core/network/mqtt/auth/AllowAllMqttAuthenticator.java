package com.dtc.core.network.mqtt.auth;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;

import jakarta.inject.Singleton;

/**
 * 默认放行所有 CONNECT（开发/联机）。
 */
@Singleton
public class AllowAllMqttAuthenticator extends AbstractMqttAuthenticator {

    @Override
    @NotNull
    protected MqttAuthResult doAuthenticate(@NotNull Mqtt3Connect connect) {
        return MqttAuthResult.ok();
    }
}
