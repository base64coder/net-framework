package com.dtc.samples.handler;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.MqttHandler;
import io.netty.channel.ChannelHandlerContext;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * MQTT IoT 遥测消息示例处理器（自生产 {@code mqtt-extension} 剥离至独立演示模块）
 */
@MessageHandler(protocol = "MQTT", value = "sampleMqttHandler")
public class SampleMqttHandler {

    private final List<String> receivedTelemetry = new CopyOnWriteArrayList<>();

    @MqttHandler(messageType = "PUBLISH", topic = "game/telemetry", priority = 1)
    public String onTelemetryPublish(ChannelHandlerContext ctx, String topic, String payload) {
        String record = topic + "=" + payload;
        receivedTelemetry.add(record);
        return "ACK:" + record;
    }

    public List<String> getReceivedTelemetry() {
        return List.copyOf(receivedTelemetry);
    }
}
