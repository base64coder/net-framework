package com.dtc.net.cluster.rpc.grpc;

import com.dtc.net.cluster.rpc.RpcHandler;
import com.dtc.net.cluster.rpc.proto.RpcRequest;
import com.dtc.net.cluster.rpc.proto.RpcResponse;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Singleton;
import java.io.IOException;

/**
 * gRPC RPC 服务器
 * 
 * 使用真正的 gRPC 框架提供 RPC 服务
 * 注意：需要 proto 文件生成 gRPC stub 代码
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class GrpcRpcServer {
    
    private static final Logger log = LoggerFactory.getLogger(GrpcRpcServer.class);
    
    private final RpcHandler rpcHandler;
    private Server server;
    
    public GrpcRpcServer(RpcHandler rpcHandler) {
        this.rpcHandler = rpcHandler;
    }
    
    /**
     * 启动 gRPC 服务器
     * 
     * @param port 监听端口
     */
    public void start(int port) {
        try {
            // TODO: 需要生成 gRPC stub 代码后才能使用
            // server = ServerBuilder.forPort(port)
            //         .addService(new RpcProtocolServiceImpl(rpcHandler))
            //         .build()
            //         .start();
            
            log.warn("gRPC server not implemented yet - gRPC stub code needs to be generated");
            log.info("Current RPC server uses Netty + Protobuf, which is already efficient");
            
            // 添加关闭钩子
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                log.info("Shutting down gRPC server...");
                stop();
            }));
            
        } catch (Exception e) {
            log.error("Failed to start gRPC server", e);
            throw new RuntimeException("Failed to start gRPC server", e);
        }
    }
    
    /**
     * 停止 gRPC 服务器
     */
    public void stop() {
        if (server != null && !server.isShutdown()) {
            server.shutdown();
            try {
                if (!server.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS)) {
                    server.shutdownNow();
                }
            } catch (InterruptedException e) {
                server.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
    
    /**
     * gRPC 服务实现（需要生成 stub 代码后使用）
     */
    /*
    private static class RpcProtocolServiceImpl extends RpcProtocolGrpc.RpcProtocolImplBase {
        private final RpcHandler rpcHandler;
        
        public RpcProtocolServiceImpl(RpcHandler rpcHandler) {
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
    */
}
