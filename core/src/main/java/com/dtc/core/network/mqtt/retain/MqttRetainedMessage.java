package com.dtc.core.network.mqtt.retain;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.MqttQoS;

/**
 * Broker 侧 Retain 存储条目。
 */
public record MqttRetainedMessage(
        @NotNull String topic,
        @NotNull byte[] payload,
        @NotNull MqttQoS qos) {
}
