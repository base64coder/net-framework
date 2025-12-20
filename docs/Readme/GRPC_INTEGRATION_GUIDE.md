# gRPC 集成指南

## 问题描述

在 `TcpServiceGrpc.java` 文件中无法导入：
```java
import static io.grpc.MethodDescriptor.generateFullMethodName
```

## 解决方案

### 1. 添加 gRPC 依赖

在 `core/pom.xml` 中添加以下依赖：

```xml
<!-- gRPC 依赖 -->
<dependency>
    <groupId>io.grpc</groupId>
    <artifactId>grpc-netty-shaded</artifactId>
    <version>1.50.2</version>
</dependency>
<dependency>
    <groupId>io.grpc</groupId>
    <artifactId>grpc-protobuf</artifactId>
    <version>1.50.2</version>
</dependency>
<dependency>
    <groupId>io.grpc</groupId>
    <artifactId>grpc-stub</artifactId>
    <version>1.50.2</version>
</dependency>
```

### 2. 配置 Protobuf 编译插件

确保 `core/pom.xml` 中已配置 Protobuf 编译插件：

```xml
<plugin>
    <groupId>org.xolstice.maven.plugins</groupId>
    <artifactId>protobuf-maven-plugin</artifactId>
    <version>0.6.1</version>
    <configuration>
        <protocArtifact>
            com.google.protobuf:protoc:${protobuf.version}:exe:${os.detected.classifier}
        </protocArtifact>
        <pluginId>grpc-java</pluginId>
        <pluginArtifact>
            io.grpc:protoc-gen-grpc-java:1.50.2:exe:${os.detected.classifier}
        </pluginArtifact>
    </configuration>
    <executions>
        <execution>
            <goals>
                <goal>compile</goal>
                <goal>compile-custom</goal>
            </goals>
        </execution>
    </executions>
</plugin>
```

### 3. 定义 Protobuf 服务

在 `core/src/main/proto/tcp_service.proto` 中定义服务：

```protobuf
syntax = "proto3";

package com.dtc.core.tcp.proto;

option java_package = "com.dtc.core.tcp.proto";
option java_outer_classname = "TcpServiceProto";

// TCP 服务定义
service TcpService {
    // 处理 TCP 消息
    rpc ProcessMessage(TcpRequest) returns (TcpResponse);
    
    // 流式处理 TCP 消息
    rpc ProcessMessageStream(stream TcpRequest) returns (stream TcpResponse);
}

// TCP 请求消息
message TcpRequest {
    string message = 1;
    int64 timestamp = 2;
    string client_id = 3;
    map<string, string> metadata = 4;
}

// TCP 响应消息
message TcpResponse {
    string message = 1;
    int64 timestamp = 2;
    string status = 3;
    map<string, string> metadata = 4;
}
```

### 4. 编译生成 gRPC 代码

运行以下命令生成 gRPC 代码：

```bash
mvn clean compile -pl core
```

这将生成以下文件：
- `core/target/generated-sources/protobuf/grpc-java/com/dtc/core/tcp/proto/TcpServiceGrpc.java`
- `core/target/generated-sources/protobuf/java/com/dtc/core/tcp/proto/TcpServiceProto.java`

### 5. 实现 gRPC 服务

在 `GrpcTcpProtocolHandler.java` 中实现 gRPC 服务：

```java
@Singleton
public class GrpcTcpProtocolHandler extends TcpProtocolHandler {
    
    private Server grpcServer;
    private final ConcurrentHashMap<String, ChannelHandlerContext> grpcConnections = new ConcurrentHashMap<>();
    
    /**
     * 启动 gRPC 服务器
     */
    private void startGrpcServer() {
        if (grpcServer == null || grpcServer.isShutdown()) {
            try {
                grpcServer = ServerBuilder.forPort(9090)
                        .addService(new TcpGrpcService())
                        .build()
                        .start();
                
                log.info("gRPC server started on port 9090");
                
            } catch (IOException e) {
                log.error("Failed to start gRPC server", e);
            }
        }
    }
    
    /**
     * gRPC 服务实现
     */
    private static class TcpGrpcService extends TcpServiceGrpc.TcpServiceImplBase {
        
        @Override
        public void processMessage(TcpServiceProto.TcpRequest request, 
                                 StreamObserver<TcpServiceProto.TcpResponse> responseObserver) {
            
            log.debug("Processing gRPC request: {}", request.getMessage());
            
            // 创建响应
            TcpServiceProto.TcpResponse response = TcpServiceProto.TcpResponse.newBuilder()
                    .setMessage("Echo: " + request.getMessage())
                    .setTimestamp(System.currentTimeMillis())
                    .setStatus("SUCCESS")
                    .build();
            
            // 发送响应
            responseObserver.onNext(response);
            responseObserver.onCompleted();
        }
        
        @Override
        public StreamObserver<TcpServiceProto.TcpRequest> processMessageStream(
                StreamObserver<TcpServiceProto.TcpResponse> responseObserver) {
            
            return new StreamObserver<TcpServiceProto.TcpRequest>() {
                @Override
                public void onNext(TcpServiceProto.TcpRequest request) {
                    // 处理流式请求
                    TcpServiceProto.TcpResponse response = TcpServiceProto.TcpResponse.newBuilder()
                            .setMessage("Stream Echo: " + request.getMessage())
                            .setTimestamp(System.currentTimeMillis())
                            .setStatus("SUCCESS")
                            .build();
                    
                    responseObserver.onNext(response);
                }
                
                @Override
                public void onError(Throwable t) {
                    log.error("Stream error", t);
                    responseObserver.onError(t);
                }
                
                @Override
                public void onCompleted() {
                    log.debug("Stream completed");
                    responseObserver.onCompleted();
                }
            };
        }
    }
}
```

## 使用方式

### 1. 客户端连接

```java
// 创建 gRPC 客户端
ManagedChannel channel = ManagedChannelBuilder.forAddress("localhost", 9090)
        .usePlaintext()
        .build();

TcpServiceGrpc.TcpServiceBlockingStub stub = TcpServiceGrpc.newBlockingStub(channel);

// 发送请求
TcpServiceProto.TcpRequest request = TcpServiceProto.TcpRequest.newBuilder()
        .setMessage("Hello gRPC")
        .setTimestamp(System.currentTimeMillis())
        .setClientId("client-001")
        .build();

TcpServiceProto.TcpResponse response = stub.processMessage(request);
System.out.println("Response: " + response.getMessage());
```

### 2. 流式处理

```java
// 创建流式客户端
TcpServiceGrpc.TcpServiceStub asyncStub = TcpServiceGrpc.newStub(channel);

StreamObserver<TcpServiceProto.TcpRequest> requestObserver = 
    asyncStub.processMessageStream(new StreamObserver<TcpServiceProto.TcpResponse>() {
        @Override
        public void onNext(TcpServiceProto.TcpResponse response) {
            System.out.println("Received: " + response.getMessage());
        }
        
        @Override
        public void onError(Throwable t) {
            t.printStackTrace();
        }
        
        @Override
        public void onCompleted() {
            System.out.println("Stream completed");
        }
    });

// 发送流式请求
for (int i = 0; i < 10; i++) {
    TcpServiceProto.TcpRequest request = TcpServiceProto.TcpRequest.newBuilder()
            .setMessage("Stream message " + i)
            .setTimestamp(System.currentTimeMillis())
            .build();
    
    requestObserver.onNext(request);
}

requestObserver.onCompleted();
```

## 配置选项

### 1. 服务器配置

```java
// 自定义服务器配置
grpcServer = ServerBuilder.forPort(9090)
        .maxInboundMessageSize(4 * 1024 * 1024) // 4MB
        .maxInboundMetadataSize(8 * 1024) // 8KB
        .addService(new TcpGrpcService())
        .build()
        .start();
```

### 2. 客户端配置

```java
// 自定义客户端配置
ManagedChannel channel = ManagedChannelBuilder.forAddress("localhost", 9090)
        .maxInboundMessageSize(4 * 1024 * 1024) // 4MB
        .keepAliveTime(30, TimeUnit.SECONDS)
        .keepAliveTimeout(5, TimeUnit.SECONDS)
        .usePlaintext()
        .build();
```

## 故障排除

### 1. 依赖问题

如果仍然无法导入 gRPC 类，请检查：

- Maven 依赖是否正确添加
- 项目是否正确编译
- 生成的 gRPC 文件是否存在

### 2. 编译问题

如果编译失败，请检查：

- Protobuf 插件配置是否正确
- 操作系统检测插件是否安装
- Java 版本是否兼容

### 3. 运行时问题

如果运行时出错，请检查：

- 端口是否被占用
- 网络连接是否正常
- 日志中的错误信息

## 最佳实践

### 1. 错误处理

```java
@Override
public void onError(Throwable t) {
    log.error("gRPC stream error", t);
    // 实现错误恢复逻辑
}
```

### 2. 资源管理

```java
// 确保正确关闭资源
try {
    // 使用 gRPC 服务
} finally {
    if (channel != null && !channel.isShutdown()) {
        channel.shutdown();
    }
}
```

### 3. 性能优化

```java
// 使用连接池
private final ConcurrentHashMap<String, ManagedChannel> channelPool = new ConcurrentHashMap<>();

public ManagedChannel getChannel(String address) {
    return channelPool.computeIfAbsent(address, addr -> 
        ManagedChannelBuilder.forTarget(addr)
            .usePlaintext()
            .build());
}
```

## 总结

通过以上步骤，您可以成功集成 gRPC 到 TCP 扩展中：

1. ✅ 添加 gRPC 依赖
2. ✅ 配置 Protobuf 编译插件
3. ✅ 定义 Protobuf 服务
4. ✅ 生成 gRPC 代码
5. ✅ 实现 gRPC 服务
6. ✅ 测试 gRPC 功能

现在 `TcpServiceGrpc.java` 文件应该可以正常导入和使用 gRPC 相关的类了。
