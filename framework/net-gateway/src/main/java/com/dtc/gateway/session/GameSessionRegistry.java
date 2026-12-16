package com.dtc.gateway.session;

import com.dtc.api.spi.GatewayTokenVerifier;
import com.dtc.api.spi.GatewayTokenVerifier.VerifiedPrincipal;
import com.dtc.gateway.auth.GatewaySecurityConfig;
import com.dtc.gateway.auth.OidcJwtVerifier;
import com.dtc.gateway.protocol.CompressionType;
import com.dtc.gateway.protocol.DualStackFrameWriter;
import com.dtc.gateway.protocol.GamePacket;
import com.dtc.gateway.protocol.GamePacketCodec;
import com.dtc.gateway.protocol.GatewayProtocolException;
import com.dtc.gateway.protocol.PayloadCompressor;
import com.dtc.gateway.ratelimit.ReplaySeqValidator;
import com.dtc.gateway.ratelimit.TokenBucketRateLimiter;
import com.dtc.gateway.reconnect.OutboundReplayRingBuffer;
import io.netty.channel.Channel;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * 网关本机多端分槽会话中心（按 {@code uid -> clientType -> GameSession} 与 {@code sessionId -> GameSession} 双索引组织）。
 * <ul>
 *   <li>5s 首包认证超时自动踢线；</li>
 *   <li>同端（如两个 {@code APP}）自动顶号并下发冲突错误帧，跨端（{@code WEB + APP}）独立共存；</li>
 *   <li>联动 {@link SessionDirectory} 实时响应全端封禁、令牌家族吊销与 {@code SSO-04} 单槽位下线；</li>
 *   <li>支撑 60s 闪断保留环形下行滑窗缓存与 {@code reconnectToken + accessToken + lastReceivedSeq} 无缝补发重连。</li>
 * </ul>
 */
@Singleton
public class GameSessionRegistry implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(GameSessionRegistry.class);
    public static final int SYSTEM_MODULE_ID = 1;
    public static final int CMD_KICK_NOTICE = 5;
    private static final long EVICTION_INTERVAL_SECONDS = 5L;

    private final GatewaySecurityConfig config;
    private final SessionDirectory sessionDirectory;
    private final GatewayTokenVerifier tokenVerifier;
    private final GamePacketCodec codec;
    private final LongSupplier millisClock;
    private final ScheduledExecutorService evictionScheduler;

    // 按 Channel 实例引用作为 Key（AbstractChannel.equals 为引用相等，避免多个默认 EmbeddedChannel 共享单例 EmbeddedChannelId 互相覆盖）
    private final ConcurrentHashMap<Channel, GameSession> byChannel = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, GameSession> bySessionId = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, GameSession> byReconnectToken = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, ConcurrentHashMap<String, GameSession>> byUidAndClientType =
            new ConcurrentHashMap<>();

    @Inject
    public GameSessionRegistry(
            GatewaySecurityConfig config,
            SessionDirectory sessionDirectory,
            GatewayTokenVerifier tokenVerifier) {
        this(
                config,
                sessionDirectory,
                tokenVerifier,
                new GamePacketCodec(new PayloadCompressor(config.getMaxUncompressedSize())),
                System::currentTimeMillis);
    }

    public GameSessionRegistry(
            GatewaySecurityConfig config,
            SessionDirectory sessionDirectory,
            GatewayTokenVerifier tokenVerifier,
            GamePacketCodec codec,
            LongSupplier millisClock) {
        this.config = Objects.requireNonNull(config, "config");
        this.sessionDirectory = Objects.requireNonNull(sessionDirectory, "sessionDirectory");
        this.tokenVerifier = Objects.requireNonNull(tokenVerifier, "tokenVerifier");
        this.codec = Objects.requireNonNull(codec, "codec");
        this.millisClock = Objects.requireNonNull(millisClock, "millisClock");

        if (tokenVerifier instanceof OidcJwtVerifier oidcVerifier) {
            oidcVerifier.setRevocationChecker(p ->
                    sessionDirectory.isRevokedOrBannedLocalCache(p.userId(), p.jti(), p.sid()));
        }
        this.sessionDirectory.subscribeKickEvents(this::onDirectoryKickEvent);

        this.evictionScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "dtc-gateway-session-evictor");
            t.setDaemon(true);
            return t;
        });
        this.evictionScheduler.scheduleWithFixedDelay(
                this::runPeriodicEvictionSafely,
                EVICTION_INTERVAL_SECONDS,
                EVICTION_INTERVAL_SECONDS,
                TimeUnit.SECONDS);
    }

    private void runPeriodicEvictionSafely() {
        try {
            evictExpiredSessions();
        } catch (Throwable t) {
            log.warn("Periodic session/revocation cache eviction encountered an error", t);
        }
    }

    public GamePacketCodec getCodec() {
        return codec;
    }

    public SessionDirectory getSessionDirectory() {
        return sessionDirectory;
    }

    /**
     * 新物理连接建立时注册 {@link SessionState#CONNECTED} 会话并启动 5s 首包认证倒计时。
     */
    public GameSession registerConnectedChannel(Channel channel) {
        Objects.requireNonNull(channel, "channel");
        GameSession existing = byChannel.get(channel);
        if (existing != null) {
            return existing;
        }

        long now = millisClock.getAsLong();
        String sessionId = "gs_" + UUID.randomUUID().toString().replace("-", "");
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(
                config.getRateLimitCapacity(),
                config.getRateLimitPermitsPerSecond());
        ReplaySeqValidator seqValidator = new ReplaySeqValidator(0L);
        OutboundReplayRingBuffer ringBuffer = new OutboundReplayRingBuffer(config.getOutboundReplayBufferCapacity());

        GameSession session = new GameSession(sessionId, channel, limiter, seqValidator, ringBuffer, now);
        byChannel.put(channel, session);
        bySessionId.put(sessionId, session);

        long timeoutMs = config.getFirstPacketAuthTimeoutMillis();
        if (timeoutMs > 0 && channel.eventLoop() != null) {
            ScheduledFuture<?> future = channel.eventLoop().schedule(() -> {
                if (session.getState() == SessionState.CONNECTED) {
                    kickAndCloseSession(
                            session,
                            GatewayProtocolException.ERR_UNAUTHORIZED,
                            "First-packet authentication timed out (" + timeoutMs + "ms)",
                            false);
                }
            }, timeoutMs, TimeUnit.MILLISECONDS);
            session.setAuthTimeoutFuture(future);
        }

        channel.closeFuture().addListener(f -> onChannelInactive(channel));
        return session;
    }

    public GameSession getOrRegisterChannel(Channel channel) {
        GameSession s = byChannel.get(channel);
        return s != null ? s : registerConnectedChannel(channel);
    }

    public Optional<GameSession> findByChannel(Channel channel) {
        return channel == null ? Optional.empty() : Optional.ofNullable(byChannel.get(channel));
    }

    public Optional<GameSession> findBySessionId(String sessionId) {
        return sessionId == null ? Optional.empty() : Optional.ofNullable(bySessionId.get(sessionId));
    }

    public Optional<GameSession> findByUserAndClientType(long userId, String clientType) {
        ConcurrentHashMap<String, GameSession> slots = byUidAndClientType.get(userId);
        if (slots == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(slots.get(normalizeClientType(clientType)));
    }

    public List<GameSession> findUserSessions(long userId) {
        ConcurrentHashMap<String, GameSession> slots = byUidAndClientType.get(userId);
        if (slots == null || slots.isEmpty()) {
            return Collections.emptyList();
        }
        return List.copyOf(slots.values());
    }

    public Collection<GameSession> getAllSessions() {
        return Collections.unmodifiableCollection(bySessionId.values());
    }

    /**
     * 执行首包认证（{@code Module=1, Cmd=1}）：异步校验全局黑名单 + 执行同端互踢/跨端共存注册。
     */
    public CompletableFuture<Optional<GameSession>> authenticate(Channel channel, String rawAccessToken) {
        GameSession session = getOrRegisterChannel(channel);
        Optional<VerifiedPrincipal> verifiedOpt = tokenVerifier.verifyAccessToken(rawAccessToken);
        if (verifiedOpt.isEmpty()) {
            kickAndCloseSession(
                    session,
                    GatewayProtocolException.ERR_UNAUTHORIZED,
                    "Invalid or expired OIDC access token",
                    false);
            return CompletableFuture.completedFuture(Optional.empty());
        }

        VerifiedPrincipal principal = verifiedOpt.get();
        return sessionDirectory.isRevokedOrBanned(principal.userId(), principal.jti(), principal.sid())
                .thenCompose(revoked -> {
                    if (Boolean.TRUE.equals(revoked)) {
                        kickAndCloseSession(
                                session,
                                GatewayProtocolException.ERR_BANNED_REVOKED,
                                "Token or user account has been revoked/banned",
                                false);
                        return CompletableFuture.completedFuture(Optional.<GameSession>empty());
                    }

                    if (session.getState() == SessionState.CLOSED) {
                        return CompletableFuture.completedFuture(Optional.<GameSession>empty());
                    }

                    long now = millisClock.getAsLong();
                    String slotKey = normalizeClientType(principal.clientType());
                    SessionDirectory.SessionSlotEntry slotEntry = new SessionDirectory.SessionSlotEntry(
                            principal.userId(),
                            slotKey,
                            config.getGateId(),
                            session.getSessionId(),
                            principal.jti(),
                            principal.sid(),
                            now);

                    // 先完成全局目录槽位原子注册，成功后再切换本地会话为 AUTHENTICATED，防止 Redis 异常产生半认证幽灵会话
                    return sessionDirectory.registerAndSwapSlot(slotEntry)
                            .thenCompose(oldSlotOpt -> {
                                if (!session.markAuthenticated(principal, rawAccessToken, millisClock.getAsLong())) {
                                    sessionDirectory.removeSlotIfMatch(
                                            principal.userId(), slotKey, session.getSessionId());
                                    return CompletableFuture.completedFuture(Optional.<GameSession>empty());
                                }

                                byReconnectToken.put(session.getReconnectToken(), session);

                                // 本机同端（同 uid + 同 clientType）互踢，不同 clientType（如 WEB 与 APP）独立共存
                                ConcurrentHashMap<String, GameSession> userMap = byUidAndClientType
                                        .computeIfAbsent(principal.userId(), k -> new ConcurrentHashMap<>());
                                GameSession displacedLocal = userMap.put(slotKey, session);
                                if (displacedLocal != null
                                        && !displacedLocal.getSessionId().equals(session.getSessionId())) {
                                    kickAndCloseSession(
                                            displacedLocal,
                                            GatewayProtocolException.ERR_KICKED_CONFLICT,
                                            "Replaced by newer login on same clientType: " + slotKey,
                                            false);
                                }

                                if (oldSlotOpt.isPresent()) {
                                    SessionDirectory.SessionSlotEntry oldSlot = oldSlotOpt.get();
                                    if (!oldSlot.sessionId().equals(session.getSessionId())) {
                                        if (config.getGateId().equals(oldSlot.gateId())) {
                                            GameSession localOld = bySessionId.get(oldSlot.sessionId());
                                            if (localOld != null) {
                                                kickAndCloseSession(
                                                        localOld,
                                                        GatewayProtocolException.ERR_KICKED_CONFLICT,
                                                        "Replaced by newer login on same clientType: " + slotKey,
                                                        false);
                                            }
                                        } else {
                                            return sessionDirectory.publishKickEvent(new SessionDirectory.KickEvent(
                                                            SessionDirectory.KickScope.SINGLE_SESSION,
                                                            principal.userId(),
                                                            slotKey,
                                                            oldSlot.sessionId(),
                                                            oldSlot.gateId(),
                                                            GatewayProtocolException.ERR_KICKED_CONFLICT,
                                                            "Replaced by newer login on gateway " + config.getGateId()))
                                                    .exceptionally(ex -> {
                                                        log.warn("Cross-gateway kick event publish failed: {}",
                                                                ex.getMessage());
                                                        return null;
                                                    })
                                                    .thenApply(v -> Optional.of(session));
                                        }
                                    }
                                }
                                return CompletableFuture.completedFuture(Optional.of(session));
                            });
                });
    }

    /**
     * 带内无感续期与 {@code switch-tenant} 租户热刷（{@code Module=1, Cmd=2}）。
     */
    public CompletableFuture<Boolean> renewOrSwitchTenant(GameSession session, String newRawAccessToken) {
        if (session == null || !session.isAuthenticated()) {
            return CompletableFuture.completedFuture(false);
        }
        Optional<VerifiedPrincipal> verifiedOpt = tokenVerifier.verifyAccessToken(newRawAccessToken);
        if (verifiedOpt.isEmpty()) {
            return CompletableFuture.completedFuture(false);
        }
        VerifiedPrincipal newPrincipal = verifiedOpt.get();
        if (newPrincipal.userId() != session.getUserId()) {
            log.warn("Rejected in-band token renewal with mismatched userId: expected={}, got={}",
                    session.getUserId(), newPrincipal.userId());
            return CompletableFuture.completedFuture(false);
        }
        return sessionDirectory.isRevokedOrBanned(newPrincipal.userId(), newPrincipal.jti(), newPrincipal.sid())
                .thenApply(revoked -> {
                    if (Boolean.TRUE.equals(revoked)) {
                        kickAndCloseSession(
                                session,
                                GatewayProtocolException.ERR_BANNED_REVOKED,
                                "Renewal token is revoked or user is banned",
                                true);
                        return false;
                    }
                    return session.renewOrSwitchTenant(newPrincipal, newRawAccessToken, millisClock.getAsLong());
                });
    }

    /**
     * 60s 闪断重连（携带 {@code reconnectToken + accessToken + lastReceivedSeq}）：
     * 恢复会话至新物理连接并从环形滑窗按序补发 {@code seq > lastReceivedSeq} 的全部漏包。
     */
    public record ReconnectResult(boolean success, GameSession session, int replayedPackets, String errorMessage) {
    }

    public CompletableFuture<ReconnectResult> reconnect(
            Channel newChannel,
            String reconnectToken,
            String rawAccessToken,
            long lastReceivedSeq) {
        if (newChannel == null || reconnectToken == null || reconnectToken.isBlank()) {
            return CompletableFuture.completedFuture(
                    new ReconnectResult(false, null, 0, "Missing reconnectToken"));
        }
        GameSession target = byReconnectToken.get(reconnectToken.trim());
        if (target == null || target.getState() != SessionState.DETACHED) {
            return CompletableFuture.completedFuture(
                    new ReconnectResult(false, null, 0, "Reconnect session not found or not detached"));
        }
        long now = millisClock.getAsLong();
        long windowMillis = config.getReconnectWindowSeconds() * 1000L;
        if (target.isReconnectWindowExpired(now, windowMillis)) {
            cleanupSessionCompletely(target, true);
            return CompletableFuture.completedFuture(
                    new ReconnectResult(false, null, 0, "Reconnect 60s window expired"));
        }

        Optional<VerifiedPrincipal> verifiedOpt = tokenVerifier.verifyAccessToken(rawAccessToken);
        if (verifiedOpt.isEmpty()) {
            return CompletableFuture.completedFuture(
                    new ReconnectResult(false, null, 0, "Invalid accessToken for reconnect"));
        }
        VerifiedPrincipal principal = verifiedOpt.get();
        if (principal.userId() != target.getUserId()) {
            return CompletableFuture.completedFuture(
                    new ReconnectResult(false, null, 0, "AccessToken userId mismatch"));
        }

        return sessionDirectory.isRevokedOrBanned(principal.userId(), principal.jti(), principal.sid())
                .thenApply(revoked -> {
                    if (Boolean.TRUE.equals(revoked)) {
                        cleanupSessionCompletely(target, true);
                        return new ReconnectResult(false, null, 0, "Account or token revoked");
                    }
                    // 清理新通道可能预建的临时 CONNECTED 会话
                    GameSession temp = byChannel.remove(newChannel);
                    if (temp != null && !temp.getSessionId().equals(target.getSessionId())) {
                        temp.cancelAuthTimeout();
                        bySessionId.remove(temp.getSessionId(), temp);
                    }

                    int replayed = target.reattachAndReplay(
                            newChannel,
                            principal,
                            rawAccessToken,
                            lastReceivedSeq,
                            millisClock.getAsLong(),
                            windowMillis,
                            codec);
                    if (replayed < 0) {
                        return new ReconnectResult(false, null, 0, "Failed to reattach detached session");
                    }
                    byChannel.put(newChannel, target);
                    newChannel.closeFuture().addListener(f -> onChannelInactive(newChannel));
                    return new ReconnectResult(true, target, replayed, "");
                });
    }

    /**
     * 物理连接断开回调：未认证连接立即清理；已认证连接转入 {@link SessionState#DETACHED} 保留 60s 滑窗等待重连。
     */
    public void onChannelInactive(Channel channel) {
        if (channel == null) {
            return;
        }
        GameSession session = byChannel.remove(channel);
        if (session == null) {
            return;
        }
        Channel currentBound = session.getChannel();
        if (currentBound != null && currentBound != channel) {
            // 已经重连切换到新 Channel，旧 Channel 晚到的 close 事件直接忽略
            return;
        }
        SessionState current = session.getState();
        if (current == SessionState.CONNECTED) {
            cleanupSessionCompletely(session, false);
        } else if (current == SessionState.AUTHENTICATED || current == SessionState.BOUND_ROOM) {
            if (config.getReconnectWindowSeconds() > 0) {
                session.detach(millisClock.getAsLong());
            } else {
                cleanupSessionCompletely(session, true);
            }
        }
    }

    /**
     * 扫描并驱逐超时的未认证连接（{@code > 5s}）与超过 60s 重连窗口的暂离会话。
     */
    public int evictExpiredSessions() {
        long now = millisClock.getAsLong();
        long authTimeoutMs = config.getFirstPacketAuthTimeoutMillis();
        long reconnectWindowMs = config.getReconnectWindowSeconds() * 1000L;
        int evicted = 0;

        for (GameSession session : new ArrayList<>(bySessionId.values())) {
            SessionState s = session.getState();
            if (s == SessionState.CONNECTED && authTimeoutMs > 0 && (now - session.getConnectedAtMillis()) > authTimeoutMs) {
                kickAndCloseSession(
                        session,
                        GatewayProtocolException.ERR_UNAUTHORIZED,
                        "First-packet authentication timed out",
                        false);
                evicted++;
            } else if (s == SessionState.DETACHED && session.isReconnectWindowExpired(now, reconnectWindowMs)) {
                cleanupSessionCompletely(session, true);
                evicted++;
            }
        }
        sessionDirectory.evictExpiredLocalCaches();
        return evicted;
    }

    @PreDestroy
    public void shutdown() {
        evictionScheduler.shutdownNow();
    }

    @Override
    public void close() {
        shutdown();
    }

    /**
     * 按单 {@code sessionId} 定点踢线。
     */
    public boolean kickSessionById(String sessionId, int errorCode, String reason) {
        GameSession session = bySessionId.get(sessionId);
        if (session == null) {
            return false;
        }
        kickAndCloseSession(session, errorCode, reason, true);
        return true;
    }

    /**
     * 按 {@code uid} 全端秒级齐踢（封禁 / 令牌家族吊销 / 后端 {@code KICK_USER_ALL_DEVICES}）。
     */
    public int kickUserAllDevices(long userId, int errorCode, String reason) {
        ConcurrentHashMap<String, GameSession> slots = byUidAndClientType.remove(userId);
        if (slots == null || slots.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (GameSession session : slots.values()) {
            kickAndCloseSession(session, errorCode, reason, false);
            count++;
        }
        sessionDirectory.removeAllUserSlots(userId);
        return count;
    }

    private void onDirectoryKickEvent(SessionDirectory.KickEvent event) {
        if (event == null) {
            return;
        }
        if (event.targetGateId() != null && !event.targetGateId().isBlank()
                && !config.getGateId().equals(event.targetGateId())) {
            return;
        }
        if (event.scope() == SessionDirectory.KickScope.ALL_USER_DEVICES) {
            kickUserAllDevices(event.userId(), event.errorCode(), event.reason());
        } else {
            if (event.targetSessionId() != null && !event.targetSessionId().isBlank()) {
                kickSessionById(event.targetSessionId(), event.errorCode(), event.reason());
            } else if (event.userId() > 0 && event.clientType() != null && !event.clientType().isBlank()) {
                findByUserAndClientType(event.userId(), event.clientType())
                        .ifPresent(s -> kickAndCloseSession(s, event.errorCode(), event.reason(), false));
            }
        }
    }

    private void kickAndCloseSession(
            GameSession session,
            int errorCode,
            String reason,
            boolean removeDirectorySlot) {
        if (session == null) {
            return;
        }
        Channel ch = session.getChannel();
        if (ch != null && ch.isActive()) {
            GamePacket kickFrame = GamePacket.errorPush(
                    SYSTEM_MODULE_ID,
                    CMD_KICK_NOTICE,
                    0,
                    errorCode,
                    reason == null ? "Session kicked" : reason);
            DualStackFrameWriter.writeAndFlushPacket(ch, kickFrame, codec, CompressionType.NONE);
        }
        cleanupSessionCompletely(session, removeDirectorySlot);
        if (ch != null && ch.isOpen()) {
            ch.close();
        }
    }

    private void cleanupSessionCompletely(GameSession session, boolean removeDirectorySlot) {
        long uid = session.getUserId();
        String clientType = normalizeClientType(session.getClientType());
        Channel ch = session.getChannel();
        if (ch != null) {
            byChannel.remove(ch, session);
        }
        bySessionId.remove(session.getSessionId(), session);
        byReconnectToken.remove(session.getReconnectToken(), session);
        if (uid > 0) {
            ConcurrentHashMap<String, GameSession> slots = byUidAndClientType.get(uid);
            if (slots != null) {
                slots.remove(clientType, session);
            }
            if (removeDirectorySlot) {
                sessionDirectory.removeSlotIfMatch(uid, clientType, session.getSessionId());
            }
        }
        session.markClosed();
    }

    private static String normalizeClientType(String clientType) {
        return (clientType == null || clientType.isBlank()) ? "DEFAULT" : clientType.trim();
    }
}
