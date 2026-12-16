package com.dtc.net.cluster.rpc.grpc;

import com.dtc.net.cluster.rpc.proto.RpcProtocolGrpc;
import com.dtc.net.cluster.rpc.proto.RpcRequest;
import com.dtc.net.cluster.rpc.proto.RpcResponse;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 标准 gRPC RPC 客户端（基于生成的 {@link RpcProtocolGrpc} 异步存根）
 */
@Singleton
public class GrpcRpcClient implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(GrpcRpcClient.class);

    private final Map<String, ManagedChannel> channelCache = new ConcurrentHashMap<>();

    public CompletableFuture<RpcResponse> send(String host, int port, RpcRequest request) {
        String address = host + ":" + port;
        ManagedChannel channel = getChannel(address, host, port);

        if (channel == null || channel.isShutdown() || channel.isTerminated()) {
            return CompletableFuture.failedFuture(new RuntimeException("Failed to connect to " + address));
        }

        CompletableFuture<RpcResponse> future = new CompletableFuture<>();
        RpcProtocolGrpc.RpcProtocolStub stub = RpcProtocolGrpc.newStub(channel);
        if (request.getTimeout() > 0) {
            stub = stub.withDeadlineAfter(request.getTimeout(), TimeUnit.MILLISECONDS);
        }

        stub.call(request, new StreamObserver<>() {
            @Override
            public void onNext(RpcResponse value) {
                future.complete(value);
            }

            @Override
            public void onError(Throwable t) {
                log.error("gRPC unary call to {} failed: {}", address, t.getMessage());
                future.completeExceptionally(t);
            }

            @Override
            public void onCompleted() {
                if (!future.isDone()) {
                    future.completeExceptionally(new IllegalStateException("gRPC call completed without response"));
                }
            }
        });

        return future;
    }

    private ManagedChannel getChannel(String key, String host, int port) {
        return channelCache.compute(key, (k, existing) -> {
            if (existing != null && !existing.isShutdown() && !existing.isTerminated()) {
                return existing;
            }
            log.debug("Creating new gRPC channel to: {}", k);
            return ManagedChannelBuilder.forAddress(host, port)
                    .usePlaintext()
                    .maxInboundMessageSize(4 * 1024 * 1024)
                    .build();
        });
    }

    public void shutdown() {
        for (Map.Entry<String, ManagedChannel> entry : channelCache.entrySet()) {
            try {
                entry.getValue().shutdown();
                if (!entry.getValue().awaitTermination(5, TimeUnit.SECONDS)) {
                    entry.getValue().shutdownNow();
                }
            } catch (InterruptedException e) {
                entry.getValue().shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        channelCache.clear();
    }

    @PreDestroy
    @Override
    public void close() {
        shutdown();
    }
}
