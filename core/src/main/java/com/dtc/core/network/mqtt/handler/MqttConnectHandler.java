package com.dtc.core.network.mqtt.handler;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.MqttConnectionManager;
import com.dtc.core.network.mqtt.auth.MqttAuthResult;
import com.dtc.core.network.mqtt.auth.MqttAuthenticator;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.session.MqttConnectionState;
import com.dtc.core.network.mqtt.session.MqttSession;
import com.dtc.core.network.mqtt.session.MqttSessionManager;
import com.dtc.core.network.mqtt.session.MqttSessionStore;
import com.dtc.core.network.mqtt.session.MqttStoredSession;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;

import io.netty.channel.ChannelHandlerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * MQTT CONNECT 消息处理器
 */
@Singleton
public class MqttConnectHandler {

    private static final Logger log = LoggerFactory.getLogger(MqttConnectHandler.class);

    private final MqttConnectionManager connectionManager;
    private final MqttSessionManager sessionManager;
    private final MqttSessionStore sessionStore;
    private final MqttSubscriptionManager subscriptionManager;
    private final MqttAuthenticator authenticator;
    private final MqttKeepAliveMonitor keepAliveMonitor;

    @Inject
    public MqttConnectHandler(
            @NotNull MqttConnectionManager connectionManager,
            @NotNull MqttSessionManager sessionManager,
            @NotNull MqttSessionStore sessionStore,
            @NotNull MqttSubscriptionManager subscriptionManager,
            @NotNull MqttAuthenticator authenticator,
            @NotNull MqttKeepAliveMonitor keepAliveMonitor) {
        this.connectionManager = connectionManager;
        this.sessionManager = sessionManager;
        this.sessionStore = sessionStore;
        this.subscriptionManager = subscriptionManager;
        this.authenticator = authenticator;
        this.keepAliveMonitor = keepAliveMonitor;
    }

    @NotNull
    public Mqtt3ConnAck handleConnect(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt3Connect connect) {
        String clientId = connect.getClientIdentifier();
        MqttProtocolVersion protocolVersion = connect.getProtocolVersion();

        log.info("Processing CONNECT from client: {} (protocol: {})",
                clientId, protocolVersion.getVersionString());

        if (!isProtocolVersionSupported(protocolVersion)) {
            log.warn("Unsupported protocol version: {} from client: {}",
                    protocolVersion.getVersionString(), clientId);
            return new Mqtt3ConnAck(protocolVersion, false,
                    MqttConnAckReturnCode.REFUSED_UNACCEPTABLE_PROTOCOL_VERSION);
        }

        if (!isValidClientId(clientId, connect.isCleanSession())) {
            log.warn("Invalid client ID: {} from client: {}", clientId, ctx.channel().remoteAddress());
            return new Mqtt3ConnAck(protocolVersion, false,
                    MqttConnAckReturnCode.REFUSED_IDENTIFIER_REJECTED);
        }

        MqttAuthResult authResult = authenticator.authenticate(connect);
        if (!authResult.accepted()) {
            log.warn("Authentication failed for client: {}", clientId);
            return new Mqtt3ConnAck(protocolVersion, false, authResult.failureCode());
        }

        if (connectionManager.isConnected(clientId)) {
            if (connect.isCleanSession()) {
                log.info("Disconnecting existing connection for client: {} (clean session)", clientId);
                ChannelHandlerContext oldCtx = connectionManager.getConnection(clientId);
                if (oldCtx != null) {
                    oldCtx.close();
                }
                connectionManager.removeConnection(clientId);
            } else {
                log.warn("Client {} already connected and clean session is false", clientId);
                return new Mqtt3ConnAck(protocolVersion, false,
                        MqttConnAckReturnCode.REFUSED_SERVER_UNAVAILABLE);
            }
        }

        boolean sessionPresent = false;
        if (!connect.isCleanSession() && sessionStore.hasSession(clientId)) {
            sessionPresent = true;
            MqttStoredSession stored = sessionStore.get(clientId);
            if (stored != null) {
                subscriptionManager.restoreClientSubscriptions(clientId, stored.subscriptions());
            }
        } else if (!connect.isCleanSession() && sessionManager.getSession(clientId) != null) {
            sessionPresent = true;
        }

        sessionManager.createOrRestoreSession(clientId, connect.isCleanSession(), connect.getKeepAlive());
        connectionManager.addConnection(clientId, ctx);
        MqttConnectionState.bind(
                ctx.channel(),
                clientId,
                connect.getKeepAlive(),
                connect.isCleanSession(),
                connect.getWillPublish());
        keepAliveMonitor.arm(ctx, connect.getKeepAlive());

        log.info("Client {} connected successfully (session present: {})", clientId, sessionPresent);
        return new Mqtt3ConnAck(protocolVersion, sessionPresent, MqttConnAckReturnCode.ACCEPTED);
    }

    private boolean isProtocolVersionSupported(@NotNull MqttProtocolVersion version) {
        return version == MqttProtocolVersion.MQTT_3_1
                || version == MqttProtocolVersion.MQTT_3_1_1
                || version == MqttProtocolVersion.MQTT_5_0;
    }

    private boolean isValidClientId(@NotNull String clientId, boolean cleanSession) {
        if (clientId.isEmpty()) {
            return cleanSession;
        }
        if (clientId.length() > 23) {
            return false;
        }
        for (char c : clientId.toCharArray()) {
            if (c < 0x20 || c == 0x7F) {
                return false;
            }
        }
        return true;
    }
}
