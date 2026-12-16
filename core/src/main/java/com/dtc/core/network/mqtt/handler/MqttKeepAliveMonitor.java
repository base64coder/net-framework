package com.dtc.core.network.mqtt.handler;

import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.session.MqttConnectionState;

import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Singleton;

/**
 * 1.5×Keep Alive 超时检测（MQTT v3.1.1 §3.1.2.10）。
 */
@Singleton
public class MqttKeepAliveMonitor {

    private static final Logger log = LoggerFactory.getLogger(MqttKeepAliveMonitor.class);

    public void arm(@NotNull ChannelHandlerContext ctx, int keepAliveSeconds) {
        if (keepAliveSeconds <= 0) {
            return;
        }
        MqttConnectionState state = MqttConnectionState.get(ctx);
        if (state == null) {
            return;
        }
        MqttConnectionState.cancelKeepAliveTask(state);
        long timeoutMs = Math.max(500L, (long) (keepAliveSeconds * 1500L));
        state.touchActivity();
        ScheduledFutureHolder holder = new ScheduledFutureHolder();
        holder.future = ctx.executor().scheduleAtFixedRate(
                () -> check(ctx, timeoutMs, holder),
                timeoutMs,
                timeoutMs,
                TimeUnit.MILLISECONDS);
        state.setKeepAliveTask(holder.future);
    }

    public void disarm(@NotNull ChannelHandlerContext ctx) {
        MqttConnectionState state = MqttConnectionState.get(ctx);
        if (state != null) {
            MqttConnectionState.cancelKeepAliveTask(state);
        }
    }

    public void touch(@NotNull ChannelHandlerContext ctx) {
        MqttConnectionState state = MqttConnectionState.get(ctx);
        if (state != null) {
            state.touchActivity();
        }
    }

    private void check(
            @NotNull ChannelHandlerContext ctx,
            long timeoutMs,
            @NotNull ScheduledFutureHolder holder) {
        if (!ctx.channel().isActive()) {
            holder.cancel();
            return;
        }
        MqttConnectionState state = MqttConnectionState.get(ctx);
        if (state == null) {
            holder.cancel();
            return;
        }
        long idleMs = (System.nanoTime() - state.getLastActivityNanos()) / 1_000_000L;
        if (idleMs >= timeoutMs) {
            log.info("Keep Alive timeout for client {} (idle {}ms, limit {}ms)",
                    state.getClientId(), idleMs, timeoutMs);
            holder.cancel();
            ctx.close();
        }
    }

    private static final class ScheduledFutureHolder {
        private io.netty.util.concurrent.ScheduledFuture<?> future;

        private void cancel() {
            if (future != null) {
                future.cancel(false);
                future = null;
            }
        }
    }
}
