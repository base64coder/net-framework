package com.dtc.gateway.session;

import com.dtc.annotations.protocol.GameCmd;
import com.dtc.annotations.protocol.GameHandler;
import com.dtc.api.ChannelAttributes;
import com.dtc.api.spi.GatewayBinaryDispatcher;
import com.dtc.core.bootstrap.launcher.StartupHook;
import com.dtc.core.cluster.registry.ServiceDiscovery;
import com.dtc.core.cluster.registry.ServiceInstance;
import com.dtc.core.cluster.registry.ServiceListener;
import com.dtc.gateway.auth.GatewaySecurityConfig;
import com.dtc.gateway.auth.OidcJwtVerifier;
import com.dtc.gateway.broadcast.ZeroCopyBroadcaster;
import com.dtc.gateway.ioc.GatewayModule;
import com.dtc.gateway.protocol.CompressionType;
import com.dtc.gateway.protocol.DualStackFrameWriter;
import com.dtc.gateway.protocol.GamePacket;
import com.dtc.gateway.protocol.GamePacketCodec;
import com.dtc.gateway.protocol.GatewayProtocolException;
import com.dtc.gateway.proxy.GatewayBackendProxy;
import com.dtc.gateway.proxy.GatewayDispatcherImpl;
import com.dtc.net.cluster.rpc.proto.DownstreamEnvelope;
import com.dtc.net.cluster.rpc.proto.DownstreamType;
import com.dtc.net.cluster.rpc.proto.UpstreamEnvelope;
import com.dtc.net.cluster.rpc.stream.DownstreamEnvelopeHandler;
import com.dtc.net.cluster.rpc.stream.GatewayStreamTransport;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.TypeLiteral;
import com.google.protobuf.ByteString;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.lettuce.core.RedisFuture;
import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.async.RedisAsyncCommands;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.DefaultChannelId;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.util.ReferenceCountUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 验证多端分槽会话中心（同端两个 {@code APP} 自动顶号、跨端 {@code WEB + APP} 独立共存）、
 * {@code switch-tenant} 带内不断连热更新、全端封禁秒踢、60s 闪断环形滑窗补发重连，
 * 以及 {@link ZeroCopyBroadcaster} 向 50 个 {@link EmbeddedChannel} 扇出广播后 {@code baseBuf.refCnt() == 0} 零内存泄漏。
 */
class GameSessionMultiDeviceAndZeroCopyTest {

    private ECKey signingKey;
    private GatewaySecurityConfig config;
    private Injector injector;
    private GameSessionRegistry sessionRegistry;
    private GatewayDispatcherImpl dispatcher;
    private GamePacketCodec codec;

    @BeforeEach
    void setUp() throws Exception {
        signingKey = new ECKeyGenerator(Curve.P_256).keyID("iam-key-1").generate();
        config = new GatewaySecurityConfig()
                .setGateId("gate-test-1")
                .setJwtMode(GatewaySecurityConfig.JwtMode.PUBLIC_KEY)
                .setStaticPublicKey(new JWKSet(signingKey.toPublicJWK()).toString())
                .setReconnectWindowSeconds(60L)
                .addRawTokenWhitelistModule(3);

        injector = Guice.createInjector(
                new GatewayModule(config),
                new AbstractModule() {
                    @Override
                    protected void configure() {
                        bind(LocalEchoGameHandler.class).asEagerSingleton();
                    }
                });
        assertInstanceOf(GatewayDispatcherImpl.class, injector.getInstance(GatewayBinaryDispatcher.class));
        assertInstanceOf(OidcJwtVerifier.class, injector.getInstance(OidcJwtVerifier.class));

        sessionRegistry = injector.getInstance(GameSessionRegistry.class);
        dispatcher = injector.getInstance(GatewayDispatcherImpl.class);
        codec = sessionRegistry.getCodec();
    }

    @AfterEach
    void tearDown() {
        if (sessionRegistry != null) {
            sessionRegistry.shutdown();
        }
    }

    @Test
    void sameClientTypeKicksOldChannelWhileCrossClientTypesCoexistAndBanKicksAll() throws Exception {
        long uid = 880011L;
        EmbeddedChannel appChannel1 = newTestChannel();
        EmbeddedChannel webChannel = newTestChannel();
        EmbeddedChannel appChannel2 = newTestChannel();

        try {
            // 1. APP#1 与 WEB 依次登录 -> 跨端独立共存
            GameSession appSession1 = sessionRegistry.authenticate(
                    appChannel1, issueToken(uid, 100L, "APP", List.of("PLAYER"), Map.of("vipTier", 1), "j1", "s1"))
                    .join().orElseThrow();
            GameSession webSession = sessionRegistry.authenticate(
                    webChannel, issueToken(uid, 100L, "WEB", List.of("PLAYER"), Map.of("vipTier", 1), "j2", "s2"))
                    .join().orElseThrow();

            assertTrue(appChannel1.isActive());
            assertTrue(webChannel.isActive());
            assertEquals(2, sessionRegistry.findUserSessions(uid).size());

            // 2. 同端 APP#2 登录 -> 自动顶掉 APP#1（收到顶号错误帧并关连接），但 WEB 连接毫发无损！
            GameSession appSession2 = sessionRegistry.authenticate(
                    appChannel2, issueToken(uid, 100L, "APP", List.of("PLAYER"), Map.of("vipTier", 1), "j3", "s3"))
                    .join().orElseThrow();

            assertFalse(appChannel1.isActive(), "Previous APP channel must be closed upon same-clientType login");
            assertEquals(SessionState.CLOSED, appSession1.getState());
            GamePacket kickPacket = readAndDecodeTcpOutbound(appChannel1);
            assertNotNull(kickPacket, "Displaced channel must receive kick notification push frame");
            assertTrue(kickPacket.isError());
            assertTrue(new String(kickPacket.payload(), StandardCharsets.UTF_8)
                    .contains(String.valueOf(GatewayProtocolException.ERR_KICKED_CONFLICT)));

            assertTrue(webChannel.isActive(), "Cross-device WEB channel must remain online");
            assertTrue(appChannel2.isActive(), "New APP#2 channel must be online");
            assertEquals(appSession2.getSessionId(),
                    sessionRegistry.findByUserAndClientType(uid, "APP").orElseThrow().getSessionId());
            assertEquals(webSession.getSessionId(),
                    sessionRegistry.findByUserAndClientType(uid, "WEB").orElseThrow().getSessionId());

            // 3. 账号封禁触发全端秒级齐踢（APP#2 与 WEB 同时下线，且后续持旧 Token 拒绝重登）
            sessionRegistry.getSessionDirectory()
                    .banUserAllDevices(uid, Duration.ofMinutes(30), "Cheat detected")
                    .join();

            assertFalse(appChannel2.isActive(), "APP#2 must be kicked immediately on user ban");
            assertFalse(webChannel.isActive(), "WEB must be kicked immediately on user ban");
            assertTrue(sessionRegistry.findUserSessions(uid).isEmpty());
            drainAndReleaseAllOutbound(appChannel2);
            drainAndReleaseAllOutbound(webChannel);

            EmbeddedChannel retryChannel = newTestChannel();
            try {
                String retryToken = issueToken(uid, 100L, "APP", List.of("PLAYER"), Map.of(), "j4", "s4");
                assertTrue(sessionRegistry.authenticate(retryChannel, retryToken).join().isEmpty(),
                        "Banned user must be blocked from re-authenticating");
                drainAndReleaseAllOutbound(retryChannel);
            } finally {
                retryChannel.finishAndReleaseAll();
            }
        } finally {
            appChannel1.finishAndReleaseAll();
            webChannel.finishAndReleaseAll();
            appChannel2.finishAndReleaseAll();
        }
    }

    @Test
    void switchTenantHotReloadsPrincipalInBandAndReconnectReplaysSlidingWindowMissedPackets() throws Exception {
        long uid = 990022L;
        EmbeddedChannel ch1 = newTestChannel();
        ch1.attr(ChannelAttributes.CLIENT_ID).set("conn-1-orig");
        DualStackFrameWriter.markTcp(ch1);

        try {
            // 1. 通过 GatewayDispatcherImpl 发送 Module=1, Cmd=1 带内首包完成认证（绝不可覆写物理连接 CLIENT_ID）
            String initialToken = issueToken(
                    uid, 101L, "APP", List.of("MEMBER"), Map.of("vipTier", 1), "j-init", "s-init");
            dispatchPacket(ch1, GamePacket.request(1, 1, 1, initialToken.getBytes(StandardCharsets.UTF_8)));

            GamePacket authResp = readAndDecodeTcpOutbound(ch1);
            assertNotNull(authResp);
            assertFalse(authResp.isError());
            assertEquals("conn-1-orig", ch1.attr(ChannelAttributes.CLIENT_ID).get(),
                    "Authentication must never overwrite Netty physical connection CLIENT_ID");
            GameSession session = sessionRegistry.findByUserAndClientType(uid, "APP").orElseThrow();
            assertEquals(101L, session.getPrincipal().tenantId());
            String reconnectToken = session.getReconnectToken();

            // 2. Module=1, Cmd=2 执行 switch-tenant 热刷：不断连原子更新 tenantId=202, roles=[TENANT_ADMIN], vipTier=5
            String switchedTenantToken = issueToken(
                    uid, 202L, "APP", List.of("TENANT_ADMIN", "VIP"), Map.of("vipTier", 5), "j-sw", "s-init");
            dispatchPacket(ch1, GamePacket.request(1, 2, 2, switchedTenantToken.getBytes(StandardCharsets.UTF_8)));

            GamePacket renewResp = readAndDecodeTcpOutbound(ch1);
            assertNotNull(renewResp);
            assertFalse(renewResp.isError());
            assertTrue(ch1.isActive(), "Channel must stay connected during in-band switch-tenant");
            assertEquals(202L, session.getPrincipal().tenantId());
            assertEquals(Set.of("TENANT_ADMIN", "VIP"), session.getPrincipal().roles());
            assertEquals(5L, ((Number) session.getPrincipal().attributes().get("vipTier")).longValue());

            // 尝试用不同 uid 的令牌续期 -> 必须被拒绝且原会话保持 uid=990022L
            String attackerToken = issueToken(777777L, 303L, "APP", List.of("ADMIN"), Map.of(), "j-bad", "s-bad");
            dispatchPacket(ch1, GamePacket.request(1, 2, 3, attackerToken.getBytes(StandardCharsets.UTF_8)));
            GamePacket rejectResp = readAndDecodeTcpOutbound(ch1);
            assertNotNull(rejectResp);
            assertTrue(rejectResp.isError());
            assertEquals(uid, session.getUserId());

            // 3. 服务端在在线期推送 seq=1, seq=2
            long now = System.currentTimeMillis();
            session.sendAndRecordPush(
                    GamePacket.push(4, 200, 1, "frame-1".getBytes(StandardCharsets.UTF_8)),
                    codec, CompressionType.NONE, now);
            session.sendAndRecordPush(
                    GamePacket.push(4, 200, 2, "frame-2".getBytes(StandardCharsets.UTF_8)),
                    codec, CompressionType.NONE, now);
            assertEquals("frame-1", new String(readAndDecodeTcpOutbound(ch1).payload(), StandardCharsets.UTF_8));
            assertEquals("frame-2", new String(readAndDecodeTcpOutbound(ch1).payload(), StandardCharsets.UTF_8));

            // 4. 模拟网络闪断：ch1 关闭 -> 会话转入 DETACHED，期间房间服继续推送 seq=3, 4, 5 落入环形滑窗
            ch1.close().sync();
            sessionRegistry.onChannelInactive(ch1);
            assertEquals(SessionState.DETACHED, session.getState());

            session.sendAndRecordPush(
                    GamePacket.push(4, 200, 3, "missed-3".getBytes(StandardCharsets.UTF_8)),
                    codec, CompressionType.NONE, now + 500);
            session.sendAndRecordPush(
                    GamePacket.push(4, 200, 4, "missed-4".getBytes(StandardCharsets.UTF_8)),
                    codec, CompressionType.NONE, now + 800);
            session.sendAndRecordPush(
                    GamePacket.push(4, 200, 5, "missed-5".getBytes(StandardCharsets.UTF_8)),
                    codec, CompressionType.NONE, now + 1100);
            // 模拟房间服在玩家闪断期间发起 seqId=0 的 MULTICAST 多播：必须自动分配会话序号 seq=6 并记入滑窗！
            dispatcher.onDownstream(DownstreamEnvelope.newBuilder()
                    .setType(DownstreamType.MULTICAST)
                    .addTargetUids(uid)
                    .setModuleId(4)
                    .setCmdId(201)
                    .setSeqId(0)
                    .setPayload(ByteString.copyFromUtf8("missed-multicast-6"))
                    .build());

            // 5. 60s 内客户端新建 ch2，携带 reconnectToken + accessToken + lastReceivedSeq=2 重连
            EmbeddedChannel ch2 = newTestChannel();
            ch2.attr(ChannelAttributes.CLIENT_ID).set("conn-2-reconn");
            DualStackFrameWriter.markTcp(ch2);
            try {
                String reconnectJson = "{\"accessToken\":\"" + switchedTenantToken
                        + "\",\"reconnectToken\":\"" + reconnectToken
                        + "\",\"lastReceivedSeq\":2}";
                dispatchPacket(ch2, GamePacket.request(1, 1, 10, reconnectJson.getBytes(StandardCharsets.UTF_8)));

                assertEquals(SessionState.AUTHENTICATED, session.getState());
                assertEquals(ch2, session.getChannel());
                assertEquals("conn-2-reconn", ch2.attr(ChannelAttributes.CLIENT_ID).get(),
                        "Reconnect must never overwrite Netty physical connection CLIENT_ID");

                // 断言按序收到补发的 seq=3, 4, 5, 6 四条漏包（含 MULTICAST 包）+ 1 条 RECONNECTED 确认包！
                GamePacket replay3 = readAndDecodeTcpOutbound(ch2);
                GamePacket replay4 = readAndDecodeTcpOutbound(ch2);
                GamePacket replay5 = readAndDecodeTcpOutbound(ch2);
                GamePacket replay6 = readAndDecodeTcpOutbound(ch2);
                GamePacket reconnectAck = readAndDecodeTcpOutbound(ch2);

                assertEquals(3, replay3.seqId());
                assertEquals("missed-3", new String(replay3.payload(), StandardCharsets.UTF_8));
                assertEquals(4, replay4.seqId());
                assertEquals("missed-4", new String(replay4.payload(), StandardCharsets.UTF_8));
                assertEquals(5, replay5.seqId());
                assertEquals("missed-5", new String(replay5.payload(), StandardCharsets.UTF_8));
                assertEquals(6, replay6.seqId());
                assertEquals("missed-multicast-6", new String(replay6.payload(), StandardCharsets.UTF_8));
                assertNotNull(reconnectAck);
                assertTrue(new String(reconnectAck.payload(), StandardCharsets.UTF_8).contains("\"replayed\":4"));
            } finally {
                ch2.finishAndReleaseAll();
            }
        } finally {
            ch1.finishAndReleaseAll();
        }
    }

    @Test
    void zeroCopyBroadcasterFansOutTo50DualStackEmbeddedChannelsWithZeroRefCntLeak() {
        ZeroCopyBroadcaster broadcaster = injector.getInstance(ZeroCopyBroadcaster.class);
        List<EmbeddedChannel> channels = new ArrayList<>(50);

        for (int i = 0; i < 50; i++) {
            EmbeddedChannel ch = newTestChannel();
            if (i % 2 == 0) {
                DualStackFrameWriter.markTcp(ch);
            } else {
                DualStackFrameWriter.markWebSocket(ch);
            }
            channels.add(ch);
        }

        byte[] snapshotBody = ("{\"tick\":1024,\"entities\":\"" + "E".repeat(1024) + "\"}")
                .getBytes(StandardCharsets.UTF_8);
        GamePacket roomBroadcast = GamePacket.push(4, 301, 512,
                CompressionType.LZ4.applyToFlags((byte) 0), snapshotBody);

        ByteBuf baseBuf = broadcaster.encodeBaseBuffer(roomBroadcast, CompressionType.LZ4);
        assertEquals(1, baseBuf.refCnt(), "Freshly encoded baseBuf must have refCnt == 1");

        try {
            ZeroCopyBroadcaster.BroadcastReport report = broadcaster.fanOutChannelsAndRelease(baseBuf, channels);
            assertEquals(50, report.deliveredCount());
            assertEquals(0, report.skippedSlowOrInactiveCount());

            // 此时 baseBuf 自身初始引用已在 finally 中释放，50 个 EmbeddedChannel 共享同一份底层池化内存引用计数 = 50
            assertEquals(50, baseBuf.refCnt(),
                    "50 retainedDuplicate() slices in outbound queues must share underlying refCnt == 50");

            for (int i = 0; i < 50; i++) {
                EmbeddedChannel ch = channels.get(i);
                Object outbound = ch.readOutbound();
                assertNotNull(outbound);
                try {
                    ByteBuf wireSlice;
                    if (i % 2 == 0) {
                        wireSlice = assertInstanceOf(ByteBuf.class, outbound);
                    } else {
                        BinaryWebSocketFrame wsFrame = assertInstanceOf(BinaryWebSocketFrame.class, outbound);
                        wireSlice = wsFrame.content();
                    }
                    GamePacket decoded = codec.decode(wireSlice.slice(), true);
                    assertEquals(4, decoded.moduleId());
                    assertEquals(301, decoded.cmdId());
                    assertEquals(512, decoded.seqId());
                    assertArrayEquals(snapshotBody, decoded.payload());
                } finally {
                    ReferenceCountUtil.release(outbound);
                }
            }

            // 核心零泄漏断言：50 个通道出站释放完毕后，baseBuf.refCnt() 严格归 0！
            assertEquals(0, baseBuf.refCnt(), "baseBuf.refCnt() must strictly drop to 0 with zero memory leak");
        } finally {
            for (EmbeddedChannel ch : channels) {
                ch.finishAndReleaseAll();
            }
        }
    }

    @Test
    void localGameCmdAnnotationAndUpstreamDownstreamClusterBridgeWorkEndToEnd() throws Exception {
        // 1. 触发 StartupHook 自动从 Guice 容器扫描注册 @GameHandler / @GameCmd 处理器
        Set<StartupHook> hooks = injector.getInstance(Key.get(new TypeLiteral<Set<StartupHook>>() {
        }));
        assertFalse(hooks.isEmpty());
        hooks.forEach(StartupHook::onServerStartup);

        // 2. 注入模拟后端集群服务发现与双向流传输器
        GatewayBackendProxy proxy = injector.getInstance(GatewayBackendProxy.class);
        ServiceInstance matchNode = new ServiceInstance("match-1", "match-service", "10.0.0.11", 9103);
        ServiceInstance roomNode = new ServiceInstance("room-node-alpha", "room-service", "10.0.0.22", 9104);
        proxy.setServiceDiscovery(new StaticServiceDiscovery(Map.of(
                "match-service", List.of(matchNode),
                "room-service", List.of(roomNode)
        )));

        AtomicReference<UpstreamEnvelope> lastUpstream = new AtomicReference<>();
        AtomicReference<String> lastTargetAddr = new AtomicReference<>();
        GatewayStreamTransport mockTransport = new GatewayStreamTransport() {
            @Override
            public boolean sendUpstream(String targetHost, int targetPort, UpstreamEnvelope envelope) {
                lastTargetAddr.set(targetHost + ":" + targetPort);
                lastUpstream.set(envelope);
                return true;
            }

            @Override
            public void registerDownstreamHandler(DownstreamEnvelopeHandler handler) {
                // bound
            }
        };
        proxy.setStreamTransport(mockTransport);
        dispatcher.bindStreamTransport(mockTransport);

        EmbeddedChannel ch = newTestChannel();
        DualStackFrameWriter.markWebSocket(ch);
        try {
            long uid = 556677L;
            String jwt = issueToken(uid, 900L, "WEB", List.of("PLAYER"), Map.of("vipTier", 4), "j-55", "s-55");
            dispatchPacket(ch, GamePacket.request(1, 1, 1, jwt.getBytes(StandardCharsets.UTF_8)));
            drainAndReleaseAllOutbound(ch);

            // 调用本地 @GameCmd(module=99, cmd=1)
            dispatchPacket(ch, GamePacket.request(99, 1, 2, "hello-local".getBytes(StandardCharsets.UTF_8)));
            BinaryWebSocketFrame localWsResp = ch.readOutbound();
            assertNotNull(localWsResp);
            try {
                GamePacket decodedLocal = codec.decode(localWsResp.content(), true);
                assertEquals("ECHO:hello-local", new String(decodedLocal.payload(), StandardCharsets.UTF_8));
            } finally {
                localWsResp.release();
            }

            // 调用无状态匹配服 (module=3，位于 rawTokenWhitelistModules 白名单中) -> 验证同构身份头与 rawAccessToken 透传
            dispatchPacket(ch, GamePacket.request(3, 10, 3, new byte[]{1, 2, 3}));
            assertEquals("10.0.0.11:9103", lastTargetAddr.get());
            UpstreamEnvelope matchEnv = lastUpstream.get();
            assertNotNull(matchEnv);
            assertEquals(uid, matchEnv.getUserId());
            assertEquals(900L, matchEnv.getTenantId());
            assertEquals("WEB", matchEnv.getClientType());
            assertEquals(jwt, matchEnv.getRawAccessToken(), "Whitelisted module 3 must include rawAccessToken");

            // 后端下发 BIND_ROOM 粘性绑定 room-node-alpha，随后 module=4 请求定向直投 10.0.0.22:9104（且不带 rawAccessToken）
            GameSession session = sessionRegistry.findByUserAndClientType(uid, "WEB").orElseThrow();
            dispatcher.onDownstream(DownstreamEnvelope.newBuilder()
                    .setType(DownstreamType.BIND_ROOM)
                    .setTargetSessionId(session.getSessionId())
                    .setRoomNodeId("room-node-alpha")
                    .build());
            assertEquals(SessionState.BOUND_ROOM, session.getState());
            assertEquals("room-node-alpha", session.getBoundRoomNodeId());

            dispatchPacket(ch, GamePacket.request(4, 55, 4, new byte[]{9, 9}));
            assertEquals("10.0.0.22:9104", lastTargetAddr.get());
            assertEquals("", lastUpstream.get().getRawAccessToken(), "Non-whitelisted module 4 must strip raw JWT");

            // 后端下发 MULTICAST 零拷贝推送
            dispatcher.onDownstream(DownstreamEnvelope.newBuilder()
                    .setType(DownstreamType.MULTICAST)
                    .addTargetUids(uid)
                    .setModuleId(4)
                    .setCmdId(88)
                    .setSeqId(700)
                    .setPayload(ByteString.copyFromUtf8("room-state-sync"))
                    .build());
            BinaryWebSocketFrame pushedWs = ch.readOutbound();
            assertNotNull(pushedWs);
            try {
                GamePacket pushedPkt = codec.decode(pushedWs.content(), true);
                assertTrue(pushedPkt.isPush());
                assertEquals(700, pushedPkt.seqId());
                assertEquals("room-state-sync", new String(pushedPkt.payload(), StandardCharsets.UTF_8));
            } finally {
                pushedWs.release();
            }

            // 后端再次下发 seqId=0（未编号）且开启 LZ4 压缩的 MULTICAST -> 自动按会话递增为 seq=701 并零拷贝共享压缩体写出
            dispatcher.onDownstream(DownstreamEnvelope.newBuilder()
                    .setType(DownstreamType.MULTICAST)
                    .addTargetUids(uid)
                    .setModuleId(4)
                    .setCmdId(89)
                    .setSeqId(0)
                    .setFlags(CompressionType.LZ4.getCode())
                    .setPayload(ByteString.copyFromUtf8("multicast-seq-aligned"))
                    .build());
            BinaryWebSocketFrame autoSeqWs = ch.readOutbound();
            assertNotNull(autoSeqWs);
            try {
                GamePacket autoSeqPkt = codec.decode(autoSeqWs.content(), true);
                assertTrue(autoSeqPkt.isPush());
                assertEquals(701, autoSeqPkt.seqId());
                assertEquals("multicast-seq-aligned", new String(autoSeqPkt.payload(), StandardCharsets.UTF_8));
            } finally {
                autoSeqWs.release();
                assertEquals(0, autoSeqWs.refCnt());
            }

            // 模拟后端流传输器突发未捕获异常 -> GatewayDispatcherImpl 必须拦截并回写 0x10 二进制错误帧（严禁逃逸串协议）
            proxy.setStreamTransport(new GatewayStreamTransport() {
                @Override
                public boolean sendUpstream(String targetHost, int targetPort, UpstreamEnvelope envelope) {
                    throw new IllegalStateException("Simulated gRPC stream crash");
                }

                @Override
                public void registerDownstreamHandler(DownstreamEnvelopeHandler handler) {
                }
            });
            dispatchPacket(ch, GamePacket.request(4, 56, 5, new byte[]{7}));
            BinaryWebSocketFrame errWs = ch.readOutbound();
            assertNotNull(errWs);
            try {
                GamePacket errPkt = codec.decode(errWs.content(), true);
                assertTrue(errPkt.isError());
                assertTrue(new String(errPkt.payload(), StandardCharsets.UTF_8)
                        .contains(String.valueOf(GatewayProtocolException.ERR_BACKEND_UNAVAILABLE)));
            } finally {
                errWs.release();
            }
        } finally {
            ch.finishAndReleaseAll();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisSessionDirectoryExecutesAtomicLuaSwapAndPubSubBanKick() {
        RedisAsyncCommands<String, String> asyncMock = Mockito.mock(RedisAsyncCommands.class);
        RedisSessionDirectory redisDir = new RedisSessionDirectory(asyncMock, null, "iam:revocation:events");

        String oldEntryJson = "{\"userId\":1001,\"clientType\":\"APP\",\"gateId\":\"gate-old\","
                + "\"sessionId\":\"gs_old_1\",\"jti\":\"j0\",\"sid\":\"s0\",\"loginAtEpochMs\":100}";
        RedisFuture<String> luaSwapFuture = mockCompletedRedisFuture(oldEntryJson);
        when(asyncMock.<String>eval(eq(RedisSessionDirectory.LUA_REGISTER_AND_SWAP), eq(ScriptOutputType.VALUE),
                any(String[].class), anyString(), anyString(), anyString()))
                .thenReturn(luaSwapFuture);

        SessionDirectory.SessionSlotEntry newEntry = new SessionDirectory.SessionSlotEntry(
                1001L, "APP", "gate-new", "gs_new_2", "j1", "s1", 200L);
        SessionDirectory.SessionSlotEntry displaced = redisDir.registerAndSwapSlot(newEntry).join().orElseThrow();
        assertEquals("gs_old_1", displaced.sessionId());
        assertEquals("gate-old", displaced.gateId());

        // 验证收到 IAM PubSub JSON 封禁事件后，本地零阻塞黑名单缓存与订阅监听器秒级同步
        AtomicReference<SessionDirectory.KickEvent> receivedKick = new AtomicReference<>();
        redisDir.subscribeKickEvents(receivedKick::set);
        redisDir.handleIncomingPubSubMessage(
                "{\"type\":\"BAN\",\"uid\":1001,\"jti\":\"j1\",\"reason\":\"Account suspended\"}");

        assertTrue(redisDir.isRevokedOrBannedLocalCache(1001L, "x", "y"));
        assertTrue(redisDir.isRevokedOrBannedLocalCache(9999L, "j1", "y"));
        assertNotNull(receivedKick.get());
        assertEquals(SessionDirectory.KickScope.ALL_USER_DEVICES, receivedKick.get().scope());
        assertEquals(1001L, receivedKick.get().userId());
    }

    @GameHandler
    public static class LocalEchoGameHandler {
        @GameCmd(module = 99, cmd = 1, description = "Local gateway echo")
        public byte[] echo(byte[] payload) {
            return ("ECHO:" + new String(payload, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
        }
    }

    private static final class StaticServiceDiscovery implements ServiceDiscovery {
        private final Map<String, List<ServiceInstance>> map;

        private StaticServiceDiscovery(Map<String, List<ServiceInstance>> map) {
            this.map = map;
        }

        @Override
        public CompletableFuture<List<ServiceInstance>> getInstances(String serviceName) {
            return CompletableFuture.completedFuture(map.getOrDefault(serviceName, List.of()));
        }

        @Override
        public CompletableFuture<List<String>> getServices() {
            return CompletableFuture.completedFuture(List.copyOf(map.keySet()));
        }

        @Override
        public void subscribe(String serviceName, ServiceListener listener) {
        }

        @Override
        public void unsubscribe(String serviceName, ServiceListener listener) {
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> RedisFuture<T> mockCompletedRedisFuture(T value) {
        RedisFuture<T> future = Mockito.mock(RedisFuture.class);
        when(future.toCompletableFuture()).thenReturn(CompletableFuture.completedFuture(value));
        return future;
    }

    private static EmbeddedChannel newTestChannel() {
        return new EmbeddedChannel(DefaultChannelId.newInstance(), new ChannelInboundHandlerAdapter());
    }

    private void dispatchPacket(EmbeddedChannel channel, GamePacket packet) {
        ChannelHandlerContext ctx = channel.pipeline().firstContext();
        if (ctx == null) {
            channel.pipeline().addLast("noop", new ChannelInboundHandlerAdapter());
            ctx = channel.pipeline().firstContext();
        }
        ByteBuf frame = codec.encode(channel.alloc(), packet, packet.compressionType());
        try {
            assertTrue(dispatcher.tryDispatch(ctx,
                    DualStackFrameWriter.isWebSocketChannel(channel) ? "websocket" : "tcp",
                    frame));
        } finally {
            frame.release();
            assertEquals(0, frame.refCnt());
        }
    }

    private GamePacket readAndDecodeTcpOutbound(EmbeddedChannel channel) {
        ByteBuf buf = channel.readOutbound();
        if (buf == null) {
            return null;
        }
        try {
            return codec.decode(buf, true);
        } finally {
            buf.release();
            assertEquals(0, buf.refCnt());
        }
    }

    private static void drainAndReleaseAllOutbound(EmbeddedChannel channel) {
        Object msg;
        while ((msg = channel.readOutbound()) != null) {
            ReferenceCountUtil.release(msg);
        }
    }

    private String issueToken(
            long uid,
            Long tenantId,
            String clientType,
            List<String> roles,
            Map<String, Object> attrs,
            String jti,
            String sid) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(String.valueOf(uid))
                .jwtID(jti)
                .expirationTime(Date.from(Instant.now().plusSeconds(900)))
                .claim("tenantId", tenantId)
                .claim("orgIds", List.of(1L, 2L))
                .claim("appCode", "cinaval-arena")
                .claim("roles", roles)
                .claim("perms", List.of("game:play"))
                .claim("attrs", attrs)
                .claim("clientType", clientType)
                .claim("sid", sid)
                .build();
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(signingKey.getKeyID()).build(),
                claims);
        jwt.sign(new ECDSASigner(signingKey));
        return jwt.serialize();
    }
}
