package com.dtc.core.network.mqtt.inflight;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import com.dtc.api.annotations.NotNull;

import jakarta.inject.Singleton;

/**
 * 出站 PUBLISH（Broker → 订阅者）的 QoS1/2 inflight 追踪。
 */
@Singleton
public class MqttInflightTracker {

    private enum Phase {
        AWAIT_PUBACK,
        AWAIT_PUBREC,
        AWAIT_PUBCOMP
    }

    private record Key(@NotNull String clientId, int packetId) {
    }

    private final ConcurrentMap<Key, Phase> inflight = new ConcurrentHashMap<>();

    public void trackOutboundQoS1(@NotNull String clientId, int packetId) {
        inflight.put(new Key(clientId, packetId), Phase.AWAIT_PUBACK);
    }

    public void trackOutboundQoS2(@NotNull String clientId, int packetId) {
        inflight.put(new Key(clientId, packetId), Phase.AWAIT_PUBREC);
    }

    public boolean completePubAck(@NotNull String clientId, int packetId) {
        return inflight.remove(new Key(clientId, packetId), Phase.AWAIT_PUBACK);
    }

    /**
     * 订阅者 PUBREC 后进入等待 PUBCOMP 阶段。
     */
    public void advanceToPubComp(@NotNull String clientId, int packetId) {
        Key key = new Key(clientId, packetId);
        if (inflight.get(key) == Phase.AWAIT_PUBREC) {
            inflight.put(key, Phase.AWAIT_PUBCOMP);
        }
    }

    public boolean completePubComp(@NotNull String clientId, int packetId) {
        return inflight.remove(new Key(clientId, packetId), Phase.AWAIT_PUBCOMP);
    }

    public void removeClient(@NotNull String clientId) {
        inflight.keySet().removeIf(key -> key.clientId().equals(clientId));
    }
}
