package com.dtc.net.cluster.rpc.grpc;

import com.dtc.net.cluster.rpc.RpcHandler;
import com.dtc.net.cluster.rpc.RpcProviderRegistry;
import com.dtc.net.cluster.rpc.proto.RpcProtocolGrpc;
import com.dtc.net.cluster.rpc.proto.RpcRequest;
import com.dtc.net.cluster.rpc.proto.RpcResponse;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * 标准 gRPC RPC 服务器（基于生成的 {@link RpcProtocolGrpc} 服务端存根）
 */
@Singleton
public class GrpcRpcServer implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(GrpcRpcServer.class);

    private final RpcHandler rpcHandler;
    private Server server;

    @Inject
    public GrpcRpcServer(RpcProviderRegistry providerRegistry) {
        this(new RpcHandler(providerRegistry));
    }

    public GrpcRpcServer(RpcHandler rpcHandler) {
        this.rpcHandler = rpcHandler;
    }

    public synchronized void start(int port) {
        if (server != null && !server.isShutdown()) {
            return;
        }
        try {
            server = ServerBuilder.forPort(port)
                    .maxInboundMessageSize(4 * 1024 * 1024)
                    .addService(new RpcProtocolServiceImpl(rpcHandler))
                    .build()
                    .start();
            log.info("gRPC RpcProtocol Server started on port {}", server.getPort());
        } catch (IOException e) {
            log.error("Failed to start gRPC server on port {}", port, e);
            throw new RuntimeException("Failed to start gRPC server", e);
        }
    }

    public synchronized int getListeningPort() {
        return server != null ? server.getPort() : -1;
    }

    public synchronized void stop() {
        if (server != null && !server.isShutdown()) {
            server.shutdown();
            try {
                if (!server.awaitTermination(5, TimeUnit.SECONDS)) {
                    server.shutdownNow();
                }
            } catch (InterruptedException e) {
                server.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    @PreDestroy
    @Override
    public void close() {
        stop();
    }

    private static final class RpcProtocolServiceImpl extends RpcProtocolGrpc.RpcProtocolImplBase {
        private final RpcHandler rpcHandler;

        private RpcProtocolServiceImpl(RpcHandler rpcHandler) {
            this.rpcHandler = rpcHandler;
        }

        @Override
        public void call(RpcRequest request, StreamObserver<RpcResponse> responseObserver) {
            try {
                RpcResponse response = rpcHandler.handle(request);
                responseObserver.onNext(response);
                responseObserver.onCompleted();
            } catch (Exception e) {
                responseObserver.onError(e);
            }
        }
    }
}
