package com.dtc.gateway.lifecycle;

import com.dtc.core.cluster.registry.ServiceInstance;
import com.dtc.core.cluster.registry.ServiceRegistry;
import com.dtc.gateway.abac.GatewayPolicySnapshotSyncer;
import com.dtc.gateway.auth.GatewaySecurityConfig;
import com.dtc.gateway.auth.OidcJwtVerifier;
import com.dtc.gateway.broadcast.ZeroCopyBroadcaster;
import com.dtc.gateway.protocol.CompressionType;
import com.dtc.gateway.protocol.GamePacket;
import com.dtc.gateway.router.OpcodeRouter;
import com.dtc.gateway.session.GameSession;
import com.dtc.gateway.session.GameSessionRegistry;
import com.dtc.gateway.session.SessionDirectory;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 网关滚动发版优雅摘流与停服管理器。
 * <ol>
 *   <li>置位摘流标志拒绝新连接，并从 {@link ServiceRegistry}（如 Nacos）摘除当前网关实例；</li>
 *   <li>通过 {@link ZeroCopyBroadcaster} 零拷贝向所有在线玩家广播重连引导通知帧；</li>
 *   <li>清理当前网关持有的 {@link SessionDirectory} 槽位并关闭后台异步同步器。</li>
 * </ol>
 */
@Singleton
public class GatewayGracefulShutdownManager {

    private static final Logger log = LoggerFactory.getLogger(GatewayGracefulShutdownManager.class);

    private final GatewaySecurityConfig config;
    private final GameSessionRegistry sessionRegistry;
    private final SessionDirectory sessionDirectory;
    private final ZeroCopyBroadcaster broadcaster;
    private final GatewayPolicySnapshotSyncer abacSyncer;
    private final OidcJwtVerifier jwtVerifier;

    private final AtomicBoolean draining = new AtomicBoolean(false);
    private volatile ServiceRegistry serviceRegistry;
    private volatile ServiceInstance registeredGatewayInstance;

    @Inject
    public GatewayGracefulShutdownManager(
            GatewaySecurityConfig config,
            GameSessionRegistry sessionRegistry,
            SessionDirectory sessionDirectory,
            ZeroCopyBroadcaster broadcaster,
            GatewayPolicySnapshotSyncer abacSyncer,
            OidcJwtVerifier jwtVerifier) {
        this.config = Objects.requireNonNull(config, "config");
        this.sessionRegistry = Objects.requireNonNull(sessionRegistry, "sessionRegistry");
        this.sessionDirectory = Objects.requireNonNull(sessionDirectory, "sessionDirectory");
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
        this.abacSyncer = Objects.requireNonNull(abacSyncer, "abacSyncer");
        this.jwtVerifier = Objects.requireNonNull(jwtVerifier, "jwtVerifier");
    }

    @com.google.inject.Inject(optional = true)
    public void setServiceRegistry(ServiceRegistry serviceRegistry) {
        this.serviceRegistry = serviceRegistry;
    }

    public void setRegisteredGatewayInstance(ServiceInstance instance) {
        this.registeredGatewayInstance = instance;
    }

    public boolean isDraining() {
        return draining.get();
    }

    /**
     * 执行完整优雅停服闭环。
     */
    public CompletableFuture<Void> initiateGracefulShutdown(String redirectHint) {
        if (!draining.compareAndSet(false, true)) {
            return CompletableFuture.completedFuture(null);
        }
        log.info("Initiating graceful shutdown for gateway {}...", config.getGateId());

        // 1. 从注册中心摘除自身实例
        CompletableFuture<Void> deregisterFuture = CompletableFuture.completedFuture(null);
        ServiceRegistry reg = this.serviceRegistry;
        ServiceInstance inst = this.registeredGatewayInstance;
        if (reg != null && inst != null) {
            try {
                deregisterFuture = reg.deregister(inst)
                        .orTimeout(3, TimeUnit.SECONDS)
                        .exceptionally(ex -> {
                            log.warn("Deregistering gateway instance timed out or failed: {}", ex.getMessage());
                            return null;
                        });
            } catch (Exception e) {
                log.warn("Failed to invoke serviceRegistry.deregister", e);
            }
        }

        return deregisterFuture.thenRun(() -> {
            // 2. 向所有在线会话零拷贝广播重连引导帧
            List<GameSession> sessions = new ArrayList<>(sessionRegistry.getAllSessions());
            if (!sessions.isEmpty()) {
                String hint = (redirectHint == null || redirectHint.isBlank()) ? "RECONNECT_OTHER_GATEWAY" : redirectHint;
                String json = "{\"action\":\"GATEWAY_DRAINING\",\"gateId\":\""
                        + config.getGateId() + "\",\"hint\":\"" + hint + "\"}";
                GamePacket notice = GamePacket.push(
                        OpcodeRouter.MODULE_SYSTEM,
                        OpcodeRouter.CMD_SYSTEM_NOTICE,
                        0,
                        json.getBytes(StandardCharsets.UTF_8));
                broadcaster.broadcastToSessions(notice, CompressionType.NONE, sessions, false);
            }

            // 3. 清理本网关会话槽位并关闭资源
            for (GameSession s : sessions) {
                if (s.getUserId() > 0) {
                    sessionDirectory.removeSlotIfMatch(s.getUserId(), s.getClientType(), s.getSessionId());
                }
                s.markClosed();
            }
            sessionRegistry.shutdown();
            abacSyncer.close();
            jwtVerifier.close();
            sessionDirectory.close();
            log.info("Gateway {} graceful shutdown completed ({} sessions drained)",
                    config.getGateId(), sessions.size());
        });
    }

    @PreDestroy
    public void onPreDestroy() {
        initiateGracefulShutdown("SERVER_STOPPING");
    }
}
