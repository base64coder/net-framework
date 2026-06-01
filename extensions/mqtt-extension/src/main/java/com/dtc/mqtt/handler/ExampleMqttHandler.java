package com.dtc.mqtt.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.MqttHandler;

import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Singleton;

@MessageHandler(protocol = "MQTT")
@Singleton
public class ExampleMqttHandler {

    private static final Logger log = LoggerFactory.getLogger(ExampleMqttHandler.class);

    @MqttHandler(messageType = "PUBLISH", topic = "game/cmd")
    public String handleGameCommand(ChannelHandlerContext ctx, String topic, String payload) {
        log.info("MQTT PUBLISH topic={} payload={}", topic, payload);
        return "ack:" + payload;
    }

    @MqttHandler(messageType = "PUBLISH", topic = "game/heartbeat")
    public String handleHeartbeat(ChannelHandlerContext ctx, String topic, String payload) {
        return "ok";
    }
}
