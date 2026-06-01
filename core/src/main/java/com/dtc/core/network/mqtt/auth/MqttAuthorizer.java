package com.dtc.core.network.mqtt.auth;

import com.dtc.api.annotations.NotNull;

/**
 * MQTT 主题级 ACL 钩子（P1 预留，默认实现全部放行）。
 */
public interface MqttAuthorizer {

    boolean authorizeSubscribe(@NotNull String clientId, @NotNull String topicFilter);

    boolean authorizePublish(@NotNull String clientId, @NotNull String topicName);
}
