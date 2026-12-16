package com.dtc.net.cluster.rpc.stream;

import com.dtc.core.cluster.registry.RegistryFactory;
import com.dtc.net.cluster.discovery.DiscoveryRegistryFactory;
import com.dtc.net.cluster.rpc.ClusterGrpcModule;
import com.dtc.net.cluster.rpc.proto.ControlAck;
import com.dtc.net.cluster.rpc.proto.DownstreamEnvelope;
import com.dtc.net.cluster.rpc.proto.DownstreamType;
import com.dtc.net.cluster.rpc.proto.UpstreamEnvelope;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class GrpcGatewayBiDiStreamTest {

    @Test
    void shouldTransmitHighConcurrencyUpstreamWithFullAuthUserAndReceiveUnicastAndMulticastDownstream() throws Exception {
        int concurrentSenders = 8;
        int messagesPerSender = 25;
        int totalMessages = concurrentSenders * messagesPerSender;

        CountDownLatch upstreamLatch = new CountDownLatch(totalMessages);
        // 每条上行触发 1 条 UNICAST_SESSION 回包 + 最后触发 1 条 MULTICAST 房间广播 + 1 条 pushDirect 控制指令
        CountDownLatch downstreamUnicastLatch = new CountDownLatch(totalMessages);
        CountDownLatch downstreamMulticastLatch = new CountDownLatch(1);
        CountDownLatch controlPushLatch = new CountDownLatch(1);

        Set<String> verifiedUpstreamRequestIds = ConcurrentHashMap.newKeySet();
        AtomicReference<DownstreamEnvelope> capturedMulticast = new AtomicReference<>();
        AtomicReference<DownstreamEnvelope> capturedControlKick = new AtomicReference<>();

        try (GrpcGatewayControlServer backendServer = new GrpcGatewayControlServer();
             GrpcGatewayStreamClient gatewayClient = new GrpcGatewayStreamClient()) {

            backendServer.setUpstreamProcessor((upstream, downstreamObserver) -> {
                // 校验 Cinaval AuthUser 全量身份字段透传完整性
                assertEquals(90001L, upstream.getUserId());
                assertEquals(1001L, upstream.getTenantId());
                assertEquals(List.of(201L, 202L), upstream.getOrgIdsList());
                assertEquals("cinaval-game", upstream.getAppCode());
                assertEquals(List.of("PLAYER", "VIP"), upstream.getRolesList());
                assertEquals(List.of("room:join", "room:bet"), upstream.getPermsList());
                assertEquals("{\"vipLevel\":3}", upstream.getAttrsJson());
                assertEquals("TCP", upstream.getClientType());
                assertEquals("gate-node-01", upstream.getGateId());
                assertEquals("127.0.0.1", upstream.getClientIp());
                assertEquals("eyJhbGciOiJFUzI1NiJ9.mock", upstream.getRawAccessToken());

                verifiedUpstreamRequestIds.add(upstream.getRequestId());
                upstreamLatch.countDown();

                DownstreamEnvelope unicastReply = DownstreamEnvelope.newBuilder()
                        .setType(DownstreamType.UNICAST_SESSION)
                        .setTargetSessionId(upstream.getSessionId())
                        .addTargetUids(upstream.getUserId())
                        .setModuleId(upstream.getModuleId())
                        .setCmdId(upstream.getCmdId() + 100)
                        .setSeqId(upstream.getSeqId())
                        .setPayload(ByteString.copyFromUtf8("ACK:" + upstream.getRequestId()))
                        .build();
                downstreamObserver.onNext(unicastReply);
            });

            backendServer.registerControlHandler(envelope -> {
                capturedControlKick.set(envelope);
                controlPushLatch.countDown();
            });

            backendServer.start(0);
            int serverPort = backendServer.getListeningPort();
            assertTrue(serverPort > 0, "Dynamic listening port should be > 0");

            gatewayClient.registerDownstreamHandler(downstream -> {
                if (downstream.getType() == DownstreamType.UNICAST_SESSION) {
                    downstreamUnicastLatch.countDown();
                } else if (downstream.getType() == DownstreamType.MULTICAST) {
                    capturedMulticast.set(downstream);
                    downstreamMulticastLatch.countDown();
                }
            });

            ExecutorService pool = Executors.newFixedThreadPool(concurrentSenders);
            try {
                List<Future<?>> futures = new ArrayList<>();
                for (int worker = 0; worker < concurrentSenders; worker++) {
                    final int workerId = worker;
                    futures.add(pool.submit(() -> {
                        for (int idx = 0; idx < messagesPerSender; idx++) {
                            int seq = workerId * 1000 + idx;
                            UpstreamEnvelope upstream = UpstreamEnvelope.newBuilder()
                                    .setUserId(90001L)
                                    .setTenantId(1001L)
                                    .addOrgIds(201L)
                                    .addOrgIds(202L)
                                    .setAppCode("cinaval-game")
                                    .addRoles("PLAYER")
                                    .addRoles("VIP")
                                    .addPerms("room:join")
                                    .addPerms("room:bet")
                                    .setAttrsJson("{\"vipLevel\":3}")
                                    .setClientType("TCP")
                                    .setRequestId("req-" + seq)
                                    .setSessionId("sess-" + workerId)
                                    .setGateId("gate-node-01")
                                    .setModuleId(4)
                                    .setCmdId(10)
                                    .setSeqId(seq)
                                    .setClientIp("127.0.0.1")
                                    .setPayload(ByteString.copyFrom(("bet-" + seq).getBytes(StandardCharsets.UTF_8)))
                                    .setRawAccessToken("eyJhbGciOiJFUzI1NiJ9.mock")
                                    .build();
                            assertTrue(gatewayClient.sendUpstream("127.0.0.1", serverPort, upstream));
                        }
                    }));
                }
                for (Future<?> f : futures) {
                    f.get(10, TimeUnit.SECONDS);
                }
            } finally {
                pool.shutdownNow();
            }

            assertTrue(upstreamLatch.await(10, TimeUnit.SECONDS), "All upstream envelopes should reach backend");
            assertEquals(totalMessages, verifiedUpstreamRequestIds.size());
            assertTrue(downstreamUnicastLatch.await(10, TimeUnit.SECONDS), "All unicast replies should reach gateway");

            // 服务端主动反向推送房间多播 MULTICAST
            DownstreamEnvelope multicast = DownstreamEnvelope.newBuilder()
                    .setType(DownstreamType.MULTICAST)
                    .addTargetUids(90001L)
                    .addTargetUids(90002L)
                    .setModuleId(4)
                    .setCmdId(200)
                    .setSeqId(8888)
                    .setRoomNodeId("room-node-01")
                    .setPayload(ByteString.copyFromUtf8("ROOM_STATE_SYNC"))
                    .build();
            assertTrue(backendServer.pushToGateway("gate-node-01", multicast));
            assertTrue(downstreamMulticastLatch.await(5, TimeUnit.SECONDS), "Multicast push should arrive at gateway");
            assertNotNull(capturedMulticast.get());
            assertEquals(List.of(90001L, 90002L), capturedMulticast.get().getTargetUidsList());
            assertEquals("ROOM_STATE_SYNC", capturedMulticast.get().getPayload().toStringUtf8());

            // 验证 pushDirect 跨网关控制指令（异地顶号踢人）
            DownstreamEnvelope kickCmd = DownstreamEnvelope.newBuilder()
                    .setType(DownstreamType.KICK_SESSION)
                    .setTargetSessionId("sess-old-01")
                    .addTargetUids(90001L)
                    .setReason("DUPLICATE_LOGIN")
                    .build();
            ControlAck ack = gatewayClient.pushDirect("127.0.0.1", serverPort, kickCmd).get(5, TimeUnit.SECONDS);
            assertTrue(ack.getAccepted());
            assertTrue(controlPushLatch.await(5, TimeUnit.SECONDS));
            assertEquals("DUPLICATE_LOGIN", capturedControlKick.get().getReason());
        }
    }

    @Test
    void clusterGrpcModuleShouldBindGatewayStreamTransportAndDiscoveryRegistryFactory() {
        Injector injector = Guice.createInjector(new ClusterGrpcModule());
        assertInstanceOf(DiscoveryRegistryFactory.class, injector.getInstance(RegistryFactory.class));
        assertInstanceOf(GrpcGatewayStreamClient.class, injector.getInstance(GatewayStreamTransport.class));
        injector.getInstance(GrpcGatewayStreamClient.class).close();
    }
}
