package com.dtc.core.network.mqtt.session;

import java.util.List;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.connect.MqttWillPublish;
import com.dtc.core.network.mqtt.subscription.MqttSubscription;

/**
 * Clean Session=false 时持久化的会话快照。
 */
public record MqttStoredSession(
        @NotNull String clientId,
        @NotNull List<MqttSubscription> subscriptions,
        @Nullable MqttWillPublish will) {
}
