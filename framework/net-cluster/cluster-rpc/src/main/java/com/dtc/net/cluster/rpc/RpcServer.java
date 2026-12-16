package com.dtc.net.cluster.rpc;

import com.dtc.net.cluster.rpc.grpc.GrpcRpcServer;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 旧版 RPC 服务端兼容门面（已迁移并委托至标准 gRPC {@link GrpcRpcServer}）
 *
 * @deprecated 请直接使用 {@link GrpcRpcServer} 或双向流服务端 {@link com.dtc.net.cluster.rpc.stream.GrpcGatewayControlServer}
 */
@Deprecated
@Singleton
public class RpcServer {

    private final GrpcRpcServer delegate;

    @Inject
    public RpcServer(RpcProviderRegistry providerRegistry) {
        this.delegate = new GrpcRpcServer(providerRegistry);
    }

    public RpcServer(GrpcRpcServer delegate) {
        this.delegate = delegate;
    }

    public void start(int port) {
        delegate.start(port);
    }

    public int getListeningPort() {
        return delegate.getListeningPort();
    }

    public void stop() {
        delegate.stop();
    }
}
