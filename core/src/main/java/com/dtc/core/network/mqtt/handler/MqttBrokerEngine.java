package com.dtc.core.network.mqtt.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.codec.MqttDecoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe;
import com.dtc.core.network.mqtt.message.suback.Mqtt3SubAck;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * MQTT Broker 同步引擎：SUB/UNSUB、PUBLISH 路由与 QoS 控制报文（P1/P2）。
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
        int readerIndex = frame.readerIndex();
        MqttMessage decoded = MqttDecoder.decode(frame);
        frame.readerIndex(readerIndex);
        MqttMessage response = messageProcessor.processMessage(ctx, frame);
        if (response != null) {
            ctx.writeAndFlush(Unpooled.wrappedBuffer(response.encode()));
            if (decoded instanceof Mqtt3Subscribe subscribe && response instanceof Mqtt3SubAck subAck) {
                messageProcessor.deliverRetainedAfterSubAck(ctx, subscribe, subAck.getGrantedQosLevels());
            }
            log.trace("Broker response {} sent to {}", response.getMessageType(), ctx.channel().remoteAddress());
        }
    }

    /**
     * 路由 PUBLISH 并回写发布者 QoS 确认（PUBACK/PUBREC）。
     */
    public void routePublish(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf frame) {
        int readerIndex = frame.readerIndex();
        MqttMessage response = messageProcessor.processMessage(ctx, frame);
        frame.readerIndex(readerIndex);
        if (response != null) {
            ctx.writeAndFlush(Unpooled.wrappedBuffer(response.encode()));
        }
    }
}
