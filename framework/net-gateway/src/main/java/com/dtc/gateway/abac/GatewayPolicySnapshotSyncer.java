package com.dtc.gateway.abac;

import com.dtc.gateway.auth.GatewaySecurityConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.Flow;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * {@code Cinaval IAM} 边缘级 ABAC 运行时快照后台异步同步器。
 * <ul>
 *   <li>后台定时异步轮询 {@code GET /api/iam/v1/runtime/snapshots/{appCode}}，携带 {@code If-None-Match} 版本号实现 304 零解析跳过；</li>
 *   <li>后台异步订阅 SSE {@code GET /api/iam/v1/runtime/events}，收到策略变更事件后立即触发异步快照增量拉取；</li>
 *   <li>快照在后台预编译 {@link SafeAbacConditionEvaluator} AST 后，通过 {@link AtomicReference} 原子切换至热路径。</li>
 * </ul>
 */
@Singleton
public class GatewayPolicySnapshotSyncer implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(GatewayPolicySnapshotSyncer.class);

    private final GatewaySecurityConfig config;
    private final GatewayOpcodeAuthorizer authorizer;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicReference<String> currentEtag = new AtomicReference<>("");
    private final AtomicBoolean running = new AtomicBoolean(false);
    private ScheduledExecutorService scheduler;

    @Inject
    public GatewayPolicySnapshotSyncer(GatewaySecurityConfig config, GatewayOpcodeAuthorizer authorizer) {
        this(config, authorizer, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build());
        if (config.isAbacEnabled()
                && ((config.getAbacSnapshotUri() != null && !config.getAbacSnapshotUri().isBlank())
                        || (config.getAbacEventsSseUri() != null && !config.getAbacEventsSseUri().isBlank()))) {
            start();
        }
    }

    public GatewayPolicySnapshotSyncer(
            GatewaySecurityConfig config,
            GatewayOpcodeAuthorizer authorizer,
            HttpClient httpClient) {
        this.config = Objects.requireNonNull(config, "config");
        this.authorizer = Objects.requireNonNull(authorizer, "authorizer");
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
    }

    public synchronized void start() {
        if (!config.isAbacEnabled() || !running.compareAndSet(false, true)) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "dtc-gateway-abac-syncer");
            t.setDaemon(true);
            return t;
        });
        long interval = Math.max(5L, config.getAbacPollIntervalSeconds());
        pollSnapshotAsync();
        scheduler.scheduleWithFixedDelay(this::pollSnapshotAsync, interval, interval, TimeUnit.SECONDS);

        String sseUri = config.getAbacEventsSseUri();
        if (sseUri != null && !sseUri.isBlank()) {
            subscribeSseEventsAsync(sseUri.trim());
        }
    }

    /**
     * 后台异步轮询一次策略快照（支持 {@code If-None-Match} / {@code 304 Not Modified}）。
     */
    public CompletableFuture<Boolean> pollSnapshotAsync() {
        String rawTemplate = config.getAbacSnapshotUri();
        if (rawTemplate == null || rawTemplate.isBlank()) {
            return CompletableFuture.completedFuture(false);
        }
        String appCode = config.getAbacAppCode() == null ? "game-gateway" : config.getAbacAppCode();
        String uri = rawTemplate.replace("{appCode}", appCode);

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                .uri(URI.create(uri))
                .timeout(Duration.ofSeconds(5))
                .header("Accept", "application/json")
                .GET();
        String etag = currentEtag.get();
        if (etag != null && !etag.isBlank()) {
            reqBuilder.header("If-None-Match", etag);
        }

        return httpClient.sendAsync(reqBuilder.build(), HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    int status = response.statusCode();
                    if (status == 304) {
                        return false;
                    }
                    if (status < 200 || status >= 300) {
                        log.warn("ABAC snapshot endpoint {} returned HTTP {}", uri, status);
                        return false;
                    }
                    String responseEtag = response.headers().firstValue("ETag").orElse("");
                    return applySnapshotJson(response.body(), responseEtag);
                })
                .exceptionally(ex -> {
                    log.warn("ABAC snapshot async poll failed, retaining active snapshot", ex);
                    return false;
                });
    }

    /**
     * 解析并原子生效策略快照 JSON（可供测试直接喂入快照文本）。
     */
    public boolean applySnapshotJson(String json, String etagHeader) {
        if (json == null || json.isBlank()) {
            return false;
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            String version = textOrDefault(root, "version", etagHeader == null ? "" : etagHeader);
            String appCode = textOrDefault(root, "appCode", config.getAbacAppCode());
            List<AbacPolicyRule> compiledRules = new ArrayList<>();

            JsonNode rulesNode = root.get("rules");
            if (rulesNode != null && rulesNode.isArray()) {
                for (JsonNode item : rulesNode) {
                    AbacPolicyRule parsedRule = parseSingleRule(item, appCode);
                    if (parsedRule != null) {
                        compiledRules.add(parsedRule);
                    }
                }
            }
            AbacPolicyRule.Snapshot snapshot = new AbacPolicyRule.Snapshot(version, appCode, compiledRules);
            authorizer.updateSnapshot(snapshot);
            if (etagHeader != null && !etagHeader.isBlank()) {
                currentEtag.set(etagHeader);
            } else if (!version.isBlank()) {
                currentEtag.set("\"" + version + "\"");
            }
            return true;
        } catch (Exception e) {
            log.warn("Failed to parse ABAC policy snapshot JSON, keeping previous snapshot", e);
            return false;
        }
    }

    private AbacPolicyRule parseSingleRule(JsonNode item, String defaultAppCode) {
        try {
            String id = textOrDefault(item, "id", "rule-" + System.nanoTime());
            String effectStr = textOrDefault(item, "effect", "ALLOW").toUpperCase(Locale.ROOT);
            AbacPolicyRule.Effect effect = "DENY".equals(effectStr)
                    ? AbacPolicyRule.Effect.DENY
                    : AbacPolicyRule.Effect.ALLOW;

            Long tenantId = null;
            JsonNode tenantNode = item.get("tenantId");
            if (tenantNode != null && !tenantNode.isNull()) {
                tenantId = tenantNode.asLong();
            }

            String ruleAppCode = textOrDefault(item, "appCode", defaultAppCode);
            Set<String> roles = new HashSet<>();
            JsonNode rolesNode = item.get("roles");
            if (rolesNode != null && rolesNode.isArray()) {
                for (JsonNode r : rolesNode) {
                    if (r.isTextual() && !r.asText().isBlank()) {
                        roles.add(r.asText().trim());
                    }
                }
            }
            String singleRole = textOrDefault(item, "role", "");
            if (!singleRole.isBlank()) {
                roles.add(singleRole);
            }

            Set<Long> userIds = new HashSet<>();
            JsonNode subsNode = item.get("userIds");
            if (subsNode != null && subsNode.isArray()) {
                for (JsonNode u : subsNode) {
                    if (u.canConvertToLong()) {
                        userIds.add(u.asLong());
                    }
                }
            }
            JsonNode singleSub = item.get("sub");
            if (singleSub != null && singleSub.canConvertToLong()) {
                userIds.add(singleSub.asLong());
            }

            String resource = textOrDefault(item, "resource", "*");
            String cond = textOrDefault(item, "cond", textOrDefault(item, "condition", ""));

            return AbacPolicyRule.of(
                    id,
                    effect,
                    tenantId,
                    ruleAppCode,
                    roles,
                    userIds,
                    resource,
                    cond.isBlank() ? null : cond,
                    authorizer.getEvaluator());
        } catch (AbacExpressionException e) {
            log.warn("Rejected unsafe/oversized ABAC rule during snapshot sync: {}", e.getMessage());
            return null;
        }
    }

    private void subscribeSseEventsAsync(String sseUri) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(sseUri))
                .header("Accept", "text/event-stream")
                .GET()
                .build();

        httpClient.sendAsync(request, HttpResponse.BodyHandlers.fromLineSubscriber(new Flow.Subscriber<>() {
            private Flow.Subscription subscription;

            @Override
            public void onSubscribe(Flow.Subscription subscription) {
                this.subscription = subscription;
                subscription.request(Long.MAX_VALUE);
            }

            @Override
            public void onNext(String line) {
                if (!running.get()) {
                    if (subscription != null) {
                        subscription.cancel();
                    }
                    return;
                }
                if (line != null && line.startsWith("data:")) {
                    String payload = line.substring("data:".length()).trim();
                    String appCode = config.getAbacAppCode();
                    if (payload.isEmpty() || appCode == null || payload.contains(appCode) || payload.contains("*")) {
                        pollSnapshotAsync();
                    }
                }
            }

            @Override
            public void onError(Throwable throwable) {
                if (running.get() && scheduler != null && !scheduler.isShutdown()) {
                    log.debug("ABAC SSE stream disconnected, scheduling reconnect in 5s", throwable);
                    scheduler.schedule(() -> {
                        if (running.get()) {
                            subscribeSseEventsAsync(sseUri);
                        }
                    }, 5, TimeUnit.SECONDS);
                }
            }

            @Override
            public void onComplete() {
                if (running.get() && scheduler != null && !scheduler.isShutdown()) {
                    scheduler.schedule(() -> {
                        if (running.get()) {
                            subscribeSseEventsAsync(sseUri);
                        }
                    }, 5, TimeUnit.SECONDS);
                }
            }
        }));
    }

    private static String textOrDefault(JsonNode parent, String field, String fallback) {
        if (parent == null) {
            return fallback;
        }
        JsonNode node = parent.get(field);
        return (node != null && !node.isNull() && !node.asText().isBlank()) ? node.asText().trim() : fallback;
    }

    public String getCurrentEtag() {
        return currentEtag.get();
    }

    public boolean isRunning() {
        return running.get();
    }

    @PreDestroy
    @Override
    public synchronized void close() {
        running.set(false);
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }
}
