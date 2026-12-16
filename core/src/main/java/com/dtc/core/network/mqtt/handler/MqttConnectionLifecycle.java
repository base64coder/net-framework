package com.dtc.core.network.mqtt.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.MqttConnectionManager;
import com.dtc.core.network.mqtt.inflight.MqttInflightTracker;
import com.dtc.core.network.mqtt.session.MqttConnectionState;
import com.dtc.core.network.mqtt.session.MqttSessionManager;
import com.dtc.core.network.mqtt.session.MqttSessionStore;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;

import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 连接断开/持久会话/Will 统一收尾（P3）。
 */
@Singleton
public class MqttConnectionLifecycle {

    private static final Logger log = LoggerFactory.getLogger(MqttConnectionLifecycle.class);

    private final MqttConnectionManager connectionManager;
    private final MqttSubscriptionManager subscriptionManager;
    private final MqttSessionManager sessionManager;
    private final MqttSessionStore sessionStore;
    private final MqttInflightTracker inflightTracker;
    private final MqttWillService willService;
    private final MqttKeepAliveMonitor keepAliveMonitor;

    @Inject
    public MqttConnectionLifecycle(
            @NotNull MqttConnectionManager connectionManager,
            @NotNull MqttSubscriptionManager subscriptionManager,
            @NotNull MqttSessionManager sessionManager,
            @NotNull MqttSessionStore sessionStore,
            @NotNull MqttInflightTracker inflightTracker,
            @NotNull MqttWillService willService,
            @NotNull MqttKeepAliveMonitor keepAliveMonitor) {
        this.connectionManager = connectionManager;
        this.subscriptionManager = subscriptionManager;
        this.sessionManager = sessionManager;
        this.sessionStore = sessionStore;
        this.inflightTracker = inflightTracker;
        this.willService = willService;
        this.keepAliveMonitor = keepAliveMonitor;
    }

    public void onGracefulDisconnect(@NotNull ChannelHandlerContext ctx) {
        MqttConnectionState state = MqttConnectionState.get(ctx);
        if (state != null) {
            state.markGracefulDisconnect();
        }
        closeConnection(ctx);
    }

    public void onChannelInactive(@NotNull ChannelHandlerContext ctx) {
        MqttConnectionState state = MqttConnectionState.get(ctx);
        if (state == null) {
            return;
        }
        String clientId = state.getClientId();
        if (!state.isGracefulDisconnect() && state.getWill() != null) {
            willService.publishWill(state.getWill(), clientId);
        }
        if (state.isCleanSession()) {
            sessionStore.remove(clientId);
            sessionManager.removeSession(clientId);
        } else {
            sessionStore.save(clientId, subscriptionManager.getClientSubscriptions(clientId), state.getWill());
            log.debug("Persisted session for client {}", clientId);
        }
        subscriptionManager.unsubscribeAll(clientId);
        inflightTracker.removeClient(clientId);
        keepAliveMonitor.disarm(ctx);
        connectionManager.removeConnection(clientId);
        MqttConnectionState.clear(ctx.channel());
        log.debug("Cleaned up MQTT session for {}", clientId);
    }

    private void closeConnection(@NotNull ChannelHandlerContext ctx) {
        onChannelInactive(ctx);
    }
}
