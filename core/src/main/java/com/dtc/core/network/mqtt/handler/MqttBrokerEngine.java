package com.dtc.core.network.mqtt.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.MqttMessage;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * MQTT Broker 同步引擎：SUBSCRIBE/SUBACK、UNSUBSCRIBE/UNSUBACK、PUBLISH QoS0 路由（P1）。
 */
@Singleton
public class MqttBrokerEngine {

    private static final Logger log = LoggerFactory.getLogger(MqttBrokerEngine.class);

    private final MqttMessageProcessor messageProcessor;

    @Inject
    public MqttBrokerEngine(@NotNull MqttMessageProcessor messageProcessor) {
        this.messageProcessor = messageProcessor;
    }

    /**
     * 在 EventLoop 上处理 Broker 报文并写出响应（若有）。
     */
    public void handle(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf frame) {
        MqttMessage response = messageProcessor.processMessage(ctx, frame.retain());
        if (response != null) {
            ctx.writeAndFlush(Unpooled.wrappedBuffer(response.encode()));
            log.trace("Broker response {} sent to {}", response.getMessageType(), ctx.channel().remoteAddress());
        }
    }

    /**
     * 仅路由 PUBLISH（QoS0 转发），不返回给发布者的 ACK。
     */
    public void routePublish(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf frame) {
        messageProcessor.processMessage(ctx, frame.retain());
    }
}
