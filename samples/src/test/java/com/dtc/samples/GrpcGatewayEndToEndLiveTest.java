package com.dtc.samples;

import com.dtc.core.cluster.registry.ServiceInstance;
import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.messaging.handler.TcpMessageHandler;
import com.dtc.core.messaging.handler.WebSocketMessageHandler;
import com.dtc.core.network.exception.GlobalExceptionHandler;
import com.dtc.core.network.exception.NetworkMessageExceptionSupport;
import com.dtc.core.network.i18n.I18nMessageHandler;
import com.dtc.core.network.response.ApiResponseConverter;
import com.dtc.core.network.response.ResponseEnvelopeSupport;
import com.dtc.framework.context.MessageSource;
import com.dtc.framework.context.support.ResourceBundleMessageSource;
import com.dtc.gateway.auth.GatewaySecurityConfig;
import com.dtc.gateway.ioc.GatewayModule;
import com.dtc.gateway.protocol.CompressionType;
import com.dtc.gateway.protocol.GamePacket;
import com.dtc.gateway.protocol.GamePacketCodec;
import com.dtc.gateway.proxy.GatewayBackendProxy;
import com.dtc.gateway.router.OpcodeRouter;
import com.dtc.gateway.session.GameSession;
import com.dtc.gateway.session.GameSessionRegistry;
import com.dtc.gateway.session.InMemorySessionDirectory;
import com.dtc.gateway.session.SessionDirectory;
import com.dtc.net.cluster.discovery.InMemoryServiceRegistry;
import com.dtc.net.cluster.loadbalance.ConsistentHashLoadBalancer;
import com.dtc.net.cluster.loadbalance.RoundRobinLoadBalancer;
import com.dtc.net.cluster.rpc.ClusterGrpcModule;
import com.dtc.net.cluster.rpc.proto.UpstreamEnvelope;
import com.dtc.net.cluster.rpc.stream.GrpcGatewayStreamClient;
import com.dtc.samples.backend.MockLobbyGrpcServer;
import com.dtc.samples.backend.MockRoomGrpcServer;
import com.dtc.tcp.TcpPipelineContributor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Scopes;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.UnpooledByteBufAllocator;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketFrame;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 全栈端到端联调实测（零外部中间件：{@link InMemoryServiceRegistry} + {@link InMemorySessionDirectory} + 动态 {@code ES256} JWK）
 * <ul>
 *     <li>TCP 玩家 A（{@code EmbeddedChannel} + 4B 长度头管线）与 WebSocket 二进制玩家 B（{@code EmbeddedChannel} + {@code BinaryWebSocketFrame}）双栈同台；</li>
 *     <li>Step 1：{@code Type=0x10, Module=1, Cmd=1} 首包携 {@code Cinaval IAM} 同构 {@code ES256} JWT 登录验签与多端会话落盘；</li>
 *     <li>Step 2：{@code Module=2} 无状态大厅请求零反序列化透传至 {@link MockLobbyGrpcServer} 并回包；</li>
 *     <li>Step 3：2 台有状态房间服并行注册，双玩家进入同一房间桌台（{@code Module=4}），验证 {@code BIND_ROOM} 粘性锁定 + {@code MULTICAST} 零拷贝扇出使 TCP 与 WebSocket 双玩家同时收到同构二进制广播帧。</li>
 * </ul>
 */
class GrpcGatewayEndToEndLiveTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void fullStackTcpAndWebSocketPlayersShouldLoginQueryLobbyJoinStickyRoomAndReceiveZeroCopyMulticast() throws Exception {
        // 1. 本地动态生成 Cinaval IAM 同构 ES256 (EC P-256) JWK 密钥对
        ECKey ecJwk = new ECKeyGenerator(Curve.P_256)
                .keyUse(KeyUse.SIGNATURE)
                .keyID("cinaval-iam-es256-k1")
                .algorithm(JWSAlgorithm.ES256)
                .generate();
        String publicJwksJson = new JWKSet(ecJwk.toPublicJWK()).toString();

        GatewaySecurityConfig securityConfig = new GatewaySecurityConfig()
                .setGateId("gate-e2e-01")
                .setJwtMode(GatewaySecurityConfig.JwtMode.PUBLIC_KEY)
                .setStaticPublicKey(publicJwksJson)
                .setExpectedIssuer("https://iam.cinaval.com")
                .setExpectedAudience("cinaval-game-gateway")
                .setFirstPacketAuthTimeoutMillis(10_000L);

        Injector injector = Guice.createInjector(
                new ClusterGrpcModule(),
                new GatewayModule(securityConfig),
                new CoreMessagingTestModule()
        );

        InMemoryServiceRegistry serviceRegistry = injector.getInstance(InMemoryServiceRegistry.class);
        SessionDirectory sessionDirectory = injector.getInstance(SessionDirectory.class);
        assertInstanceOf(InMemorySessionDirectory.class, sessionDirectory);

        GatewayBackendProxy backendProxy = injector.getInstance(GatewayBackendProxy.class);
        ConsistentHashLoadBalancer consistentHashLb = new ConsistentHashLoadBalancer(160);
        backendProxy.setLoadBalancer(consistentHashLb);

        GameSessionRegistry sessionRegistry = injector.getInstance(GameSessionRegistry.class);
        TcpMessageHandler tcpMessageHandler = injector.getInstance(TcpMessageHandler.class);
        WebSocketMessageHandler wsMessageHandler = injector.getInstance(WebSocketMessageHandler.class);
        GrpcGatewayStreamClient streamClient = injector.getInstance(GrpcGatewayStreamClient.class);
        GamePacketCodec codec = sessionRegistry.getCodec();

        // 2. 启动 1 台无状态大厅 gRPC 服 + 2 台有状态房间 gRPC 服并注册到 InMemoryServiceRegistry
        try (MockLobbyGrpcServer lobbyServer = new MockLobbyGrpcServer("lobby-node-1", serviceRegistry).start(0);
             MockRoomGrpcServer roomServer1 = new MockRoomGrpcServer("room-node-1", serviceRegistry).start(0);
             MockRoomGrpcServer roomServer2 = new MockRoomGrpcServer("room-node-2", serviceRegistry).start(0);
             GrpcGatewayStreamClient ignoredClient = streamClient) {

            List<ServiceInstance> roomInstances = serviceRegistry.getInstances(MockRoomGrpcServer.SERVICE_NAME).join();
            assertEquals(2, roomInstances.size(), "Both stateful room servers must be active in InMemoryServiceRegistry");

            // 选取在一致性哈希环上路由至同一初始房间节点的两个玩家 UID，以便共同进房并验证后续 BIND_ROOM 粘性锁定
            long playerAUid = 10001L;
            ServiceInstance initialTargetNode = consistentHashLb.select(roomInstances, String.valueOf(playerAUid));
            assertNotNull(initialTargetNode);
            long playerBUid = 10002L;
            while (!initialTargetNode.getServiceId()
                    .equals(consistentHashLb.select(roomInstances, String.valueOf(playerBUid)).getServiceId())) {
                playerBUid++;
            }

            MockRoomGrpcServer expectedRoomServer = initialTargetNode.getServiceId().equals(roomServer1.getRoomNodeId())
                    ? roomServer1
                    : roomServer2;
            MockRoomGrpcServer untouchedRoomServer = (expectedRoomServer == roomServer1) ? roomServer2 : roomServer1;

            // 3. 构建 TCP 玩家 A 与 WebSocket 二进制玩家 B 的 EmbeddedChannel
            EmbeddedChannel tcpPlayerAChannel = createTcpPlayerChannel(tcpMessageHandler);
            EmbeddedChannel tcpClientDecoder = new EmbeddedChannel(
                    new LengthFieldBasedFrameDecoder(1024 * 1024, 0, 4, 0, 4));
            EmbeddedChannel wsPlayerBChannel = createWebSocketPlayerChannel(wsMessageHandler);

            try {
                // =========================================================================
                // (1) 发送 Type=0x10, Module=1, Cmd=1 首包携 Cinaval IAM 同构 ES256 JWT 完成双玩家登录
                // =========================================================================
                String jwtPlayerA = signCinavalEs256Jwt(ecJwk, playerAUid, 8801L, "APP", List.of("PLAYER", "VIP"));
                String jwtPlayerB = signCinavalEs256Jwt(ecJwk, playerBUid, 8801L, "WEB", List.of("PLAYER"));

                sendTcpPacket(tcpPlayerAChannel, codec, GamePacket.request(
                        OpcodeRouter.MODULE_SYSTEM,
                        OpcodeRouter.CMD_AUTH_OR_RECONNECT,
                        1,
                        jwtPlayerA.getBytes(StandardCharsets.UTF_8)));

                sendWebSocketBinaryPacket(wsPlayerBChannel, codec, GamePacket.request(
                        OpcodeRouter.MODULE_SYSTEM,
                        OpcodeRouter.CMD_AUTH_OR_RECONNECT,
                        1,
                        ("{\"accessToken\":\"" + jwtPlayerB + "\"}").getBytes(StandardCharsets.UTF_8)));

                GamePacket authRespA = awaitTcpOutboundPacket(tcpPlayerAChannel, tcpClientDecoder, codec,
                        p -> p.moduleId() == OpcodeRouter.MODULE_SYSTEM && p.cmdId() == OpcodeRouter.CMD_AUTH_OR_RECONNECT);
                GamePacket authRespB = awaitWsOutboundPacket(wsPlayerBChannel, codec,
                        p -> p.moduleId() == OpcodeRouter.MODULE_SYSTEM && p.cmdId() == OpcodeRouter.CMD_AUTH_OR_RECONNECT);

                assertFalse(authRespA.isError());
                assertFalse(authRespB.isError());
                JsonNode authJsonA = MAPPER.readTree(authRespA.payload());
                JsonNode authJsonB = MAPPER.readTree(authRespB.payload());
                assertEquals("AUTHENTICATED", authJsonA.get("status").asText());
                assertEquals(playerAUid, authJsonA.get("userId").asLong());
                assertEquals("APP", authJsonA.get("clientType").asText());
                assertEquals("AUTHENTICATED", authJsonB.get("status").asText());
                assertEquals(playerBUid, authJsonB.get("userId").asLong());
                assertEquals("WEB", authJsonB.get("clientType").asText());

                assertTrue(sessionDirectory.getUserSlots(playerAUid).join().containsKey("APP"));
                assertTrue(sessionDirectory.getUserSlots(playerBUid).join().containsKey("WEB"));

                // =========================================================================
                // (2) 发送无状态大厅请求 (Module=2)，验证网关零反序列化透传至大厅服并返回响应
                // =========================================================================
                byte[] opaqueBinaryLobbyPayload = new byte[]{0x0A, 0x04, 0x74, 0x65, 0x73, 0x74, (byte) 0xFE};
                sendTcpPacket(tcpPlayerAChannel, codec, GamePacket.request(
                        MockLobbyGrpcServer.MODULE_LOBBY,
                        MockLobbyGrpcServer.CMD_QUERY_PROFILE_BALANCE,
                        2,
                        opaqueBinaryLobbyPayload));

                sendWebSocketBinaryPacket(wsPlayerBChannel, codec, GamePacket.request(
                        MockLobbyGrpcServer.MODULE_LOBBY,
                        MockLobbyGrpcServer.CMD_QUICK_MATCH,
                        2,
                        new byte[]{0x01, 0x02}));

                GamePacket lobbyRespA = awaitTcpOutboundPacket(tcpPlayerAChannel, tcpClientDecoder, codec,
                        p -> p.moduleId() == MockLobbyGrpcServer.MODULE_LOBBY
                                && p.cmdId() == MockLobbyGrpcServer.CMD_RESP_PROFILE_BALANCE);
                GamePacket lobbyRespB = awaitWsOutboundPacket(wsPlayerBChannel, codec,
                        p -> p.moduleId() == MockLobbyGrpcServer.MODULE_LOBBY
                                && p.cmdId() == MockLobbyGrpcServer.CMD_RESP_QUICK_MATCH);

                assertEquals(GamePacket.FRAME_TYPE_PUSH, lobbyRespA.frameType());
                assertEquals(50000, MAPPER.readTree(lobbyRespA.payload()).get("coins").asInt());
                assertEquals("table-88", MAPPER.readTree(lobbyRespB.payload()).get("matchedTableId").asText());

                assertEquals(2, lobbyServer.getReceivedEnvelopes().size());
                UpstreamEnvelope forwardedA = lobbyServer.getReceivedEnvelopes().stream()
                        .filter(e -> e.getUserId() == playerAUid)
                        .findFirst()
                        .orElseThrow();
                assertArrayEquals(opaqueBinaryLobbyPayload, forwardedA.getPayload().toByteArray(),
                        "Gateway must forward raw binary payload bytes without deserializing/mutating them");
                assertEquals(8801L, forwardedA.getTenantId());
                assertEquals("cinaval-game", forwardedA.getAppCode());
                assertEquals("APP", forwardedA.getClientType());
                assertTrue(forwardedA.getRolesList().contains("VIP"));
                assertEquals("", forwardedA.getRawAccessToken(), "Non-whitelisted module must strip rawAccessToken");

                // =========================================================================
                // (3) 双玩家加入同一房间服 (Module=4)，验证 BIND_ROOM 粘性绑定 + MULTICAST 零拷贝双栈广播
                // =========================================================================
                byte[] joinTablePayload = "table-88".getBytes(StandardCharsets.UTF_8);
                sendTcpPacket(tcpPlayerAChannel, codec, GamePacket.request(
                        MockRoomGrpcServer.MODULE_ROOM,
                        MockRoomGrpcServer.CMD_JOIN_ROOM,
                        3,
                        joinTablePayload));

                GamePacket joinAckA = awaitTcpOutboundPacket(tcpPlayerAChannel, tcpClientDecoder, codec,
                        p -> p.moduleId() == MockRoomGrpcServer.MODULE_ROOM
                                && p.cmdId() == MockRoomGrpcServer.CMD_PUSH_JOIN_ACK);
                assertEquals(expectedRoomServer.getRoomNodeId(),
                        MAPPER.readTree(joinAckA.payload()).get("roomNodeId").asText());

                sendWebSocketBinaryPacket(wsPlayerBChannel, codec, GamePacket.request(
                        MockRoomGrpcServer.MODULE_ROOM,
                        MockRoomGrpcServer.CMD_JOIN_ROOM,
                        3,
                        joinTablePayload));

                // 双玩家同时收到房间服 MULTICAST 触发的 ZeroCopyBroadcaster 二进制扇出广播帧 (Cmd=200)
                GamePacket multicastToTcpA = awaitTcpOutboundPacket(tcpPlayerAChannel, tcpClientDecoder, codec,
                        p -> p.moduleId() == MockRoomGrpcServer.MODULE_ROOM
                                && p.cmdId() == MockRoomGrpcServer.CMD_PUSH_ROOM_SNAPSHOT);
                GamePacket multicastToWsB = awaitWsOutboundPacket(wsPlayerBChannel, codec,
                        p -> p.moduleId() == MockRoomGrpcServer.MODULE_ROOM
                                && p.cmdId() == MockRoomGrpcServer.CMD_PUSH_ROOM_SNAPSHOT);

                assertEquals(GamePacket.FRAME_TYPE_PUSH, multicastToTcpA.frameType());
                assertEquals(GamePacket.FRAME_TYPE_PUSH, multicastToWsB.frameType());
                assertArrayEquals(multicastToTcpA.payload(), multicastToWsB.payload(),
                        "TCP Player A and WebSocket Player B must receive byte-identical zero-copy broadcast payload");
                JsonNode tableReadyJson = MAPPER.readTree(multicastToTcpA.payload());
                assertEquals("TABLE_READY", tableReadyJson.get("event").asText());
                assertEquals("table-88", tableReadyJson.get("tableId").asText());

                // 校验网关内存会话已完成 BIND_ROOM 粘性节点绑定
                GameSession sessionA = sessionRegistry.findByChannel(tcpPlayerAChannel).orElseThrow();
                GameSession sessionB = sessionRegistry.findByChannel(wsPlayerBChannel).orElseThrow();
                assertEquals(expectedRoomServer.getRoomNodeId(), sessionA.getBoundRoomNodeId());
                assertEquals(expectedRoomServer.getRoomNodeId(), sessionB.getBoundRoomNodeId());

                // 切换负载均衡器为普通 RoundRobin，连续发送房间内战斗指令，验证 100% 粘性直投已绑定房间节点而非轮询漂移
                backendProxy.setLoadBalancer(new RoundRobinLoadBalancer());
                sendTcpPacket(tcpPlayerAChannel, codec, GamePacket.request(
                        MockRoomGrpcServer.MODULE_ROOM,
                        MockRoomGrpcServer.CMD_ROOM_ACTION,
                        4,
                        "PLAY_ACE_SPADE".getBytes(StandardCharsets.UTF_8)));

                GamePacket firstSyncA = awaitTcpOutboundPacket(tcpPlayerAChannel, tcpClientDecoder, codec,
                        p -> p.moduleId() == MockRoomGrpcServer.MODULE_ROOM
                                && p.cmdId() == MockRoomGrpcServer.CMD_PUSH_ROOM_ACTION_SYNC
                                && new String(p.payload(), StandardCharsets.UTF_8).contains("PLAY_ACE_SPADE"));
                GamePacket firstSyncB = awaitWsOutboundPacket(wsPlayerBChannel, codec,
                        p -> p.moduleId() == MockRoomGrpcServer.MODULE_ROOM
                                && p.cmdId() == MockRoomGrpcServer.CMD_PUSH_ROOM_ACTION_SYNC
                                && new String(p.payload(), StandardCharsets.UTF_8).contains("PLAY_ACE_SPADE"));
                assertNotNull(firstSyncA);
                assertNotNull(firstSyncB);

                sendWebSocketBinaryPacket(wsPlayerBChannel, codec, GamePacket.request(
                        MockRoomGrpcServer.MODULE_ROOM,
                        MockRoomGrpcServer.CMD_ROOM_ACTION,
                        4,
                        "CALL_DOUBLE".getBytes(StandardCharsets.UTF_8)));

                GamePacket secondSyncA = awaitTcpOutboundPacket(tcpPlayerAChannel, tcpClientDecoder, codec,
                        p -> p.moduleId() == MockRoomGrpcServer.MODULE_ROOM
                                && p.cmdId() == MockRoomGrpcServer.CMD_PUSH_ROOM_ACTION_SYNC
                                && new String(p.payload(), StandardCharsets.UTF_8).contains("CALL_DOUBLE"));
                GamePacket secondSyncB = awaitWsOutboundPacket(wsPlayerBChannel, codec,
                        p -> p.moduleId() == MockRoomGrpcServer.MODULE_ROOM
                                && p.cmdId() == MockRoomGrpcServer.CMD_PUSH_ROOM_ACTION_SYNC
                                && new String(p.payload(), StandardCharsets.UTF_8).contains("CALL_DOUBLE"));
                assertNotNull(secondSyncA);
                assertNotNull(secondSyncB);
                assertEquals(0, untouchedRoomServer.getReceivedEnvelopes().size(),
                        "Sticky BIND_ROOM routing must keep 100% of stateful room packets on the bound room node");
                assertEquals(4, expectedRoomServer.getReceivedEnvelopes().size());
            } finally {
                drainAndFinish(tcpPlayerAChannel);
                drainAndFinish(tcpClientDecoder);
                drainAndFinish(wsPlayerBChannel);
            }
        }
    }

    @Test
    void sampleProtocolHandlersShouldScanAndInvokeCleanly() throws Exception {
        Injector injector = Guice.createInjector(new CoreMessagingTestModule());
        MessageHandlerRegistry registry = injector.getInstance(MessageHandlerRegistry.class);
        registry.scanAndRegister(injector, "com.dtc.samples.handler");

        EmbeddedChannel ch = new EmbeddedChannel();
        try {
            ChannelHandlerContext ctx = ch.pipeline().firstContext();
            MessageHandlerRegistry.HandlerMethod tcpPing = registry.findHandler("TCP", "ping");
            assertNotNull(tcpPing);
            assertEquals("pong", tcpPing.invoke(ctx, "ping"));

            MessageHandlerRegistry.HandlerMethod wsChat = registry.findHandler("WebSocket", "chat:hello");
            assertNotNull(wsChat);
            assertEquals("ws-chat:hello", wsChat.invoke(ctx, "chat:hello"));

            MessageHandlerRegistry.HandlerMethod mqttTelemetry =
                    registry.findMqttHandler("PUBLISH", "game/telemetry");
            assertNotNull(mqttTelemetry);
            assertEquals("ACK:game/telemetry={\"fps\":60}",
                    mqttTelemetry.invoke(ctx, "game/telemetry", "{\"fps\":60}"));
        } finally {
            drainAndFinish(ch);
        }
    }

    private static String signCinavalEs256Jwt(
            ECKey signingKey,
            long userId,
            long tenantId,
            String clientType,
            List<String> roles) throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer("https://iam.cinaval.com")
                .audience("cinaval-game-gateway")
                .subject(String.valueOf(userId))
                .jwtID("jti-" + UUID.randomUUID())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(1800)))
                .claim("tenantId", tenantId)
                .claim("orgIds", List.of(101L, 102L))
                .claim("appCode", "cinaval-game")
                .claim("roles", roles)
                .claim("perms", List.of("opcode:2:*", "opcode:4:*"))
                .claim("attrs", Map.of("vipTier", 3, "region", "ap-east"))
                .claim("clientType", clientType)
                .claim("sid", "sid-" + userId + "-" + clientType)
                .build();

        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.ES256)
                .keyID(signingKey.getKeyID())
                .type(JOSEObjectType.JWT)
                .build();
        SignedJWT signed = new SignedJWT(header, claims);
        signed.sign(new ECDSASigner(signingKey));
        return signed.serialize();
    }

    private static EmbeddedChannel createTcpPlayerChannel(TcpMessageHandler tcpMessageHandler) {
        EmbeddedChannel channel = new EmbeddedChannel();
        new TcpPipelineContributor().configurePipeline(channel.pipeline(), null);
        channel.pipeline().addLast("tcpGatewayBridge", new SimpleChannelInboundHandler<ByteBuf>() {
            @Override
            protected void channelRead0(ChannelHandlerContext ctx, ByteBuf msg) {
                NetworkMessageEvent event = NetworkMessageEvent.builder()
                        .protocolType("TCP")
                        .clientId("tcp-" + ctx.channel().id().asShortText())
                        .message(msg.retain())
                        .channelContext(ctx)
                        .sourceAddress("127.0.0.1:52001")
                        .messageSize(msg.readableBytes())
                        .messageType("TCP_MESSAGE")
                        .isRequest(true)
                        .priority(4)
                        .build();
                tcpMessageHandler.handleMessage(event);
            }
        });
        return channel;
    }

    private static EmbeddedChannel createWebSocketPlayerChannel(WebSocketMessageHandler wsMessageHandler) {
        EmbeddedChannel channel = new EmbeddedChannel();
        channel.pipeline().addLast("wsGatewayBridge", new SimpleChannelInboundHandler<WebSocketFrame>() {
            @Override
            protected void channelRead0(ChannelHandlerContext ctx, WebSocketFrame frame) {
                NetworkMessageEvent event = NetworkMessageEvent.builder()
                        .protocolType("websocket")
                        .clientId("ws-" + ctx.channel().id().asShortText())
                        .message(frame.retain())
                        .channelContext(ctx)
                        .sourceAddress("127.0.0.1:52002")
                        .messageSize(frame.content().readableBytes())
                        .messageType("WEBSOCKET_FRAME")
                        .isRequest(true)
                        .priority(2)
                        .build();
                wsMessageHandler.handleMessage(event);
            }
        });
        return channel;
    }

    private static void sendTcpPacket(EmbeddedChannel tcpChannel, GamePacketCodec codec, GamePacket packet) {
        ByteBuf body = codec.encode(UnpooledByteBufAllocator.DEFAULT, packet, CompressionType.NONE);
        try {
            ByteBuf wire = UnpooledByteBufAllocator.DEFAULT.buffer(4 + body.readableBytes());
            wire.writeInt(body.readableBytes());
            wire.writeBytes(body);
            tcpChannel.writeInbound(wire);
        } finally {
            body.release();
        }
    }

    private static void sendWebSocketBinaryPacket(EmbeddedChannel wsChannel, GamePacketCodec codec, GamePacket packet) {
        ByteBuf encoded = codec.encode(UnpooledByteBufAllocator.DEFAULT, packet, CompressionType.NONE);
        wsChannel.writeInbound(new BinaryWebSocketFrame(encoded));
    }

    private static GamePacket awaitTcpOutboundPacket(
            EmbeddedChannel serverTcpChannel,
            EmbeddedChannel clientFrameDecoder,
            GamePacketCodec codec,
            Predicate<GamePacket> matcher) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000L;
        while (System.currentTimeMillis() < deadline) {
            serverTcpChannel.runPendingTasks();
            Object chunk;
            while ((chunk = serverTcpChannel.readOutbound()) != null) {
                if (chunk instanceof ByteBuf buf) {
                    clientFrameDecoder.writeInbound(buf);
                }
            }
            ByteBuf decodedFrame;
            while ((decodedFrame = clientFrameDecoder.readInbound()) != null) {
                try {
                    GamePacket packet = codec.decode(decodedFrame);
                    if (matcher.test(packet)) {
                        return packet;
                    }
                } finally {
                    decodedFrame.release();
                }
            }
            Thread.sleep(10L);
        }
        fail("Timed out waiting for matching TCP outbound GamePacket");
        return null;
    }

    private static GamePacket awaitWsOutboundPacket(
            EmbeddedChannel wsChannel,
            GamePacketCodec codec,
            Predicate<GamePacket> matcher) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000L;
        while (System.currentTimeMillis() < deadline) {
            wsChannel.runPendingTasks();
            Object msg;
            while ((msg = wsChannel.readOutbound()) != null) {
                if (msg instanceof BinaryWebSocketFrame binaryFrame) {
                    try {
                        GamePacket packet = codec.decode(binaryFrame.content());
                        if (matcher.test(packet)) {
                            return packet;
                        }
                    } finally {
                        binaryFrame.release();
                    }
                } else if (msg instanceof io.netty.util.ReferenceCounted rc) {
                    rc.release();
                }
            }
            Thread.sleep(10L);
        }
        fail("Timed out waiting for matching WebSocket BinaryWebSocketFrame GamePacket");
        return null;
    }

    private static void drainAndFinish(EmbeddedChannel channel) {
        if (channel == null) {
            return;
        }
        try {
            channel.runPendingTasks();
            channel.finishAndReleaseAll();
        } catch (Exception ignored) {
        }
    }

    private static final class CoreMessagingTestModule extends AbstractModule {
        @Override
        protected void configure() {
            ResourceBundleMessageSource messageSource = new ResourceBundleMessageSource();
            messageSource.setBasenames("messages");
            messageSource.setDefaultEncoding("UTF-8");
            bind(MessageSource.class).toInstance(messageSource);
            bind(ObjectMapper.class).toInstance(MAPPER);
            bind(MessageHandlerRegistry.class).in(Scopes.SINGLETON);
            bind(I18nMessageHandler.class).in(Scopes.SINGLETON);
            bind(ApiResponseConverter.class).in(Scopes.SINGLETON);
            bind(GlobalExceptionHandler.class).in(Scopes.SINGLETON);
            bind(ResponseEnvelopeSupport.class).in(Scopes.SINGLETON);
            bind(NetworkMessageExceptionSupport.class).in(Scopes.SINGLETON);
            bind(TcpMessageHandler.class).in(Scopes.SINGLETON);
            bind(WebSocketMessageHandler.class).in(Scopes.SINGLETON);
        }
    }
}
