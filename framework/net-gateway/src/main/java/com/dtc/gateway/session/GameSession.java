package com.dtc.gateway.session;

import com.dtc.api.ChannelAttributes;
import com.dtc.api.spi.GatewayTokenVerifier.VerifiedPrincipal;
import com.dtc.gateway.protocol.CompressionType;
import com.dtc.gateway.protocol.DualStackFrameWriter;
import com.dtc.gateway.protocol.GamePacket;
import com.dtc.gateway.protocol.GamePacketCodec;
import com.dtc.gateway.ratelimit.ReplaySeqValidator;
import com.dtc.gateway.ratelimit.TokenBucketRateLimiter;
import com.dtc.gateway.reconnect.OutboundReplayRingBuffer;
import io.netty.channel.Channel;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 玩家单终端网关会话状态机。
 * <ul>
 *   <li>状态流转：{@code CONNECTED -> AUTHENTICATED <-> BOUND_ROOM -> DETACHED -> AUTHENTICATED/BOUND_ROOM | CLOSED}；</li>
 *   <li>支持 {@code Module=1, Cmd=2} 带内无感续期与 {@code switch-tenant} 不断连原子热更新 {@code VerifiedPrincipal}；</li>
 *   <li>支持距 {@code exp} 120s 主动下发 {@code Cmd=3} 续期提醒与 60s 对局宽限期；</li>
 *   <li>内置单连接令牌桶限流、上行 {@code seqId} 防重放校验与 60s 环形下行滑窗重连补发缓存。</li>
 * </ul>
 */
public final class GameSession {

    public enum TokenLifecycleStatus {
        VALID,
        REMINDER_SENT,
        EXPIRED_BEYOND_GRACE
    }

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final String sessionId;
    private final String reconnectToken;
    private final long connectedAtMillis;

    private final AtomicReference<SessionState> state = new AtomicReference<>(SessionState.CONNECTED);
    private final AtomicReference<Channel> channelRef = new AtomicReference<>();
    private final AtomicReference<VerifiedPrincipal> principalRef = new AtomicReference<>();
    private final AtomicReference<String> rawAccessTokenRef = new AtomicReference<>("");
    private final AtomicReference<String> boundRoomNodeIdRef = new AtomicReference<>();

    private final TokenBucketRateLimiter rateLimiter;
    private final ReplaySeqValidator replaySeqValidator;
    private final OutboundReplayRingBuffer outboundReplayBuffer;
    private final AtomicBoolean renewalReminderSent = new AtomicBoolean(false);

    private volatile long detachedAtMillis = 0L;
    private volatile long lastActiveAtMillis;
    private volatile ScheduledFuture<?> authTimeoutFuture;

    public GameSession(
            String sessionId,
            Channel channel,
            TokenBucketRateLimiter rateLimiter,
            ReplaySeqValidator replaySeqValidator,
            OutboundReplayRingBuffer outboundReplayBuffer,
            long nowMillis) {
        this.sessionId = Objects.requireNonNull(sessionId, "sessionId");
        this.reconnectToken = generateReconnectToken();
        this.connectedAtMillis = nowMillis;
        this.lastActiveAtMillis = nowMillis;
        this.channelRef.set(channel);
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter");
        this.replaySeqValidator = Objects.requireNonNull(replaySeqValidator, "replaySeqValidator");
        this.outboundReplayBuffer = Objects.requireNonNull(outboundReplayBuffer, "outboundReplayBuffer");
        if (channel != null) {
            channel.attr(ChannelAttributes.SESSION_ID).set(sessionId);
        }
    }

    private static String generateReconnectToken() {
        byte[] bytes = new byte[16];
        SECURE_RANDOM.nextBytes(bytes);
        return "rct_" + HexFormat.of().formatHex(bytes);
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getReconnectToken() {
        return reconnectToken;
    }

    public long getConnectedAtMillis() {
        return connectedAtMillis;
    }

    public SessionState getState() {
        return state.get();
    }

    public Channel getChannel() {
        return channelRef.get();
    }

    public VerifiedPrincipal getPrincipal() {
        return principalRef.get();
    }

    public long getUserId() {
        VerifiedPrincipal p = principalRef.get();
        return p != null ? p.userId() : 0L;
    }

    public String getClientType() {
        VerifiedPrincipal p = principalRef.get();
        if (p == null || p.clientType() == null || p.clientType().isBlank()) {
            return "DEFAULT";
        }
        return p.clientType();
    }

    public String getRawAccessToken() {
        return rawAccessTokenRef.get();
    }

    public String getBoundRoomNodeId() {
        return boundRoomNodeIdRef.get();
    }

    public TokenBucketRateLimiter getRateLimiter() {
        return rateLimiter;
    }

    public ReplaySeqValidator getReplaySeqValidator() {
        return replaySeqValidator;
    }

    public OutboundReplayRingBuffer getOutboundReplayBuffer() {
        return outboundReplayBuffer;
    }

    public long getDetachedAtMillis() {
        return detachedAtMillis;
    }

    public long getLastActiveAtMillis() {
        return lastActiveAtMillis;
    }

    public void touch(long nowMillis) {
        this.lastActiveAtMillis = nowMillis;
    }

    public void setAuthTimeoutFuture(ScheduledFuture<?> future) {
        this.authTimeoutFuture = future;
    }

    public void cancelAuthTimeout() {
        ScheduledFuture<?> f = this.authTimeoutFuture;
        if (f != null) {
            f.cancel(false);
            this.authTimeoutFuture = null;
        }
    }

    public boolean isAuthenticated() {
        SessionState s = state.get();
        return (s == SessionState.AUTHENTICATED || s == SessionState.BOUND_ROOM) && principalRef.get() != null;
    }

    /**
     * 首包认证通过：原子挂载 {@link VerifiedPrincipal} 并切换至 {@link SessionState#AUTHENTICATED}。
     */
    public synchronized boolean markAuthenticated(VerifiedPrincipal principal, String rawToken, long nowMillis) {
        Objects.requireNonNull(principal, "principal");
        SessionState current = state.get();
        if (current == SessionState.CLOSED) {
            return false;
        }
        cancelAuthTimeout();
        this.principalRef.set(principal);
        this.rawAccessTokenRef.set(rawToken == null ? "" : rawToken);
        this.renewalReminderSent.set(false);
        this.detachedAtMillis = 0L;
        this.lastActiveAtMillis = nowMillis;
        this.state.set(boundRoomNodeIdRef.get() != null ? SessionState.BOUND_ROOM : SessionState.AUTHENTICATED);

        Channel ch = channelRef.get();
        if (ch != null) {
            ch.attr(ChannelAttributes.USER_ID).set(principal.userId());
            ch.attr(ChannelAttributes.SESSION_ID).set(sessionId);
        }
        return true;
    }

    /**
     * 带内无感续期或 {@code switch-tenant} 租户热切换（{@code Module=1, Cmd=2}）：
     * 强制校验 {@code newPrincipal.userId() == current.userId()} 后，不断连原子替换整个 {@code VerifiedPrincipal}。
     */
    public synchronized boolean renewOrSwitchTenant(VerifiedPrincipal newPrincipal, String newRawToken, long nowMillis) {
        Objects.requireNonNull(newPrincipal, "newPrincipal");
        SessionState current = state.get();
        if (current != SessionState.AUTHENTICATED && current != SessionState.BOUND_ROOM) {
            return false;
        }
        VerifiedPrincipal oldPrincipal = principalRef.get();
        if (oldPrincipal == null || oldPrincipal.userId() != newPrincipal.userId()) {
            return false;
        }
        this.principalRef.set(newPrincipal);
        if (newRawToken != null && !newRawToken.isBlank()) {
            this.rawAccessTokenRef.set(newRawToken);
        }
        this.renewalReminderSent.set(false);
        this.lastActiveAtMillis = nowMillis;
        return true;
    }

    /**
     * 绑定有状态房间后端节点（切换为 {@link SessionState#BOUND_ROOM}）。
     */
    public synchronized boolean bindRoom(String roomNodeId) {
        if (roomNodeId == null || roomNodeId.isBlank()) {
            return false;
        }
        SessionState current = state.get();
        if (current == SessionState.CLOSED || principalRef.get() == null) {
            return false;
        }
        boundRoomNodeIdRef.set(roomNodeId.trim());
        if (current == SessionState.AUTHENTICATED) {
            state.set(SessionState.BOUND_ROOM);
        }
        return true;
    }

    /**
     * 解除有状态房间节点绑定（回退为 {@link SessionState#AUTHENTICATED}）。
     */
    public synchronized void unbindRoom() {
        boundRoomNodeIdRef.set(null);
        if (state.get() == SessionState.BOUND_ROOM) {
            state.set(SessionState.AUTHENTICATED);
        }
    }

    /**
     * 网络闪断进入 60s 暂离滑窗保留态（{@link SessionState#DETACHED}）。
     */
    public synchronized boolean detach(long nowMillis) {
        SessionState current = state.get();
        if (current != SessionState.AUTHENTICATED && current != SessionState.BOUND_ROOM) {
            return false;
        }
        this.detachedAtMillis = nowMillis;
        this.channelRef.set(null);
        this.state.set(SessionState.DETACHED);
        return true;
    }

    public boolean isReconnectWindowExpired(long nowMillis, long windowMillis) {
        long detachedAt = this.detachedAtMillis;
        return state.get() == SessionState.DETACHED && detachedAt > 0L && (nowMillis - detachedAt) > windowMillis;
    }

    /**
     * 60s 窗口内闪断重连：挂载新 {@link Channel}、刷新令牌并从环形滑窗按序补发 {@code seq > lastReceivedSeq} 的漏包。
     *
     * @return 实际补发的下行报文条数，若状态不合法则返回 {@code -1}
     */
    public synchronized int reattachAndReplay(
            Channel newChannel,
            VerifiedPrincipal verifiedPrincipal,
            String rawToken,
            long lastReceivedSeq,
            long nowMillis,
            long replayMaxAgeMillis,
            GamePacketCodec codec) {
        Objects.requireNonNull(newChannel, "newChannel");
        Objects.requireNonNull(verifiedPrincipal, "verifiedPrincipal");
        if (state.get() != SessionState.DETACHED) {
            return -1;
        }
        VerifiedPrincipal prev = principalRef.get();
        if (prev == null || prev.userId() != verifiedPrincipal.userId()) {
            return -1;
        }
        if (replayMaxAgeMillis > 0 && isReconnectWindowExpired(nowMillis, replayMaxAgeMillis)) {
            return -1;
        }

        this.channelRef.set(newChannel);
        this.principalRef.set(verifiedPrincipal);
        if (rawToken != null && !rawToken.isBlank()) {
            this.rawAccessTokenRef.set(rawToken);
        }
        this.detachedAtMillis = 0L;
        this.lastActiveAtMillis = nowMillis;
        this.renewalReminderSent.set(false);
        this.state.set(boundRoomNodeIdRef.get() != null ? SessionState.BOUND_ROOM : SessionState.AUTHENTICATED);

        newChannel.attr(ChannelAttributes.USER_ID).set(verifiedPrincipal.userId());
        newChannel.attr(ChannelAttributes.SESSION_ID).set(sessionId);

        List<GamePacket> missed = outboundReplayBuffer.collectMissedAfter(lastReceivedSeq, nowMillis, replayMaxAgeMillis);
        if (codec != null && newChannel.isActive()) {
            for (GamePacket packet : missed) {
                DualStackFrameWriter.writeAndFlushPacket(newChannel, packet, codec, packet.compressionType());
            }
        }
        return missed.size();
    }

    /**
     * 发送下行 Push 帧并写入 60s 滑窗缓存（即使当前处于 {@code DETACHED} 闪断期也会缓存进环形滑窗供重连补发）。
     */
    public GamePacket sendAndRecordPush(
            GamePacket pushPacket,
            GamePacketCodec codec,
            CompressionType compression,
            long nowMillis) {
        if (state.get() == SessionState.CLOSED) {
            return pushPacket;
        }
        GamePacket sequenced = outboundReplayBuffer.assignAndRecord(pushPacket, nowMillis);
        Channel ch = channelRef.get();
        if (ch != null && ch.isActive() && codec != null) {
            DualStackFrameWriter.writeAndFlushPacket(ch, sequenced, codec, compression);
        }
        return sequenced;
    }

    /**
     * 检查令牌剩余有效期：距 {@code exp <= remindBeforeSeconds} 时主动下发 {@code Module=1, Cmd=3} 提醒帧；
     * 超过 {@code exp + graceSeconds}（60s 对局宽限期）时判定过期需踢线。
     */
    public TokenLifecycleStatus evaluateTokenLifecycle(
            long nowEpochSeconds,
            long remindBeforeSeconds,
            long graceSeconds,
            GamePacketCodec codec) {
        VerifiedPrincipal p = principalRef.get();
        SessionState current = state.get();
        if (p == null || (current != SessionState.AUTHENTICATED && current != SessionState.BOUND_ROOM)) {
            return TokenLifecycleStatus.VALID;
        }
        long exp = p.expiresAtEpochSeconds();
        long effectiveGrace = Math.max(0L, graceSeconds);
        if (nowEpochSeconds >= exp + effectiveGrace) {
            return TokenLifecycleStatus.EXPIRED_BEYOND_GRACE;
        }
        long remaining = exp - nowEpochSeconds;
        if (remaining <= remindBeforeSeconds && renewalReminderSent.compareAndSet(false, true)) {
            Channel ch = channelRef.get();
            if (ch != null && ch.isActive() && codec != null) {
                String json = "{\"expiresAt\":" + exp + ",\"remainingSeconds\":" + remaining + "}";
                GamePacket reminder = GamePacket.push(1, 3, 0, json.getBytes(StandardCharsets.UTF_8));
                DualStackFrameWriter.writeAndFlushPacket(ch, reminder, codec, CompressionType.NONE);
            }
            return TokenLifecycleStatus.REMINDER_SENT;
        }
        return TokenLifecycleStatus.VALID;
    }

    /**
     * 彻底关闭会话并释放滑窗缓存。
     */
    public synchronized boolean markClosed() {
        SessionState prev = state.getAndSet(SessionState.CLOSED);
        if (prev == SessionState.CLOSED) {
            return false;
        }
        cancelAuthTimeout();
        outboundReplayBuffer.clear();
        Channel ch = channelRef.getAndSet(null);
        if (ch != null && ch.isOpen()) {
            ch.close();
        }
        return true;
    }
}
