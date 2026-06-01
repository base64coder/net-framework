package com.dtc.core.network.mqtt.session;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.util.AttributeKey;

/**
 * 已连接 MQTT 客户端在 Channel 上的会话快照（P1）。
 */
public final class MqttConnectionState {

    public static final AttributeKey<MqttConnectionState> KEY =
            AttributeKey.valueOf("mqttConnectionState");

    private final @NotNull String clientId;

    public MqttConnectionState(@NotNull String clientId) {
        this.clientId = clientId;
    }

    @NotNull
    public String getClientId() {
        return clientId;
    }

    public static void bind(@NotNull Channel channel, @NotNull String clientId) {
        channel.attr(KEY).set(new MqttConnectionState(clientId));
    }

    public static void clear(@NotNull Channel channel) {
        channel.attr(KEY).set(null);
    }

    @Nullable
    public static MqttConnectionState get(@NotNull ChannelHandlerContext ctx) {
        return ctx.channel().attr(KEY).get();
    }

    @Nullable
    public static String clientId(@NotNull ChannelHandlerContext ctx) {
        MqttConnectionState state = get(ctx);
        return state != null ? state.getClientId() : null;
    }
}
