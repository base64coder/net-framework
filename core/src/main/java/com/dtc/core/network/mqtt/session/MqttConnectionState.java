package com.dtc.core.network.mqtt.session;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.message.connect.MqttWillPublish;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.util.AttributeKey;
import io.netty.util.concurrent.ScheduledFuture;

/**
 * Channel 绑定的 MQTT 连接态（P1/P3）。
 */
public final class MqttConnectionState {

    public static final AttributeKey<MqttConnectionState> KEY =
            AttributeKey.valueOf("mqttConnectionState");

    private final @NotNull String clientId;
    private final int keepAliveSeconds;
    private final boolean cleanSession;
    @Nullable
    private final MqttWillPublish will;
    private volatile boolean gracefulDisconnect;
    private volatile long lastActivityNanos = System.nanoTime();
    @Nullable
    private volatile ScheduledFuture<?> keepAliveTask;

    public MqttConnectionState(
            @NotNull String clientId,
            int keepAliveSeconds,
            boolean cleanSession,
            @Nullable MqttWillPublish will) {
        this.clientId = clientId;
        this.keepAliveSeconds = keepAliveSeconds;
        this.cleanSession = cleanSession;
        this.will = will;
    }

    @NotNull
    public String getClientId() {
        return clientId;
    }

    public int getKeepAliveSeconds() {
        return keepAliveSeconds;
    }

    public boolean isCleanSession() {
        return cleanSession;
    }

    @Nullable
    public MqttWillPublish getWill() {
        return will;
    }

    public boolean isGracefulDisconnect() {
        return gracefulDisconnect;
    }

    public void markGracefulDisconnect() {
        gracefulDisconnect = true;
    }

    public void touchActivity() {
        lastActivityNanos = System.nanoTime();
    }

    public long getLastActivityNanos() {
        return lastActivityNanos;
    }

    @Nullable
    public ScheduledFuture<?> getKeepAliveTask() {
        return keepAliveTask;
    }

    public void setKeepAliveTask(@Nullable ScheduledFuture<?> keepAliveTask) {
        this.keepAliveTask = keepAliveTask;
    }

    public static void bind(
            @NotNull Channel channel,
            @NotNull String clientId,
            int keepAliveSeconds,
            boolean cleanSession,
            @Nullable MqttWillPublish will) {
        channel.attr(KEY).set(new MqttConnectionState(clientId, keepAliveSeconds, cleanSession, will));
    }

    public static void clear(@NotNull Channel channel) {
        MqttConnectionState state = channel.attr(KEY).getAndSet(null);
        if (state != null) {
            cancelKeepAliveTask(state);
        }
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

    public static void cancelKeepAliveTask(@NotNull MqttConnectionState state) {
        ScheduledFuture<?> task = state.getKeepAliveTask();
        if (task != null) {
            task.cancel(false);
            state.setKeepAliveTask(null);
        }
    }
}
