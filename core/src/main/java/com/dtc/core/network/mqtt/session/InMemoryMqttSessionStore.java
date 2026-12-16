package com.dtc.core.network.mqtt.session;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.connect.MqttWillPublish;
import com.dtc.core.network.mqtt.subscription.MqttSubscription;

import jakarta.inject.Singleton;

@Singleton
public class InMemoryMqttSessionStore implements MqttSessionStore {

    private final ConcurrentMap<String, MqttStoredSession> sessions = new ConcurrentHashMap<>();

    @Override
    public void save(
            @NotNull String clientId,
            @NotNull List<MqttSubscription> subscriptions,
            @Nullable MqttWillPublish will) {
        List<MqttSubscription> copy = new ArrayList<>(subscriptions.size());
        for (MqttSubscription subscription : subscriptions) {
            copy.add(new MqttSubscription(
                    subscription.getClientId(),
                    subscription.getTopicFilter(),
                    subscription.getRequestedQos()));
        }
        sessions.put(clientId, new MqttStoredSession(clientId, List.copyOf(copy), will));
    }

    @Override
    @Nullable
    public MqttStoredSession get(@NotNull String clientId) {
        return sessions.get(clientId);
    }

    @Override
    public boolean hasSession(@NotNull String clientId) {
        return sessions.containsKey(clientId);
    }

    @Override
    public void remove(@NotNull String clientId) {
        sessions.remove(clientId);
    }
}
