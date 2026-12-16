package com.dtc.samples.backend;

import com.dtc.core.cluster.registry.ServiceInstance;
import com.dtc.core.cluster.registry.ServiceRegistry;
import com.dtc.net.cluster.rpc.proto.DownstreamEnvelope;
import com.dtc.net.cluster.rpc.proto.DownstreamType;
import com.dtc.net.cluster.rpc.proto.UpstreamEnvelope;
import com.dtc.net.cluster.rpc.stream.GrpcGatewayControlServer;
import com.google.protobuf.ByteString;
import io.grpc.stub.StreamObserver;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 模拟有状态棋牌/战斗房间后端服（{@code Module = 4, serviceName = "room-service"}）
 * <ul>
 *     <li>处理进房指令（{@code Cmd = 1}）：立即下发 {@link DownstreamType#BIND_ROOM} 建立网关层房间粘性路由，并回复单推确认；</li>
 *     <li>当同桌玩家满 2 人或收到房间战斗/出牌动作（{@code Cmd = 2}）时，向同桌全体 {@code targetUids} 下发 {@link DownstreamType#MULTICAST}，触发网关 {@code ZeroCopyBroadcaster} 零拷贝扇出广播；</li>
 *     <li>处理退房指令（{@code Cmd = 3}）：移除玩家并下发 {@link DownstreamType#UNBIND_ROOM} 解除粘性绑定。</li>
 * </ul>
 */
public class MockRoomGrpcServer implements AutoCloseable {

    public static final int MODULE_ROOM = 4;
    public static final int CMD_JOIN_ROOM = 1;
    public static final int CMD_ROOM_ACTION = 2;
    public static final int CMD_LEAVE_ROOM = 3;

    public static final int CMD_PUSH_JOIN_ACK = 101;
    public static final int CMD_PUSH_ROOM_SNAPSHOT = 200;
    public static final int CMD_PUSH_ROOM_ACTION_SYNC = 201;
    public static final String SERVICE_NAME = "room-service";

    private final String roomNodeId;
    private final ServiceRegistry serviceRegistry;
    private final GrpcGatewayControlServer grpcServer;
    private final Map<String, Set<Long>> tableRosters = new ConcurrentHashMap<>();
    private final List<UpstreamEnvelope> receivedEnvelopes = new CopyOnWriteArrayList<>();
    private final AtomicInteger pushSeqGenerator = new AtomicInteger(9000);
    private ServiceInstance registeredInstance;

    public MockRoomGrpcServer(String roomNodeId, ServiceRegistry serviceRegistry) {
        this.roomNodeId = Objects.requireNonNull(roomNodeId, "roomNodeId");
        this.serviceRegistry = Objects.requireNonNull(serviceRegistry, "serviceRegistry");
        this.grpcServer = new GrpcGatewayControlServer();
        this.grpcServer.setUpstreamProcessor(this::handleUpstream);
    }

    public MockRoomGrpcServer start(int port) {
        grpcServer.start(port);
        int actualPort = grpcServer.getListeningPort();
        ServiceInstance instance = new ServiceInstance(roomNodeId, SERVICE_NAME, "127.0.0.1", actualPort);
        instance.setMetadata(Map.of(
                "moduleId", String.valueOf(MODULE_ROOM),
                "weight", "1"
        ));
        instance.setStatus(ServiceInstance.InstanceStatus.UP);
        this.registeredInstance = instance;
        serviceRegistry.register(instance).join();
        return this;
    }

    public String getRoomNodeId() {
        return roomNodeId;
    }

    public int getListeningPort() {
        return grpcServer.getListeningPort();
    }

    public List<UpstreamEnvelope> getReceivedEnvelopes() {
        return List.copyOf(receivedEnvelopes);
    }

    public Set<Long> getSeatedPlayers(String tableId) {
        Set<Long> set = tableRosters.get(tableId);
        return set == null ? Set.of() : Set.copyOf(set);
    }

    private void handleUpstream(UpstreamEnvelope upstream, StreamObserver<DownstreamEnvelope> downstreamObserver) {
        receivedEnvelopes.add(upstream);
        String payloadText = upstream.getPayload().toStringUtf8().trim();

        switch (upstream.getCmdId()) {
            case CMD_JOIN_ROOM -> handleJoinRoom(upstream, payloadText, downstreamObserver);
            case CMD_ROOM_ACTION -> handleRoomAction(upstream, payloadText);
            case CMD_LEAVE_ROOM -> handleLeaveRoom(upstream, payloadText, downstreamObserver);
            default -> {
            }
        }
    }

    private void handleJoinRoom(
            UpstreamEnvelope upstream,
            String tableIdRaw,
            StreamObserver<DownstreamEnvelope> downstreamObserver) {
        String tableId = tableIdRaw.isEmpty() ? "table-default" : tableIdRaw;
        Set<Long> roster = tableRosters.computeIfAbsent(tableId, k -> ConcurrentHashMap.newKeySet());
        roster.add(upstream.getUserId());

        // 1. 下发 BIND_ROOM 控制信封，将玩家在网关侧粘性锁定到当前房间节点
        DownstreamEnvelope bindRoom = DownstreamEnvelope.newBuilder()
                .setType(DownstreamType.BIND_ROOM)
                .setTargetSessionId(upstream.getSessionId())
                .addTargetUids(upstream.getUserId())
                .setRoomNodeId(roomNodeId)
                .build();
        downstreamObserver.onNext(bindRoom);

        // 2. 下发进房单推确认帧
        String ackJson = "{\"event\":\"ROOM_JOINED\",\"roomNodeId\":\"" + roomNodeId
                + "\",\"tableId\":\"" + tableId
                + "\",\"userId\":" + upstream.getUserId() + "}";
        DownstreamEnvelope joinAck = DownstreamEnvelope.newBuilder()
                .setType(DownstreamType.UNICAST_SESSION)
                .setTargetSessionId(upstream.getSessionId())
                .addTargetUids(upstream.getUserId())
                .setModuleId(MODULE_ROOM)
                .setCmdId(CMD_PUSH_JOIN_ACK)
                .setSeqId(upstream.getSeqId())
                .setRoomNodeId(roomNodeId)
                .setPayload(ByteString.copyFrom(ackJson.getBytes(StandardCharsets.UTF_8)))
                .build();
        downstreamObserver.onNext(joinAck);

        // 3. 当同桌集齐 >= 2 名玩家时，向同桌全部玩家推送 MULTICAST 开局快照（触发网关零拷贝扇出）
        List<Long> playersSnapshot = new ArrayList<>(roster);
        if (playersSnapshot.size() >= 2) {
            playersSnapshot.sort(Long::compareTo);
            String multicastPayload = "{\"event\":\"TABLE_READY\",\"roomNodeId\":\"" + roomNodeId
                    + "\",\"tableId\":\"" + tableId
                    + "\",\"players\":" + playersSnapshot + "}";
            DownstreamEnvelope multicast = DownstreamEnvelope.newBuilder()
                    .setType(DownstreamType.MULTICAST)
                    .addAllTargetUids(playersSnapshot)
                    .setModuleId(MODULE_ROOM)
                    .setCmdId(CMD_PUSH_ROOM_SNAPSHOT)
                    .setSeqId(pushSeqGenerator.incrementAndGet())
                    .setRoomNodeId(roomNodeId)
                    .setPayload(ByteString.copyFrom(multicastPayload.getBytes(StandardCharsets.UTF_8)))
                    .build();
            grpcServer.broadcastToAllGateways(multicast);
        }
    }

    private void handleRoomAction(UpstreamEnvelope upstream, String actionRaw) {
        // 查找该玩家所在桌号并向全桌广播动作同步帧
        for (Map.Entry<String, Set<Long>> entry : tableRosters.entrySet()) {
            if (entry.getValue().contains(upstream.getUserId())) {
                List<Long> targets = new ArrayList<>(entry.getValue());
                targets.sort(Long::compareTo);
                String syncPayload = "{\"event\":\"ACTION_SYNC\",\"roomNodeId\":\"" + roomNodeId
                        + "\",\"tableId\":\"" + entry.getKey()
                        + "\",\"actorUid\":" + upstream.getUserId()
                        + ",\"action\":\"" + actionRaw + "\"}";
                DownstreamEnvelope multicast = DownstreamEnvelope.newBuilder()
                        .setType(DownstreamType.MULTICAST)
                        .addAllTargetUids(targets)
                        .setModuleId(MODULE_ROOM)
                        .setCmdId(CMD_PUSH_ROOM_ACTION_SYNC)
                        .setSeqId(pushSeqGenerator.incrementAndGet())
                        .setRoomNodeId(roomNodeId)
                        .setPayload(ByteString.copyFrom(syncPayload.getBytes(StandardCharsets.UTF_8)))
                        .build();
                grpcServer.broadcastToAllGateways(multicast);
                return;
            }
        }
    }

    private void handleLeaveRoom(
            UpstreamEnvelope upstream,
            String tableIdRaw,
            StreamObserver<DownstreamEnvelope> downstreamObserver) {
        String tableId = tableIdRaw.isEmpty() ? "table-default" : tableIdRaw;
        Set<Long> roster = tableRosters.get(tableId);
        if (roster != null) {
            roster.remove(upstream.getUserId());
        }
        DownstreamEnvelope unbind = DownstreamEnvelope.newBuilder()
                .setType(DownstreamType.UNBIND_ROOM)
                .setTargetSessionId(upstream.getSessionId())
                .addTargetUids(upstream.getUserId())
                .setRoomNodeId(roomNodeId)
                .build();
        downstreamObserver.onNext(unbind);
    }

    @Override
    public void close() {
        if (registeredInstance != null) {
            try {
                serviceRegistry.deregister(registeredInstance).join();
            } catch (Exception ignored) {
            }
        }
        grpcServer.close();
    }
}
