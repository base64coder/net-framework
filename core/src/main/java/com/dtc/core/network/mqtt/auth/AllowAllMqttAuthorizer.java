package com.dtc.core.network.mqtt.auth;

import com.dtc.api.annotations.NotNull;

import jakarta.inject.Singleton;

@Singleton
public class AllowAllMqttAuthorizer implements MqttAuthorizer {

    @Override
    public boolean authorizeSubscribe(@NotNull String clientId, @NotNull String topicFilter) {
        return true;
    }

    @Override
    public boolean authorizePublish(@NotNull String clientId, @NotNull String topicName) {
        return true;
    }
}
