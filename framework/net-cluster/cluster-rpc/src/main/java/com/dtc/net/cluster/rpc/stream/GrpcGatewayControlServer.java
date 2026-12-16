package com.dtc.net.cluster.rpc.stream;

import com.dtc.net.cluster.rpc.proto.ControlAck;
import com.dtc.net.cluster.rpc.proto.DownstreamEnvelope;
import com.dtc.net.cluster.rpc.proto.GatewayTransportServiceGrpc;
import com.dtc.net.cluster.rpc.proto.UpstreamEnvelope;
import io.grpc.BindableService;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * 标准 gRPC {@code GatewayTransportService} 服务端模板
 * <p>可同时作为：</p>
 * <ol>
 *     <li><b>网关控制面服务端</b>：接收来自其他网关或业务服的 {@code PushDownstream}（单推 / 异地顶号踢人控制指令）；</li>
 *     <li><b>后端业务服（大厅服 / 房间服）双向流基座</b>：接收网关 {@code OpenStream} 并发上行 {@link UpstreamEnvelope}，
 *     并通过线程安全的下行通道实时反向推送 {@link DownstreamEnvelope}。</li>
 * </ol>
 * 支持传入端口 {@code 0} 动态分配随机空闲端口，并通过 {@link #getListeningPort()} 获取实际绑定端口。
 */
@Singleton
public class GrpcGatewayControlServer implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(GrpcGatewayControlServer.class);

    @FunctionalInterface
    public interface UpstreamEnvelopeProcessor {
        void onUpstream(UpstreamEnvelope envelope, StreamObserver<DownstreamEnvelope> downstreamObserver);
    }

    private final List<DownstreamEnvelopeHandler> controlHandlers = new CopyOnWriteArrayList<>();
    private final Set<ThreadSafeDownstreamObserver> activeStreams = ConcurrentHashMap.newKeySet();
    private final Map<String, ThreadSafeDownstreamObserver> gateStreams = new ConcurrentHashMap<>();

    private volatile UpstreamEnvelopeProcessor upstreamProcessor;
    private volatile Function<DownstreamEnvelope, ControlAck> customControlHandler;
    private Server server;

    public void setUpstreamProcessor(UpstreamEnvelopeProcessor upstreamProcessor) {
        this.upstreamProcessor = upstreamProcessor;
    }

    public void registerControlHandler(DownstreamEnvelopeHandler handler) {
        if (handler != null) {
            controlHandlers.add(handler);
        }
    }

    public void setCustomControlHandler(Function<DownstreamEnvelope, ControlAck> customControlHandler) {
        this.customControlHandler = customControlHandler;
    }

    public synchronized GrpcGatewayControlServer start(int port, BindableService... extraServices) {
        if (server != null && !server.isShutdown()) {
            return this;
        }
        try {
            ServerBuilder<?> builder = ServerBuilder.forPort(port)
                    .maxInboundMessageSize(GrpcGatewayStreamClient.DEFAULT_MAX_MESSAGE_BYTES)
                    .addService(new GatewayTransportServiceImpl());
            if (extraServices != null) {
                for (BindableService extra : extraServices) {
                    if (extra != null) {
                        builder.addService(extra);
                    }
                }
            }
            this.server = builder.build().start();
            log.info("GrpcGatewayControlServer started on port {}", server.getPort());
            return this;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to start GrpcGatewayControlServer on port " + port, e);
        }
    }

    public synchronized int getListeningPort() {
        return server != null ? server.getPort() : -1;
    }

    public synchronized boolean isRunning() {
        return server != null && !server.isShutdown() && !server.isTerminated();
    }

    /**
     * 向指定 gateId 的活跃双向流发送下行信封；若未找到精确 gateId 则向所有活跃连接广播。
     */
    public boolean pushToGateway(String gateId, DownstreamEnvelope envelope) {
        if (envelope == null) {
            return false;
        }
        if (gateId != null && !gateId.isBlank()) {
            ThreadSafeDownstreamObserver target = gateStreams.get(gateId);
            if (target != null && !target.closed) {
                target.onNext(envelope);
                return true;
            }
        }
        return broadcastToAllGateways(envelope) > 0;
    }

    /**
     * 向当前所有已建立 OpenStream 的网关节点推送下行信封
     */
    public int broadcastToAllGateways(DownstreamEnvelope envelope) {
        if (envelope == null) {
            return 0;
        }
        int sent = 0;
        for (ThreadSafeDownstreamObserver observer : activeStreams) {
            if (!observer.closed) {
                observer.onNext(envelope);
                sent++;
            }
        }
        return sent;
    }

    public synchronized void stop() {
        for (ThreadSafeDownstreamObserver stream : activeStreams) {
            stream.completeSilently();
        }
        activeStreams.clear();
        gateStreams.clear();

        if (server != null && !server.isShutdown()) {
            server.shutdown();
            try {
                if (!server.awaitTermination(3, TimeUnit.SECONDS)) {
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

    private final class GatewayTransportServiceImpl extends GatewayTransportServiceGrpc.GatewayTransportServiceImplBase {

        @Override
        public StreamObserver<UpstreamEnvelope> openStream(StreamObserver<DownstreamEnvelope> responseObserver) {
            ThreadSafeDownstreamObserver safeDownstream = new ThreadSafeDownstreamObserver(responseObserver);
            activeStreams.add(safeDownstream);

            return new StreamObserver<>() {
                private volatile String boundGateId;

                @Override
                public void onNext(UpstreamEnvelope envelope) {
                    String gateId = envelope.getGateId();
                    if (gateId != null && !gateId.isBlank() && !gateId.equals(boundGateId)) {
                        boundGateId = gateId;
                        gateStreams.put(gateId, safeDownstream);
                    }
                    UpstreamEnvelopeProcessor processor = upstreamProcessor;
                    if (processor != null) {
                        try {
                            processor.onUpstream(envelope, safeDownstream);
                        } catch (Exception e) {
                            log.error("Error processing UpstreamEnvelope requestId={}, module={}, cmd={}",
                                    envelope.getRequestId(), envelope.getModuleId(), envelope.getCmdId(), e);
                        }
                    }
                }

                @Override
                public void onError(Throwable t) {
                    cleanup();
                    log.debug("Gateway BiDi stream closed with error (gateId={}): {}", boundGateId, t.getMessage());
                }

                @Override
                public void onCompleted() {
                    cleanup();
                    safeDownstream.onCompleted();
                }

                private void cleanup() {
                    activeStreams.remove(safeDownstream);
                    if (boundGateId != null) {
                        gateStreams.remove(boundGateId, safeDownstream);
                    }
                }
            };
        }

        @Override
        public void pushDownstream(DownstreamEnvelope request, StreamObserver<ControlAck> responseObserver) {
            try {
                for (DownstreamEnvelopeHandler handler : controlHandlers) {
                    handler.onDownstream(request);
                }
                ControlAck ack;
                Function<DownstreamEnvelope, ControlAck> custom = customControlHandler;
                if (custom != null) {
                    ack = custom.apply(request);
                } else {
                    ack = ControlAck.newBuilder()
                            .setAccepted(true)
                            .setMessage("OK")
                            .build();
                }
                responseObserver.onNext(ack);
                responseObserver.onCompleted();
            } catch (Exception e) {
                log.error("Error handling pushDownstream control command type={}", request.getType(), e);
                responseObserver.onNext(ControlAck.newBuilder()
                        .setAccepted(false)
                        .setMessage(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName())
                        .build());
                responseObserver.onCompleted();
            }
        }
    }

    /**
     * 保证多线程并发回推 {@link DownstreamEnvelope} 时底层 gRPC {@link StreamObserver} 串行安全写出
     */
    private static final class ThreadSafeDownstreamObserver implements StreamObserver<DownstreamEnvelope> {
        private final StreamObserver<DownstreamEnvelope> delegate;
        private final Object lock = new Object();
        private volatile boolean closed;

        private ThreadSafeDownstreamObserver(StreamObserver<DownstreamEnvelope> delegate) {
            this.delegate = delegate;
        }

        @Override
        public void onNext(DownstreamEnvelope value) {
            if (closed) {
                return;
            }
            synchronized (lock) {
                if (!closed) {
                    delegate.onNext(value);
                }
            }
        }

        @Override
        public void onError(Throwable t) {
            synchronized (lock) {
                if (!closed) {
                    closed = true;
                    delegate.onError(t);
                }
            }
        }

        @Override
        public void onCompleted() {
            synchronized (lock) {
                if (!closed) {
                    closed = true;
                    delegate.onCompleted();
                }
            }
        }

        private void completeSilently() {
            synchronized (lock) {
                if (!closed) {
                    closed = true;
                    try {
                        delegate.onCompleted();
                    } catch (Exception ignored) {
                    }
                }
            }
        }
    }
}
