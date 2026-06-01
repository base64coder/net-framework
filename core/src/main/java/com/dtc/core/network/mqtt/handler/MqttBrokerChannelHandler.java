package com.dtc.core.network.mqtt.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.MqttConnectionManager;
import com.dtc.core.network.mqtt.codec.MqttDecoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingResp;
import com.dtc.core.network.mqtt.session.MqttConnectionState;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * MQTT Broker 热路径 Handler：CONNECT/PING/SUB/UNSUB/PUBLISH/QoS 控制在 EventLoop 同步完成（P0–P2）。
 * PUBLISH 在 Broker 路由后仍 fire 至下游 Disruptor 以触发 {@code @MqttHandler}。
 */
@Singleton
@ChannelHandler.Sharable
public class MqttBrokerChannelHandler extends SimpleChannelInboundHandler<ByteBuf> {

    private static final Logger log = LoggerFactory.getLogger(MqttBrokerChannelHandler.class);

    private final MqttConnectHandler connectHandler;
    private final MqttBrokerEngine brokerEngine;
    private final MqttConnectionManager connectionManager;
    private final MqttSubscriptionManager subscriptionManager;

    @Inject
    public MqttBrokerChannelHandler(@NotNull MqttConnectHandler connectHandler,
            @NotNull MqttBrokerEngine brokerEngine,
            @NotNull MqttConnectionManager connectionManager,
            @NotNull MqttSubscriptionManager subscriptionManager) {
        this.connectHandler = connectHandler;
        this.brokerEngine = brokerEngine;
        this.connectionManager = connectionManager;
        this.subscriptionManager = subscriptionManager;
    }

    @Override
    protected void channelRead0(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf frame) {
        if (frame.readableBytes() < 1) {
            return;
        }

        int messageType = (frame.getByte(frame.readerIndex()) >> 4) & 0x0F;
        if (messageType == MqttMessageType.CONNECT.getType()) {
            handleConnect(ctx, frame);
            return;
        }
        if (messageType == MqttMessageType.PINGREQ.getType()) {
            handlePingReq(ctx);
            return;
        }
        if (messageType == MqttMessageType.SUBSCRIBE.getType()
                || messageType == MqttMessageType.UNSUBSCRIBE.getType()) {
            brokerEngine.handle(ctx, frame);
            return;
        }
        if (messageType == MqttMessageType.PUBLISH.getType()) {
            brokerEngine.routePublish(ctx, frame);
            ctx.fireChannelRead(frame.retain());
            return;
        }
        if (messageType == MqttMessageType.PUBACK.getType()
                || messageType == MqttMessageType.PUBREC.getType()
                || messageType == MqttMessageType.PUBREL.getType()
                || messageType == MqttMessageType.PUBCOMP.getType()) {
            brokerEngine.handle(ctx, frame);
            return;
        }

        ctx.fireChannelRead(frame.retain());
    }

    @Override
    public void channelInactive(@NotNull ChannelHandlerContext ctx) {
        String clientId = MqttConnectionState.clientId(ctx);
        if (clientId != null) {
            subscriptionManager.unsubscribeAll(clientId);
            connectionManager.removeConnection(clientId);
            MqttConnectionState.clear(ctx.channel());
            log.debug("Cleaned up MQTT session for {}", clientId);
        }
        ctx.fireChannelInactive();
    }

    private void handleConnect(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf frame) {
        MqttMessage decoded = MqttDecoder.decode(frame.retain());
        if (decoded instanceof Mqtt3Connect connect) {
            Mqtt3ConnAck connAck = connectHandler.handleConnect(ctx, connect);
            ctx.writeAndFlush(Unpooled.wrappedBuffer(connAck.encode()));
            log.debug("CONNACK sent to {}", ctx.channel().remoteAddress());
            return;
        }

        log.warn("Unsupported or invalid CONNECT from {}, closing", ctx.channel().remoteAddress());
        Mqtt3ConnAck refused = new Mqtt3ConnAck(
                MqttProtocolVersion.MQTT_3_1_1,
                false,
                MqttConnAckReturnCode.REFUSED_UNACCEPTABLE_PROTOCOL_VERSION);
        ctx.writeAndFlush(Unpooled.wrappedBuffer(refused.encode())).addListener(f -> ctx.close());
    }

    private void handlePingReq(@NotNull ChannelHandlerContext ctx) {
        Mqtt3PingResp pingResp = new Mqtt3PingResp();
        ctx.writeAndFlush(Unpooled.wrappedBuffer(pingResp.encode()));
        log.trace("PINGRESP sent to {}", ctx.channel().remoteAddress());
    }

    @Override
    public void exceptionCaught(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause) {
        log.warn("MQTT broker handler error from {}: {}", ctx.channel().remoteAddress(), cause.getMessage());
        ctx.close();
    }
}
