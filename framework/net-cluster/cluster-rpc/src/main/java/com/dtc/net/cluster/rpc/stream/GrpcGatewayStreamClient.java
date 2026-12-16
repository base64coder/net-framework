package com.dtc.net.cluster.rpc.stream;

import com.dtc.net.cluster.rpc.proto.ControlAck;
import com.dtc.net.cluster.rpc.proto.DownstreamEnvelope;
import com.dtc.net.cluster.rpc.proto.GatewayTransportServiceGrpc;
import com.dtc.net.cluster.rpc.proto.UpstreamEnvelope;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.ClientCallStreamObserver;
import io.grpc.stub.ClientResponseObserver;
import io.grpc.stub.StreamObserver;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 标准 gRPC 双向流网关传输客户端
 * <ul>
 *     <li>维护 {@code host:port -> StreamSession} 双向流连接池与底层 {@link ManagedChannel}；</li>
 *     <li>支持 {@link ClientCallStreamObserver#isReady()} 背压感知与上限保护；</li>
 *     <li>流异常断开时自动清理会话状态并执行指数退避重连守卫；</li>
 *     <li>收到后端 {@link DownstreamEnvelope} 时立即回调所有已注册的 {@link DownstreamEnvelopeHandler}；</li>
 *     <li>提供 {@link #pushDirect(String, int, DownstreamEnvelope)} 供跨网关直接发送顶号踢人/单推控制指令。</li>
 * </ul>
 */
@Singleton
public class GrpcGatewayStreamClient implements GatewayStreamTransport, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(GrpcGatewayStreamClient.class);
    public static final int DEFAULT_MAX_MESSAGE_BYTES = 16 * 1024 * 1024;
    public static final int DEFAULT_MAX_BACKPRESSURE_BUFFER = 4096;
    public static final long DEFAULT_INITIAL_BACKOFF_MS = 50L;
    public static final long DEFAULT_MAX_BACKOFF_MS = 5000L;

    private final Map<String, ManagedChannel> channels = new ConcurrentHashMap<>();
    private final Map<String, StreamSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, ReconnectState> reconnectStates = new ConcurrentHashMap<>();
    private final List<DownstreamEnvelopeHandler> downstreamHandlers = new CopyOnWriteArrayList<>();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private final int maxBackpressureBuffer;
    private volatile long initialBackoffMs = DEFAULT_INITIAL_BACKOFF_MS;
    private volatile long maxBackoffMs = DEFAULT_MAX_BACKOFF_MS;

    public GrpcGatewayStreamClient() {
        this(DEFAULT_MAX_BACKPRESSURE_BUFFER);
    }

    public GrpcGatewayStreamClient(int maxBackpressureBuffer) {
        if (maxBackpressureBuffer <= 0) {
            throw new IllegalArgumentException("maxBackpressureBuffer must be positive");
        }
        this.maxBackpressureBuffer = maxBackpressureBuffer;
    }

    @Override
    public boolean sendUpstream(String targetHost, int targetPort, UpstreamEnvelope envelope) {
        if (closed.get() || envelope == null || targetHost == null || targetHost.isBlank() || targetPort <= 0) {
            return false;
        }
        String targetKey = targetKey(targetHost, targetPort);
        ReconnectState backoff = reconnectStates.get(targetKey);
        if (backoff != null && !backoff.canAttemptNow()) {
            log.debug("Target {} is in reconnect backoff window (attempt={}), dropping upstream requestId={}",
                    targetKey, backoff.attempts(), envelope.getRequestId());
            return false;
        }

        StreamSession session = getOrOpenSession(targetKey, targetHost, targetPort);
        if (session == null) {
            return false;
        }
        return session.writeUpstream(envelope);
    }

    @Override
    public void registerDownstreamHandler(DownstreamEnvelopeHandler handler) {
        if (handler != null) {
            downstreamHandlers.add(handler);
        }
    }

    public void unregisterDownstreamHandler(DownstreamEnvelopeHandler handler) {
        if (handler != null) {
            downstreamHandlers.remove(handler);
        }
    }

    /**
     * 跨网关或控制面直推指令（如异地登录顶号 KICK_SESSION / 跨节点单推）
     */
    public CompletableFuture<ControlAck> pushDirect(String host, int port, DownstreamEnvelope envelope) {
        Objects.requireNonNull(envelope, "envelope must not be null");
        if (closed.get()) {
            return CompletableFuture.failedFuture(new IllegalStateException("GrpcGatewayStreamClient is closed"));
        }
        if (host == null || host.isBlank() || port <= 0) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Invalid target endpoint " + host + ":" + port));
        }

        String key = targetKey(host, port);
        ManagedChannel channel = getOrCreateChannel(key, host, port);
        CompletableFuture<ControlAck> future = new CompletableFuture<>();

        GatewayTransportServiceGrpc.newStub(channel)
                .withDeadlineAfter(5, TimeUnit.SECONDS)
                .pushDownstream(envelope, new StreamObserver<>() {
                    @Override
                    public void onNext(ControlAck value) {
                        future.complete(value);
                    }

                    @Override
                    public void onError(Throwable t) {
                        future.completeExceptionally(t);
                    }

                    @Override
                    public void onCompleted() {
                        if (!future.isDone()) {
                            future.complete(ControlAck.newBuilder().setAccepted(true).build());
                        }
                    }
                });
        return future;
    }

    public void setBackoffPolicy(long initialBackoffMs, long maxBackoffMs) {
        this.initialBackoffMs = Math.max(0L, initialBackoffMs);
        this.maxBackoffMs = Math.max(this.initialBackoffMs, maxBackoffMs);
    }

    public void resetBackoff(String host, int port) {
        reconnectStates.remove(targetKey(host, port));
    }

    public int getActiveStreamCount() {
        return sessions.size();
    }

    private StreamSession getOrOpenSession(String targetKey, String host, int port) {
        StreamSession existing = sessions.get(targetKey);
        if (existing != null && existing.isActive()) {
            return existing;
        }
        if (existing != null) {
            sessions.remove(targetKey, existing);
        }

        return sessions.compute(targetKey, (key, current) -> {
            if (current != null && current.isActive()) {
                return current;
            }
            if (closed.get()) {
                return null;
            }
            try {
                ManagedChannel channel = getOrCreateChannel(key, host, port);
                StreamSession created = new StreamSession(key, channel);
                created.open();
                return created;
            } catch (Exception e) {
                recordStreamFailure(key, e);
                return null;
            }
        });
    }

    private ManagedChannel getOrCreateChannel(String targetKey, String host, int port) {
        return channels.compute(targetKey, (key, existing) -> {
            if (existing != null && !existing.isShutdown() && !existing.isTerminated()) {
                return existing;
            }
            return ManagedChannelBuilder.forAddress(host, port)
                    .usePlaintext()
                    .maxInboundMessageSize(DEFAULT_MAX_MESSAGE_BYTES)
                    .keepAliveTime(30, TimeUnit.SECONDS)
                    .keepAliveTimeout(10, TimeUnit.SECONDS)
                    .keepAliveWithoutCalls(true)
                    .build();
        });
    }

    private void dispatchDownstream(DownstreamEnvelope envelope) {
        for (DownstreamEnvelopeHandler handler : downstreamHandlers) {
            try {
                handler.onDownstream(envelope);
            } catch (Exception e) {
                log.error("DownstreamEnvelopeHandler threw exception for type={}, cmdId={}",
                        envelope.getType(), envelope.getCmdId(), e);
            }
        }
    }

    private void recordStreamFailure(String targetKey, Throwable cause) {
        if (closed.get()) {
            return;
        }
        ReconnectState updated = reconnectStates.compute(targetKey, (k, prev) -> {
            int nextAttempt = (prev == null) ? 1 : prev.attempts() + 1;
            long delay = computeBackoffDelayMs(nextAttempt);
            return new ReconnectState(nextAttempt, System.currentTimeMillis() + delay);
        });
        log.warn("gRPC BiDi stream to {} disconnected (attempt={}, retryInMs={}): {}",
                targetKey,
                updated.attempts(),
                Math.max(0L, updated.nextRetryEpochMs() - System.currentTimeMillis()),
                cause != null ? cause.getMessage() : "unknown");
    }

    private long computeBackoffDelayMs(int attempt) {
        if (initialBackoffMs <= 0L) {
            return 0L;
        }
        int shift = Math.min(Math.max(0, attempt - 1), 10);
        long delay = initialBackoffMs * (1L << shift);
        return Math.min(delay, maxBackoffMs);
    }

    private static String targetKey(String host, int port) {
        return host.trim() + ":" + port;
    }

    @PreDestroy
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        for (StreamSession session : sessions.values()) {
            session.closeGracefully();
        }
        sessions.clear();
        reconnectStates.clear();

        for (Map.Entry<String, ManagedChannel> entry : channels.entrySet()) {
            ManagedChannel channel = entry.getValue();
            try {
                channel.shutdown();
                if (!channel.awaitTermination(3, TimeUnit.SECONDS)) {
                    channel.shutdownNow();
                }
            } catch (InterruptedException e) {
                channel.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        channels.clear();
    }

    private final class StreamSession {
        private final String targetKey;
        private final ManagedChannel channel;
        private final Object writeLock = new Object();
        private final AtomicBoolean active = new AtomicBoolean(true);
        private final AtomicInteger unreadyBufferedCount = new AtomicInteger(0);
        private volatile ClientCallStreamObserver<UpstreamEnvelope> requestObserver;

        private StreamSession(String targetKey, ManagedChannel channel) {
            this.targetKey = targetKey;
            this.channel = channel;
        }

        private void open() {
            GatewayTransportServiceGrpc.GatewayTransportServiceStub stub =
                    GatewayTransportServiceGrpc.newStub(channel);

            ClientResponseObserver<UpstreamEnvelope, DownstreamEnvelope> responseObserver =
                    new ClientResponseObserver<>() {
                        @Override
                        public void beforeStart(ClientCallStreamObserver<UpstreamEnvelope> requestStream) {
                            StreamSession.this.requestObserver = requestStream;
                            requestStream.setOnReadyHandler(() -> {
                                unreadyBufferedCount.set(0);
                                reconnectStates.remove(targetKey);
                            });
                        }

                        @Override
                        public void onNext(DownstreamEnvelope value) {
                            reconnectStates.remove(targetKey);
                            dispatchDownstream(value);
                        }

                        @Override
                        public void onError(Throwable t) {
                            if (active.compareAndSet(true, false)) {
                                sessions.remove(targetKey, StreamSession.this);
                                recordStreamFailure(targetKey, t);
                            }
                        }

                        @Override
                        public void onCompleted() {
                            if (active.compareAndSet(true, false)) {
                                sessions.remove(targetKey, StreamSession.this);
                                reconnectStates.remove(targetKey);
                            }
                        }
                    };

            StreamObserver<UpstreamEnvelope> rawObserver = stub.openStream(responseObserver);
            if (this.requestObserver == null && rawObserver instanceof ClientCallStreamObserver<UpstreamEnvelope> callObs) {
                this.requestObserver = callObs;
            }
        }

        private boolean isActive() {
            return active.get() && !channel.isShutdown() && !channel.isTerminated();
        }

        private boolean writeUpstream(UpstreamEnvelope envelope) {
            if (!isActive()) {
                return false;
            }
            ClientCallStreamObserver<UpstreamEnvelope> observer = this.requestObserver;
            if (observer == null) {
                return false;
            }

            if (observer.isReady()) {
                unreadyBufferedCount.set(0);
            } else {
                int buffered = unreadyBufferedCount.incrementAndGet();
                if (buffered > maxBackpressureBuffer) {
                    unreadyBufferedCount.decrementAndGet();
                    log.warn("gRPC BiDi stream {} backpressure limit reached (buffered>{}), rejecting upstream seqId={}",
                            targetKey, maxBackpressureBuffer, envelope.getSeqId());
                    return false;
                }
            }

            synchronized (writeLock) {
                if (!active.get()) {
                    return false;
                }
                try {
                    observer.onNext(envelope);
                    return true;
                } catch (RuntimeException e) {
                    if (active.compareAndSet(true, false)) {
                        sessions.remove(targetKey, this);
                        recordStreamFailure(targetKey, e);
                    }
                    return false;
                }
            }
        }

        private void closeGracefully() {
            if (active.compareAndSet(true, false)) {
                ClientCallStreamObserver<UpstreamEnvelope> observer = this.requestObserver;
                if (observer != null) {
                    synchronized (writeLock) {
                        try {
                            observer.onCompleted();
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
        }
    }

    private record ReconnectState(int attempts, long nextRetryEpochMs) {
        boolean canAttemptNow() {
            return System.currentTimeMillis() >= nextRetryEpochMs;
        }
    }
}
