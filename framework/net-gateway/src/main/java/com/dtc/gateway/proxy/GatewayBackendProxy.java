package com.dtc.gateway.proxy;

import com.dtc.api.spi.GatewayTokenVerifier.VerifiedPrincipal;
import com.dtc.core.cluster.registry.ServiceDiscovery;
import com.dtc.core.cluster.registry.ServiceInstance;
import com.dtc.gateway.auth.GatewaySecurityConfig;
import com.dtc.gateway.protocol.CompressionType;
import com.dtc.gateway.protocol.DualStackFrameWriter;
import com.dtc.gateway.protocol.GamePacket;
import com.dtc.gateway.protocol.GamePacketCodec;
import com.dtc.gateway.protocol.GatewayProtocolException;
import com.dtc.gateway.session.GameSession;
import com.dtc.net.cluster.loadbalance.LoadBalancer;
import com.dtc.net.cluster.loadbalance.RoundRobinLoadBalancer;
import com.dtc.net.cluster.rpc.proto.UpstreamEnvelope;
import com.dtc.net.cluster.rpc.stream.GatewayStreamTransport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.protobuf.ByteString;
import io.netty.channel.Channel;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 网关 → 后端集群双向流异步转发代理。
 * <ul>
 *   <li>构造与 {@code Cinaval AuthUser} 100% 同构的 {@link UpstreamEnvelope} 结构化身份头；</li>
 *   <li>仅当模块命中白名单时才填入 {@code rawAccessToken}；</li>
 *   <li>有状态模块优先直投 {@code session.getBoundRoomNodeId()}，无状态模块经本地订阅缓存的 {@link ServiceDiscovery} + {@link LoadBalancer} 非阻塞寻址。</li>
 * </ul>
 */
@Singleton
public class GatewayBackendProxy {

    private static final Logger log = LoggerFactory.getLogger(GatewayBackendProxy.class);

    private final GatewaySecurityConfig config;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ConcurrentHashMap<String, List<ServiceInstance>> serviceInstanceCache = new ConcurrentHashMap<>();
    private final Set<String> subscribedServices = ConcurrentHashMap.newKeySet();

    private volatile GatewayStreamTransport streamTransport;
    private volatile ServiceDiscovery serviceDiscovery;
    private volatile LoadBalancer loadBalancer = new RoundRobinLoadBalancer();

    @Inject
    public GatewayBackendProxy(GatewaySecurityConfig config) {
        this.config = Objects.requireNonNull(config, "config");
    }

    @com.google.inject.Inject(optional = true)
    public void setStreamTransport(GatewayStreamTransport streamTransport) {
        this.streamTransport = streamTransport;
    }

    @com.google.inject.Inject(optional = true)
    public void setServiceDiscovery(ServiceDiscovery serviceDiscovery) {
        this.serviceDiscovery = serviceDiscovery;
    }

    @com.google.inject.Inject(optional = true)
    public void setLoadBalancer(LoadBalancer loadBalancer) {
        if (loadBalancer != null) {
            this.loadBalancer = loadBalancer;
        }
    }

    public GatewayStreamTransport getStreamTransport() {
        return streamTransport;
    }

    /**
     * 组装与 {@code Cinaval AuthUser} 同构的 {@link UpstreamEnvelope}。
     */
    public UpstreamEnvelope buildUpstreamEnvelope(Channel channel, GameSession session, GamePacket packet) {
        VerifiedPrincipal principal = session != null ? session.getPrincipal() : null;
        UpstreamEnvelope.Builder builder = UpstreamEnvelope.newBuilder()
                .setRequestId(UUID.randomUUID().toString())
                .setSessionId(session != null ? session.getSessionId() : "")
                .setGateId(nullToEmpty(config.getGateId()))
                .setModuleId(packet.moduleId())
                .setCmdId(packet.cmdId())
                .setSeqId(packet.seqId())
                .setClientIp(extractClientIp(channel))
                .setPayload(ByteString.copyFrom(packet.payload()));

        if (principal != null) {
            builder.setUserId(principal.userId())
                    .setTenantId(principal.tenantId() != null ? principal.tenantId() : 0L)
                    .setAppCode(nullToEmpty(principal.appCode()))
                    .setClientType(session.getClientType())
                    .setAttrsJson(serializeAttributes(principal.attributes()));
            if (principal.orgIds() != null && !principal.orgIds().isEmpty()) {
                builder.addAllOrgIds(principal.orgIds());
            }
            if (principal.roles() != null && !principal.roles().isEmpty()) {
                builder.addAllRoles(principal.roles());
            }
            if (principal.permissions() != null && !principal.permissions().isEmpty()) {
                builder.addAllPerms(principal.permissions());
            }
            if (config.isRawTokenWhitelisted(packet.moduleId())) {
                String rawToken = session.getRawAccessToken();
                if (rawToken != null && !rawToken.isBlank()) {
                    builder.setRawAccessToken(rawToken);
                }
            }
        }
        return builder.build();
    }

    /**
     * 非阻塞选路并经 {@link GatewayStreamTransport} 异步转发至后端服。
     */
    public boolean forwardUpstream(Channel channel, GameSession session, GamePacket packet, GamePacketCodec codec) {
        GatewayStreamTransport transport = this.streamTransport;
        if (transport == null) {
            writeBackendUnavailable(channel, packet, codec, "No GatewayStreamTransport configured");
            return false;
        }

        String serviceName = config.resolveServiceName(packet.moduleId());
        HostAndPort target = resolveTargetNode(serviceName, session, packet.moduleId());
        if (target == null) {
            writeBackendUnavailable(channel, packet, codec, "No available backend node for " + serviceName);
            return false;
        }

        UpstreamEnvelope envelope = buildUpstreamEnvelope(channel, session, packet);
        boolean sent = transport.sendUpstream(target.host(), target.port(), envelope);
        if (!sent) {
            if (session != null && config.isStatefulModule(packet.moduleId()) && session.getBoundRoomNodeId() != null) {
                session.unbindRoom();
            }
            writeBackendUnavailable(channel, packet, codec, "Backend stream unavailable: " + target);
            return false;
        }
        return true;
    }

    private HostAndPort resolveTargetNode(String serviceName, GameSession session, int moduleId) {
        List<ServiceInstance> healthyInstances = resolveHealthyInstancesNonBlocking(serviceName);

        // 1. 有状态模块且当前会话已绑定 roomNodeId：优先定点直投
        if (session != null && config.isStatefulModule(moduleId)) {
            String boundRoomNode = session.getBoundRoomNodeId();
            if (boundRoomNode != null && !boundRoomNode.isBlank()) {
                for (ServiceInstance inst : healthyInstances) {
                    String hostPort = inst.getHost() + ":" + inst.getPort();
                    if (boundRoomNode.equals(inst.getServiceId()) || boundRoomNode.equals(hostPort)) {
                        return new HostAndPort(inst.getHost(), inst.getPort());
                    }
                }
                HostAndPort direct = tryParseHostPort(boundRoomNode);
                if (direct != null) {
                    return direct;
                }
                // 绑定的房间节点已下线，解除旧粘性绑定并快速报错
                session.unbindRoom();
                return null;
            }
        }

        // 2. 无状态模块或首次进入有状态模块：通过 LoadBalancer 选路
        if (healthyInstances.isEmpty()) {
            return null;
        }
        String routingKey = (session != null && session.getUserId() > 0)
                ? String.valueOf(session.getUserId())
                : "";
        ServiceInstance selected = loadBalancer.select(healthyInstances, routingKey);
        if (selected == null) {
            return null;
        }
        return new HostAndPort(selected.getHost(), selected.getPort());
    }

    private List<ServiceInstance> resolveHealthyInstancesNonBlocking(String serviceName) {
        ServiceDiscovery discovery = this.serviceDiscovery;
        if (discovery == null) {
            return Collections.emptyList();
        }
        if (subscribedServices.add(serviceName)) {
            CompletableFuture.runAsync(() ->
                            discovery.subscribe(serviceName, (name, updated) ->
                                    serviceInstanceCache.put(name, filterUpInstances(updated))))
                    .exceptionally(ex -> {
                        subscribedServices.remove(serviceName);
                        log.warn("Async service discovery subscribe failed for {}: {}", serviceName, ex.getMessage());
                        return null;
                    });
        }
        CompletableFuture<List<ServiceInstance>> future = discovery.getInstances(serviceName);
        if (future != null) {
            if (future.isDone() && !future.isCompletedExceptionally()) {
                List<ServiceInstance> immediate = filterUpInstances(future.getNow(Collections.emptyList()));
                serviceInstanceCache.put(serviceName, immediate);
                return immediate;
            }
            future.thenAccept(list -> serviceInstanceCache.put(serviceName, filterUpInstances(list)))
                    .exceptionally(ex -> {
                        log.debug("Async service discovery refresh failed for {}: {}", serviceName, ex.getMessage());
                        return null;
                    });
        }
        return serviceInstanceCache.getOrDefault(serviceName, Collections.emptyList());
    }

    private static List<ServiceInstance> filterUpInstances(List<ServiceInstance> raw) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyList();
        }
        List<ServiceInstance> up = new ArrayList<>(raw.size());
        for (ServiceInstance inst : raw) {
            if (inst != null
                    && inst.getHost() != null
                    && inst.getPort() > 0
                    && (inst.getStatus() == null || inst.getStatus() == ServiceInstance.InstanceStatus.UP)) {
                up.add(inst);
            }
        }
        return Collections.unmodifiableList(up);
    }

    private static HostAndPort tryParseHostPort(String raw) {
        int colon = raw.lastIndexOf(':');
        if (colon <= 0 || colon == raw.length() - 1) {
            return null;
        }
        String host = raw.substring(0, colon).trim();
        try {
            int port = Integer.parseInt(raw.substring(colon + 1).trim());
            return (!host.isEmpty() && port > 0 && port <= 65535) ? new HostAndPort(host, port) : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String serializeAttributes(Map<String, Object> attrs) {
        if (attrs == null || attrs.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(attrs);
        } catch (Exception e) {
            log.debug("Failed to serialize principal attributes", e);
            return "{}";
        }
    }

    private static String extractClientIp(Channel channel) {
        if (channel == null) {
            return "";
        }
        SocketAddress remote = channel.remoteAddress();
        if (remote instanceof InetSocketAddress inet) {
            return inet.getAddress() != null ? inet.getAddress().getHostAddress() : inet.getHostString();
        }
        return remote != null ? remote.toString() : "";
    }

    private static void writeBackendUnavailable(
            Channel channel,
            GamePacket req,
            GamePacketCodec codec,
            String message) {
        if (channel != null && channel.isActive() && codec != null) {
            GamePacket err = GamePacket.errorResponse(
                    req.moduleId(),
                    req.cmdId(),
                    req.seqId(),
                    GatewayProtocolException.ERR_BACKEND_UNAVAILABLE,
                    message);
            DualStackFrameWriter.writeAndFlushPacket(channel, err, codec, CompressionType.NONE);
        }
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private record HostAndPort(String host, int port) {
    }
}
