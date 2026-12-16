package com.dtc.gateway.proxy;

import com.dtc.api.spi.GatewayBinaryDispatcher;
import com.dtc.api.spi.GatewayTokenVerifier;
import com.dtc.api.spi.GatewayTokenVerifier.VerifiedPrincipal;
import com.dtc.gateway.auth.GatewaySecurityConfig;
import com.dtc.gateway.broadcast.ZeroCopyBroadcaster;
import com.dtc.gateway.lifecycle.GatewayGracefulShutdownManager;
import com.dtc.gateway.protocol.CompressionType;
import com.dtc.gateway.protocol.DualStackFrameWriter;
import com.dtc.gateway.protocol.GamePacket;
import com.dtc.gateway.protocol.GamePacketCodec;
import com.dtc.gateway.protocol.GatewayProtocolException;
import com.dtc.gateway.router.OpcodeRouter;
import com.dtc.gateway.session.GameSession;
import com.dtc.gateway.session.GameSessionRegistry;
import com.dtc.net.cluster.rpc.proto.DownstreamEnvelope;
import com.dtc.net.cluster.rpc.stream.DownstreamEnvelopeHandler;
import com.dtc.net.cluster.rpc.stream.GatewayStreamTransport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 游戏网关核心二进制帧调度器与后端下行流处理器（实现 {@link GatewayBinaryDispatcher} + {@link DownstreamEnvelopeHandler}）。
 * <ul>
 *   <li>上行主链：识别 {@code 0x10/0x11} 双栈帧 → 摘流检查 → 单连接令牌桶限流 → 解码/解压（1MB Zip Bomb 防护）
 *       → {@code seqId} 防重放 → {@code Module=1} 内置认证/重连/带内续期/切租户/心跳
 *       → 边缘级 Opcode ABAC 零 IO 守卫 → 本地 {@code @GameCmd} 或 {@link GatewayBackendProxy} 异步透传；</li>
 *   <li>下行主链：支持单会话推送、单用户全端推送、{@link ZeroCopyBroadcaster} 多播与全服广播、单端踢线、全端封禁踢线与房间粘性路由绑定/解绑。</li>
 * </ul>
 */
@Singleton
public class GatewayDispatcherImpl implements GatewayBinaryDispatcher, DownstreamEnvelopeHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayDispatcherImpl.class);

    private final GatewaySecurityConfig config;
    private final GameSessionRegistry sessionRegistry;
    private final GatewayTokenVerifier tokenVerifier;
    private final OpcodeRouter opcodeRouter;
    private final GatewayBackendProxy backendProxy;
    private final ZeroCopyBroadcaster broadcaster;
    private final GatewayGracefulShutdownManager shutdownManager;
    private final GamePacketCodec codec;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Inject
    public GatewayDispatcherImpl(
            GatewaySecurityConfig config,
            GameSessionRegistry sessionRegistry,
            GatewayTokenVerifier tokenVerifier,
            OpcodeRouter opcodeRouter,
            GatewayBackendProxy backendProxy,
            ZeroCopyBroadcaster broadcaster,
            GatewayGracefulShutdownManager shutdownManager) {
        this.config = Objects.requireNonNull(config, "config");
        this.sessionRegistry = Objects.requireNonNull(sessionRegistry, "sessionRegistry");
        this.tokenVerifier = Objects.requireNonNull(tokenVerifier, "tokenVerifier");
        this.opcodeRouter = Objects.requireNonNull(opcodeRouter, "opcodeRouter");
        this.backendProxy = Objects.requireNonNull(backendProxy, "backendProxy");
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
        this.shutdownManager = Objects.requireNonNull(shutdownManager, "shutdownManager");
        this.codec = sessionRegistry.getCodec();
    }

    @com.google.inject.Inject(optional = true)
    public void bindStreamTransport(GatewayStreamTransport streamTransport) {
        if (streamTransport != null) {
            streamTransport.registerDownstreamHandler(this);
        }
    }

    @Override
    public boolean tryDispatch(ChannelHandlerContext ctx, String transportProtocol, ByteBuf framePayload) {
        // 契约：调用方持有 framePayload 所有权并在返回后释放；非 0x10/0x11 帧严禁推进 readerIndex，直接返回 false 交存量处理器
        if (ctx == null || framePayload == null || !framePayload.isReadable()) {
            return false;
        }
        byte peekType = framePayload.getByte(framePayload.readerIndex());
        if (!GamePacket.isGameBinaryFrame(peekType)) {
            return false;
        }

        Channel channel = ctx.channel();
        DualStackFrameWriter.markProtocol(channel, transportProtocol);

        if (shutdownManager.isDraining() && sessionRegistry.findByChannel(channel).isEmpty()) {
            GamePacket err = GamePacket.errorResponse(
                    OpcodeRouter.MODULE_SYSTEM,
                    OpcodeRouter.CMD_SYSTEM_NOTICE,
                    0,
                    GatewayProtocolException.ERR_BACKEND_UNAVAILABLE,
                    "Gateway is draining for graceful shutdown");
            DualStackFrameWriter.writeAndFlushPacket(channel, err, codec, CompressionType.NONE);
            channel.close();
            return true;
        }

        GameSession session = sessionRegistry.getOrRegisterChannel(channel);
        if (!session.getRateLimiter().tryAcquire()) {
            GamePacket rateErr = GamePacket.errorResponse(
                    OpcodeRouter.MODULE_SYSTEM,
                    0,
                    0,
                    GatewayProtocolException.ERR_RATE_LIMITED,
                    "Connection rate limit exceeded");
            DualStackFrameWriter.writeAndFlushPacket(channel, rateErr, codec, CompressionType.NONE);
            return true;
        }

        final GamePacket packet;
        try {
            packet = codec.decode(framePayload, true);
        } catch (GatewayProtocolException ex) {
            GamePacket protoErr = GamePacket.errorResponse(
                    OpcodeRouter.MODULE_SYSTEM,
                    0,
                    0,
                    ex.getErrorCode(),
                    ex.getMessage());
            DualStackFrameWriter.writeAndFlushPacket(channel, protoErr, codec, CompressionType.NONE);
            channel.close();
            return true;
        }

        if (!session.getReplaySeqValidator().validateAndAdvance(packet.seqId())) {
            GamePacket replayErr = GamePacket.errorResponse(
                    packet.moduleId(),
                    packet.cmdId(),
                    packet.seqId(),
                    GatewayProtocolException.ERR_REPLAY_SEQ,
                    "Replay or out-of-order seqId rejected: " + packet.unsignedSeqId());
            DualStackFrameWriter.writeAndFlushPacket(channel, replayErr, codec, CompressionType.NONE);
            return true;
        }

        session.touch(System.currentTimeMillis());

        // 1. 网关内置系统控制模块（Module = 1）
        if (packet.moduleId() == OpcodeRouter.MODULE_SYSTEM) {
            handleSystemModule(channel, session, packet);
            return true;
        }

        // 2. 业务模块与本地 @GameCmd 路由
        OpcodeRouter.RouteEntry localRoute = opcodeRouter.lookup(packet.moduleId(), packet.cmdId());
        boolean requireAuth = (localRoute == null) || localRoute.requireAuth();
        if (requireAuth && !session.isAuthenticated()) {
            writeError(channel, packet, GatewayProtocolException.ERR_UNAUTHORIZED, "Authentication required");
            return true;
        }

        if (session.isAuthenticated()) {
            // 令牌过期宽限期检查与 120s 续期提醒帧（Cmd=3）主动触发
            GameSession.TokenLifecycleStatus lifeStatus = session.evaluateTokenLifecycle(
                    Instant.now().getEpochSecond(),
                    config.getTokenExpiringRemindBeforeSeconds(),
                    config.getTokenExpiredGraceSeconds(),
                    codec);
            if (lifeStatus == GameSession.TokenLifecycleStatus.EXPIRED_BEYOND_GRACE) {
                sessionRegistry.kickSessionById(
                        session.getSessionId(),
                        GatewayProtocolException.ERR_UNAUTHORIZED,
                        "Access token expired beyond grace period");
                return true;
            }

            // 实时本地吊销缓存复核
            VerifiedPrincipal principal = session.getPrincipal();
            if (sessionRegistry.getSessionDirectory().isRevokedOrBannedLocalCache(
                    principal.userId(), principal.jti(), principal.sid())) {
                sessionRegistry.kickSessionById(
                        session.getSessionId(),
                        GatewayProtocolException.ERR_BANNED_REVOKED,
                        "Session or account has been revoked");
                return true;
            }

            // 边缘级 Opcode 受控 ABAC 守卫（100% 纯内存零阻塞）
            if (!tokenVerifier.isAllowedOpcode(principal, packet.moduleId(), packet.cmdId())) {
                writeError(
                        channel,
                        packet,
                        GatewayProtocolException.ERR_FORBIDDEN_ABAC,
                        "Forbidden opcode " + packet.moduleId() + ":" + packet.cmdId() + " by edge ABAC guard");
                return true;
            }
        }

        if (localRoute != null) {
            try {
                GamePacket response = localRoute.handler().handle(ctx, session, packet);
                if (response != null) {
                    DualStackFrameWriter.writeAndFlushPacket(channel, response, codec, response.compressionType());
                }
            } catch (GatewayProtocolException gpe) {
                writeError(channel, packet, gpe.getErrorCode(), gpe.getMessage());
            } catch (Exception e) {
                log.warn("Local @GameCmd handler failed for {}:{}", packet.moduleId(), packet.cmdId(), e);
                writeError(channel, packet, GatewayProtocolException.ERR_BACKEND_UNAVAILABLE, "Handler error");
            }
            return true;
        }

        // 未注册本地处理器的模块自动进入集群双向流异步透传（全异常捕获回写 0x10 二进制错误帧，防逃逸串为 0x04 文本帧）
        try {
            backendProxy.forwardUpstream(channel, session, packet, codec);
        } catch (GatewayProtocolException gpe) {
            writeError(channel, packet, gpe.getErrorCode(), gpe.getMessage());
        } catch (Throwable t) {
            log.warn("Unexpected error forwarding upstream packet {}:{}", packet.moduleId(), packet.cmdId(), t);
            writeError(channel, packet, GatewayProtocolException.ERR_BACKEND_UNAVAILABLE, "Backend forward failed");
        }
        return true;
    }

    private void handleSystemModule(Channel channel, GameSession session, GamePacket packet) {
        switch (packet.cmdId()) {
            case OpcodeRouter.CMD_AUTH_OR_RECONNECT -> handleAuthOrReconnect(channel, packet);
            case OpcodeRouter.CMD_RENEW_OR_SWITCH_TENANT -> handleRenewOrSwitchTenant(channel, session, packet);
            case OpcodeRouter.CMD_HEARTBEAT -> handleHeartbeat(channel, session, packet);
            default -> writeError(
                    channel,
                    packet,
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "Unsupported system cmdId: " + packet.cmdId());
        }
    }

    private void handleAuthOrReconnect(Channel channel, GamePacket packet) {
        AuthPayload parsed = parseAuthPayload(packet.payload());
        if (parsed.reconnectToken() != null && !parsed.reconnectToken().isBlank()) {
            sessionRegistry.reconnect(
                            channel,
                            parsed.reconnectToken(),
                            parsed.accessToken(),
                            parsed.lastReceivedSeq())
                    .thenAccept(res -> {
                        if (!res.success()) {
                            writeError(
                                    channel,
                                    packet,
                                    GatewayProtocolException.ERR_UNAUTHORIZED,
                                    res.errorMessage());
                            channel.close();
                            return;
                        }
                        GameSession restored = res.session();
                        String ack = "{\"status\":\"RECONNECTED\",\"sessionId\":\"" + restored.getSessionId()
                                + "\",\"reconnectToken\":\"" + restored.getReconnectToken()
                                + "\",\"replayed\":" + res.replayedPackets() + "}";
                        GamePacket resp = GamePacket.response(
                                OpcodeRouter.MODULE_SYSTEM,
                                OpcodeRouter.CMD_AUTH_OR_RECONNECT,
                                packet.seqId(),
                                ack.getBytes(StandardCharsets.UTF_8));
                        DualStackFrameWriter.writeAndFlushPacket(channel, resp, codec, CompressionType.NONE);
                    })
                    .exceptionally(ex -> {
                        log.warn("Async session reconnect failed", ex);
                        writeError(
                                channel,
                                packet,
                                GatewayProtocolException.ERR_BACKEND_UNAVAILABLE,
                                "Session directory unavailable during reconnect");
                        channel.close();
                        return null;
                    });
            return;
        }

        sessionRegistry.authenticate(channel, parsed.accessToken())
                .thenAccept(authOpt -> {
                    if (authOpt.isEmpty()) {
                        return;
                    }
                    GameSession authed = authOpt.get();
                    VerifiedPrincipal p = authed.getPrincipal();
                    String ack = "{\"status\":\"AUTHENTICATED\",\"userId\":" + p.userId()
                            + ",\"tenantId\":" + (p.tenantId() == null ? "null" : p.tenantId())
                            + ",\"clientType\":\"" + authed.getClientType()
                            + "\",\"sessionId\":\"" + authed.getSessionId()
                            + "\",\"reconnectToken\":\"" + authed.getReconnectToken() + "\"}";
                    GamePacket resp = GamePacket.response(
                            OpcodeRouter.MODULE_SYSTEM,
                            OpcodeRouter.CMD_AUTH_OR_RECONNECT,
                            packet.seqId(),
                            ack.getBytes(StandardCharsets.UTF_8));
                    DualStackFrameWriter.writeAndFlushPacket(channel, resp, codec, CompressionType.NONE);
                })
                .exceptionally(ex -> {
                    log.warn("Async first-packet authentication failed", ex);
                    writeError(
                            channel,
                            packet,
                            GatewayProtocolException.ERR_BACKEND_UNAVAILABLE,
                            "Session directory unavailable during authentication");
                    channel.close();
                    return null;
                });
    }

    private void handleRenewOrSwitchTenant(Channel channel, GameSession session, GamePacket packet) {
        if (!session.isAuthenticated()) {
            writeError(channel, packet, GatewayProtocolException.ERR_UNAUTHORIZED, "Not authenticated");
            return;
        }
        AuthPayload parsed = parseAuthPayload(packet.payload());
        sessionRegistry.renewOrSwitchTenant(session, parsed.accessToken())
                .thenAccept(ok -> {
                    if (!Boolean.TRUE.equals(ok)) {
                        writeError(
                                channel,
                                packet,
                                GatewayProtocolException.ERR_UNAUTHORIZED,
                                "Token renewal or switch-tenant rejected");
                        return;
                    }
                    VerifiedPrincipal p = session.getPrincipal();
                    String ack = "{\"status\":\"RENEWED\",\"userId\":" + p.userId()
                            + ",\"tenantId\":" + (p.tenantId() == null ? "null" : p.tenantId())
                            + ",\"expiresAt\":" + p.expiresAtEpochSeconds() + "}";
                    GamePacket resp = GamePacket.response(
                            OpcodeRouter.MODULE_SYSTEM,
                            OpcodeRouter.CMD_RENEW_OR_SWITCH_TENANT,
                            packet.seqId(),
                            ack.getBytes(StandardCharsets.UTF_8));
                    DualStackFrameWriter.writeAndFlushPacket(channel, resp, codec, CompressionType.NONE);
                })
                .exceptionally(ex -> {
                    log.warn("Async in-band token renewal failed", ex);
                    writeError(
                            channel,
                            packet,
                            GatewayProtocolException.ERR_BACKEND_UNAVAILABLE,
                            "Session directory unavailable during token renewal");
                    return null;
                });
    }

    private void handleHeartbeat(Channel channel, GameSession session, GamePacket packet) {
        if (session.isAuthenticated()) {
            GameSession.TokenLifecycleStatus status = session.evaluateTokenLifecycle(
                    Instant.now().getEpochSecond(),
                    config.getTokenExpiringRemindBeforeSeconds(),
                    config.getTokenExpiredGraceSeconds(),
                    codec);
            if (status == GameSession.TokenLifecycleStatus.EXPIRED_BEYOND_GRACE) {
                sessionRegistry.kickSessionById(
                        session.getSessionId(),
                        GatewayProtocolException.ERR_UNAUTHORIZED,
                        "Token expired");
                return;
            }
        }
        GamePacket pong = GamePacket.response(
                OpcodeRouter.MODULE_SYSTEM,
                OpcodeRouter.CMD_HEARTBEAT,
                packet.seqId(),
                packet.payload());
        DualStackFrameWriter.writeAndFlushPacket(channel, pong, codec, CompressionType.NONE);
    }

    private AuthPayload parseAuthPayload(byte[] payload) {
        if (payload == null || payload.length == 0) {
            return new AuthPayload("", "", 0L);
        }
        String raw = new String(payload, StandardCharsets.UTF_8).trim();
        if (raw.startsWith("{")) {
            try {
                JsonNode node = objectMapper.readTree(raw);
                String accessToken = textField(node, "accessToken");
                if (accessToken.isEmpty()) {
                    accessToken = textField(node, "token");
                }
                String reconnectToken = textField(node, "reconnectToken");
                long lastSeq = node.has("lastReceivedSeq") ? node.get("lastReceivedSeq").asLong(0L) : 0L;
                return new AuthPayload(accessToken, reconnectToken, lastSeq);
            } catch (Exception ignored) {
                // fallback to treating payload as raw JWT
            }
        }
        return new AuthPayload(raw, "", 0L);
    }

    private static String textField(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return (child != null && !child.isNull()) ? child.asText("").trim() : "";
    }

    @Override
    public void onDownstream(DownstreamEnvelope envelope) {
        if (envelope == null) {
            return;
        }
        switch (envelope.getType()) {
            case UNICAST_SESSION -> handleUnicastSession(envelope);
            case UNICAST_USER_ALL_DEVICES -> handleUnicastUserDevices(envelope);
            case MULTICAST -> handleMulticast(envelope);
            case BROADCAST -> handleBroadcast(envelope);
            case KICK_SESSION -> sessionRegistry.kickSessionById(
                    envelope.getTargetSessionId(),
                    GatewayProtocolException.ERR_KICKED_CONFLICT,
                    defaultReason(envelope.getReason(), "Kicked by backend server"));
            case KICK_USER_ALL_DEVICES -> {
                String reason = defaultReason(envelope.getReason(), "Kicked across all devices by backend");
                for (Long uid : envelope.getTargetUidsList()) {
                    if (uid != null) {
                        sessionRegistry.kickUserAllDevices(
                                uid, GatewayProtocolException.ERR_BANNED_REVOKED, reason);
                    }
                }
            }
            case BIND_ROOM -> handleBindRoom(envelope, true);
            case UNBIND_ROOM -> handleBindRoom(envelope, false);
            default -> log.warn("Ignored unrecognized DownstreamType: {}", envelope.getType());
        }
    }

    private void handleUnicastSession(DownstreamEnvelope env) {
        sessionRegistry.findBySessionId(env.getTargetSessionId()).ifPresent(session -> {
            GamePacket push = toDownstreamGamePacket(env);
            session.sendAndRecordPush(push, codec, push.compressionType(), System.currentTimeMillis());
        });
    }

    private void handleUnicastUserDevices(DownstreamEnvelope env) {
        List<GameSession> targets = collectTargetUserSessions(env.getTargetUidsList(), env.getTargetClientType());
        if (targets.isEmpty()) {
            return;
        }
        GamePacket push = toDownstreamGamePacket(env);
        long now = System.currentTimeMillis();
        for (GameSession session : targets) {
            session.sendAndRecordPush(push, codec, push.compressionType(), now);
        }
    }

    private void handleMulticast(DownstreamEnvelope env) {
        List<GameSession> targets = collectTargetUserSessions(env.getTargetUidsList(), env.getTargetClientType());
        if (targets.isEmpty()) {
            return;
        }
        GamePacket push = toDownstreamGamePacket(env);
        broadcaster.broadcastToSessions(push, push.compressionType(), targets, true);
    }

    private void handleBroadcast(DownstreamEnvelope env) {
        List<GameSession> authenticated = new ArrayList<>();
        for (GameSession s : sessionRegistry.getAllSessions()) {
            if (s.isAuthenticated()) {
                authenticated.add(s);
            }
        }
        if (!authenticated.isEmpty()) {
            GamePacket push = toDownstreamGamePacket(env);
            broadcaster.broadcastToSessions(push, push.compressionType(), authenticated, false);
        }
    }

    private void handleBindRoom(DownstreamEnvelope env, boolean bind) {
        String targetSessionId = env.getTargetSessionId();
        if (targetSessionId != null && !targetSessionId.isBlank()) {
            sessionRegistry.findBySessionId(targetSessionId).ifPresent(s -> {
                if (bind) {
                    s.bindRoom(env.getRoomNodeId());
                } else {
                    s.unbindRoom();
                }
            });
            return;
        }
        List<GameSession> targets = collectTargetUserSessions(env.getTargetUidsList(), env.getTargetClientType());
        for (GameSession s : targets) {
            if (bind) {
                s.bindRoom(env.getRoomNodeId());
            } else {
                s.unbindRoom();
            }
        }
    }

    private List<GameSession> collectTargetUserSessions(List<Long> targetUids, String targetClientType) {
        if (targetUids == null || targetUids.isEmpty()) {
            return List.of();
        }
        boolean filterClientType = targetClientType != null && !targetClientType.isBlank();
        List<GameSession> result = new ArrayList<>(targetUids.size());
        for (Long uid : targetUids) {
            if (uid == null) {
                continue;
            }
            if (filterClientType) {
                sessionRegistry.findByUserAndClientType(uid, targetClientType).ifPresent(result::add);
            } else {
                result.addAll(sessionRegistry.findUserSessions(uid));
            }
        }
        return result;
    }

    private static GamePacket toDownstreamGamePacket(DownstreamEnvelope env) {
        byte flags = (byte) (env.getFlags() & 0xFF);
        // 下行包头中的压缩位表示期望写出压缩格式；payload 字节为原始业务载荷
        byte[] body = env.getPayload() != null ? env.getPayload().toByteArray() : GamePacket.EMPTY_PAYLOAD;
        return new GamePacket(
                GamePacket.FRAME_TYPE_PUSH,
                env.getModuleId() & 0xFFFF,
                env.getCmdId() & 0xFFFF,
                env.getSeqId(),
                flags,
                body);
    }

    private void writeError(Channel channel, GamePacket req, int code, String message) {
        GamePacket err = GamePacket.errorResponse(req.moduleId(), req.cmdId(), req.seqId(), code, message);
        DualStackFrameWriter.writeAndFlushPacket(channel, err, codec, CompressionType.NONE);
    }

    private static String defaultReason(String reason, String fallback) {
        return (reason == null || reason.isBlank()) ? fallback : reason;
    }

    private record AuthPayload(String accessToken, String reconnectToken, long lastReceivedSeq) {
    }
}
