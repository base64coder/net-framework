package com.dtc.net.cluster.rpc.grpc;

import com.dtc.net.cluster.rpc.proto.RpcRequest;
import com.dtc.net.cluster.rpc.proto.RpcResponse;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Singleton;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CompletableFuture;

/**
 * gRPC RPC 客户端
 * 
 * 使用真正的 gRPC 框架进行 RPC 通信
 * 注意：需要 proto 文件生成 gRPC stub 代码
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class GrpcRpcClient {
    
    private static final Logger log = LoggerFactory.getLogger(GrpcRpcClient.class);
    
    // Channel 缓存（复用连接）
    private final Map<String, ManagedChannel> channelCache = new ConcurrentHashMap<>();
    
    /**
     * 发送 RPC 请求（使用 gRPC）
     * 
     * @param host 目标主机
     * @param port 目标端口
     * @param request RPC 请求
     * @return CompletableFuture<RpcResponse>
     */
    public CompletableFuture<RpcResponse> send(String host, int port, RpcRequest request) {
        String address = host + ":" + port;
        ManagedChannel channel = getChannel(address, host, port);
        
        if (channel == null || channel.isShutdown()) {
            return CompletableFuture.failedFuture(
                    new RuntimeException("Failed to connect to " + address)
            );
        }
        
        // 使用异步 stub 发送请求
        return CompletableFuture.supplyAsync(() -> {
            try {
                // TODO: 需要生成 gRPC stub 代码后才能使用
                // RpcProtocolGrpc.RpcProtocolStub stub = RpcProtocolGrpc.newStub(channel);
                // 
                // 当前使用阻塞调用作为临时实现
                // RpcProtocolGrpc.RpcProtocolBlockingStub blockingStub = 
                //     RpcProtocolGrpc.newBlockingStub(channel)
                //         .withDeadlineAfter(request.getTimeout(), TimeUnit.MILLISECONDS);
                // 
                // return blockingStub.call(request);
                
                // 临时实现：返回错误，提示需要生成 gRPC stub
                log.warn("gRPC stub not generated yet, please run protobuf code generation");
                throw new UnsupportedOperationException(
                        "gRPC stub not generated. Please generate gRPC code from proto file."
                );
                
            } catch (StatusRuntimeException e) {
                log.error("gRPC call failed: {}", e.getStatus(), e);
                throw new RuntimeException("gRPC call failed: " + e.getStatus(), e);
            }
        });
    }
    
    /**
     * 获取或创建 gRPC Channel
     */
    private ManagedChannel getChannel(String key, String host, int port) {
        return channelCache.computeIfAbsent(key, k -> {
            log.debug("Creating new gRPC channel to: {}", k);
            return ManagedChannelBuilder.forAddress(host, port)
                    .usePlaintext() // 生产环境应使用 TLS
                    .maxInboundMessageSize(4 * 1024 * 1024) // 4MB
                    .build();
        });
    }
    
    /**
     * 关闭所有 Channel
     */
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
}
