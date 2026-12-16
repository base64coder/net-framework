package com.dtc.core.network.mqtt.session;

import java.util.List;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.connect.MqttWillPublish;
import com.dtc.core.network.mqtt.subscription.MqttSubscription;

/**
 * 持久会话存储 SPI（P3 默认内存实现）。
 */
public interface MqttSessionStore {

    void save(@NotNull String clientId, @NotNull List<MqttSubscription> subscriptions, @Nullable MqttWillPublish will);

    @Nullable
    MqttStoredSession get(@NotNull String clientId);

    boolean hasSession(@NotNull String clientId);

    void remove(@NotNull String clientId);
}
