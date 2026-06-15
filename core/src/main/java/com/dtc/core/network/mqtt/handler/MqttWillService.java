package com.dtc.core.network.mqtt.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.connect.MqttWillPublish;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Will/LWT 发布（P3）。
 */
@Singleton
public class MqttWillService {

    private static final Logger log = LoggerFactory.getLogger(MqttWillService.class);

    private final MqttMessageProcessor messageProcessor;

    @Inject
    public MqttWillService(@NotNull MqttMessageProcessor messageProcessor) {
        this.messageProcessor = messageProcessor;
    }

    public void publishWill(@NotNull MqttWillPublish will, @Nullable String excludeClientId) {
        log.info("Publishing Will to topic {} for disconnected client {}", will.getTopic(), excludeClientId);
        Mqtt3Publish publish = new Mqtt3Publish(
                will.getTopic(),
                will.getPayload(),
                will.getQos(),
                will.isRetain(),
                false,
                will.getQos().getValue() > 0 ? 1 : 0);
        messageProcessor.publishBrokerMessage(publish, excludeClientId);
    }
}
