package com.dtc.core.messaging.fixture.mqtt;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.MqttHandler;

import io.netty.channel.ChannelHandlerContext;

@MessageHandler(protocol = "MQTT")
public class GatewayMqttHandler {

    @MqttHandler(messageType = "PUBLISH", topic = "game/cmd")
    public String gameCommand(ChannelHandlerContext ctx, String topic, String payload) {
        return "ack:" + payload;
    }

    @MqttHandler(messageType = "PUBLISH", topic = "game/heartbeat")
    public String heartbeat(ChannelHandlerContext ctx, String topic, String payload) {
        return "ok";
    }
}
