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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 模拟无状态游戏大厅后端服（{@code Module = 2, serviceName = "lobby-service"}）
 * <ul>
 *     <li>通过标准 gRPC {@link GrpcGatewayControlServer} 接收网关零反序列化透传的 {@link UpstreamEnvelope}；</li>
 *     <li>直接消费信封内已由网关验签提取的 {@code Cinaval AuthUser} 同构身份（无需重复解析 JWT）；</li>
 *     <li>处理余额查询（{@code Cmd = 1}）与快速匹配（{@code Cmd = 2}），通过双向流反向回推 {@code UNICAST_SESSION}。</li>
 * </ul>
 */
public class MockLobbyGrpcServer implements AutoCloseable {

    public static final int MODULE_LOBBY = 2;
    public static final int CMD_QUERY_PROFILE_BALANCE = 1;
    public static final int CMD_QUICK_MATCH = 2;
    public static final int CMD_RESP_PROFILE_BALANCE = 101;
    public static final int CMD_RESP_QUICK_MATCH = 102;
    public static final String SERVICE_NAME = "lobby-service";

    private final String nodeId;
    private final ServiceRegistry serviceRegistry;
    private final GrpcGatewayControlServer grpcServer;
    private final List<UpstreamEnvelope> receivedEnvelopes = new CopyOnWriteArrayList<>();
    private ServiceInstance registeredInstance;

    public MockLobbyGrpcServer(String nodeId, ServiceRegistry serviceRegistry) {
        this.nodeId = Objects.requireNonNull(nodeId, "nodeId");
        this.serviceRegistry = Objects.requireNonNull(serviceRegistry, "serviceRegistry");
        this.grpcServer = new GrpcGatewayControlServer();
        this.grpcServer.setUpstreamProcessor(this::handleUpstream);
    }

    public MockLobbyGrpcServer start(int port) {
        grpcServer.start(port);
        int actualPort = grpcServer.getListeningPort();
        ServiceInstance instance = new ServiceInstance(nodeId, SERVICE_NAME, "127.0.0.1", actualPort);
        instance.setMetadata(Map.of(
                "moduleId", String.valueOf(MODULE_LOBBY),
                "weight", "5"
        ));
        instance.setStatus(ServiceInstance.InstanceStatus.UP);
        this.registeredInstance = instance;
        serviceRegistry.register(instance).join();
        return this;
    }

    public int getListeningPort() {
        return grpcServer.getListeningPort();
    }

    public String getNodeId() {
        return nodeId;
    }

    public List<UpstreamEnvelope> getReceivedEnvelopes() {
        return List.copyOf(receivedEnvelopes);
    }

    private void handleUpstream(UpstreamEnvelope upstream, StreamObserver<DownstreamEnvelope> downstreamObserver) {
        receivedEnvelopes.add(upstream);
        int cmdId = upstream.getCmdId();
        int respCmdId;
        String responseJson;

        if (cmdId == CMD_QUICK_MATCH) {
            respCmdId = CMD_RESP_QUICK_MATCH;
            responseJson = "{\"lobbyNode\":\"" + nodeId
                    + "\",\"userId\":" + upstream.getUserId()
                    + ",\"matchedTableId\":\"table-88\""
                    + ",\"roomModuleId\":4}";
        } else {
            respCmdId = CMD_RESP_PROFILE_BALANCE;
            responseJson = "{\"lobbyNode\":\"" + nodeId
                    + "\",\"userId\":" + upstream.getUserId()
                    + ",\"tenantId\":" + upstream.getTenantId()
                    + ",\"appCode\":\"" + upstream.getAppCode()
                    + "\",\"clientType\":\"" + upstream.getClientType()
                    + "\",\"coins\":50000}";
        }

        DownstreamEnvelope reply = DownstreamEnvelope.newBuilder()
                .setType(DownstreamType.UNICAST_SESSION)
                .setTargetSessionId(upstream.getSessionId())
                .addTargetUids(upstream.getUserId())
                .setModuleId(MODULE_LOBBY)
                .setCmdId(respCmdId)
                .setSeqId(upstream.getSeqId())
                .setPayload(ByteString.copyFrom(responseJson.getBytes(StandardCharsets.UTF_8)))
                .build();
        downstreamObserver.onNext(reply);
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
