package com.dtc.core.network.mqtt.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.codec.MqttDecoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingResp;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * MQTT Broker 热路径 Handler：CONNECT / PINGREQ 在 EventLoop 上同步响应（P0）。
 * 其余报文转发至下游（Disruptor / 业务 Handler）。
 */
@Singleton
@ChannelHandler.Sharable
public class MqttBrokerChannelHandler extends SimpleChannelInboundHandler<ByteBuf> {

    private static final Logger log = LoggerFactory.getLogger(MqttBrokerChannelHandler.class);

    private final MqttConnectHandler connectHandler;

    @Inject
    public MqttBrokerChannelHandler(@NotNull MqttConnectHandler connectHandler) {
        this.connectHandler = connectHandler;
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

        ctx.fireChannelRead(frame.retain());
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
