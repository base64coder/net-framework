package com.dtc.net.cluster.rpc;

import com.dtc.net.cluster.rpc.grpc.GrpcRpcClient;
import com.dtc.net.cluster.rpc.proto.RpcRequest;
import com.dtc.net.cluster.rpc.proto.RpcResponse;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.concurrent.CompletableFuture;

/**
 * 旧版 RPC 客户端兼容门面（已迁移并委托至标准 gRPC {@link GrpcRpcClient}）
 *
 * @deprecated 请直接使用 {@link GrpcRpcClient} 或网关双向流 {@link com.dtc.net.cluster.rpc.stream.GatewayStreamTransport}
 */
@Deprecated
@Singleton
public class RpcClient {

    private final GrpcRpcClient delegate;

    public RpcClient() {
        this(new GrpcRpcClient());
    }

    @Inject
    public RpcClient(GrpcRpcClient delegate) {
        this.delegate = delegate != null ? delegate : new GrpcRpcClient();
    }

    public CompletableFuture<RpcResponse> send(String host, int port, RpcRequest request) {
        return delegate.send(host, port, request);
    }

    public void stop() {
        delegate.shutdown();
    }
}
