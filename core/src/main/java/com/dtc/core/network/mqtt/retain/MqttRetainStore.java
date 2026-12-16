package com.dtc.core.network.mqtt.retain;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.subscription.TopicMatcher;

import jakarta.inject.Singleton;

/**
 * MQTT Retain 消息存储（内存实现，P2）。
 */
@Singleton
public class MqttRetainStore {

    private final ConcurrentMap<String, MqttRetainedMessage> byTopic = new ConcurrentHashMap<>();

    /**
     * 按 PUBLISH Retain 标志更新存储；空 payload + retain 删除该 topic 的 retain。
     */
    public void store(@NotNull Mqtt3Publish publish) {
        if (!publish.isRetain()) {
            return;
        }
        String topic = publish.getTopic();
        if (publish.getPayload().length == 0) {
            byTopic.remove(topic);
            return;
        }
        byTopic.put(topic, new MqttRetainedMessage(
                topic,
                publish.getPayload().clone(),
                publish.getQos()));
    }

    @NotNull
    public List<MqttRetainedMessage> findMatching(@NotNull String topicFilter) {
        List<MqttRetainedMessage> matches = new ArrayList<>();
        for (MqttRetainedMessage message : byTopic.values()) {
            if (TopicMatcher.matches(topicFilter, message.topic())) {
                matches.add(message);
            }
        }
        return matches;
    }
}
