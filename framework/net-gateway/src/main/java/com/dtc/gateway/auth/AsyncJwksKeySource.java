package com.dtc.gateway.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.ParseException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * 基于 JDK 21 异步 {@link HttpClient} 的 OIDC JWKS 公钥源。
 * <ul>
 *   <li>热路径通过 {@link AtomicReference}&lt;{@link JWKSet}&gt; 100% 纯内存无锁读取，绝不在 IO/分片线程阻塞；</li>
 *   <li>支持直接拉取 {@code /oauth2/jwks} 或经 {@code /.well-known/openid-configuration} 自动发现 {@code jwks_uri}；</li>
 *   <li>遇到未知 {@code kid} 时触发 <strong>10 秒冷却锁（10_000ms）</strong> 防击穿后台异步重拉；</li>
 *   <li>远端抖动或返回非法响应时保留内存既有公钥集容灾（Stale-While-Revalidate）。</li>
 * </ul>
 */
public class AsyncJwksKeySource implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AsyncJwksKeySource.class);
    public static final long DEFAULT_UNKNOWN_KID_COOLDOWN_MS = 10_000L;

    private final AtomicReference<JWKSet> cachedJwkSet = new AtomicReference<>();
    private final AtomicReference<String> resolvedJwksUri = new AtomicReference<>();
    private final AtomicReference<CompletableFuture<Boolean>> inFlightRefresh = new AtomicReference<>();
    private final AtomicLong lastCooldownTriggerMs = new AtomicLong(0L);
    private final AtomicLong refreshExecutionCount = new AtomicLong(0L);

    private final String configuredDiscoveryUri;
    private final long unknownKidCooldownMillis;
    private final LongSupplier millisClock;
    private final HttpClient httpClient;
    private final Supplier<CompletableFuture<String>> customJwksJsonFetcher;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private ScheduledExecutorService scheduler;

    public AsyncJwksKeySource(
            String jwksUri,
            String oidcDiscoveryUri,
            long unknownKidCooldownMillis,
            LongSupplier millisClock) {
        this(jwksUri, oidcDiscoveryUri, unknownKidCooldownMillis, millisClock, null, null);
    }

    public AsyncJwksKeySource(
            String jwksUri,
            String oidcDiscoveryUri,
            long unknownKidCooldownMillis,
            LongSupplier millisClock,
            JWKSet initialJwkSet,
            Supplier<CompletableFuture<String>> customJwksJsonFetcher) {
        if (jwksUri != null && !jwksUri.isBlank()) {
            this.resolvedJwksUri.set(jwksUri.trim());
        }
        this.configuredDiscoveryUri = oidcDiscoveryUri == null ? "" : oidcDiscoveryUri.trim();
        this.unknownKidCooldownMillis = unknownKidCooldownMillis > 0
                ? unknownKidCooldownMillis
                : DEFAULT_UNKNOWN_KID_COOLDOWN_MS;
        this.millisClock = Objects.requireNonNull(millisClock, "millisClock");
        if (initialJwkSet != null) {
            this.cachedJwkSet.set(initialJwkSet);
        }
        this.customJwksJsonFetcher = customJwksJsonFetcher;
        this.httpClient = (customJwksJsonFetcher == null)
                ? HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .build()
                : null;
    }

    /**
     * 启动定时后台异步刷新线程（若配置了周期）。
     */
    public synchronized void startPeriodicRefresh(long intervalSeconds) {
        if (intervalSeconds <= 0 || scheduler != null) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "dtc-gateway-jwks-refresher");
            t.setDaemon(true);
            return t;
        });
        // 首次立即异步预热一次
        refreshAsync();
        scheduler.scheduleWithFixedDelay(this::refreshAsync, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
    }

    /**
     * 纯内存无锁读取指定 {@code kid}（及期望签名算法）的公钥；若未命中则按 10s 冷却锁异步触发后台重拉并立即返回 {@code null}。
     */
    public JWK resolveKeyNonBlocking(String kid) {
        return resolveKeyNonBlocking(kid, null);
    }

    public JWK resolveKeyNonBlocking(String kid, JWSAlgorithm expectedAlg) {
        JWK found = findInCache(kid, expectedAlg);
        if (found != null) {
            return found;
        }
        triggerCooldownRefreshAsync();
        return null;
    }

    /**
     * 仅从当前内存快照查找（不触发异步刷新）。
     */
    public JWK findInCache(String kid) {
        return findInCache(kid, null);
    }

    public JWK findInCache(String kid, JWSAlgorithm expectedAlg) {
        return selectMatchingKey(cachedJwkSet.get(), kid, expectedAlg);
    }

    /**
     * 从 {@link JWKSet} 中按 {@code kid} 与 JWS 算法精确匹配候选公钥（无 {@code kid} 时按算法类型过滤而非盲取首元素）。
     */
    public static JWK selectMatchingKey(JWKSet snapshot, String kid, JWSAlgorithm expectedAlg) {
        if (snapshot == null) {
            return null;
        }
        List<JWK> keys = snapshot.getKeys();
        if (keys.isEmpty()) {
            return null;
        }
        if (kid != null && !kid.isBlank()) {
            for (JWK key : keys) {
                if (kid.equals(key.getKeyID()) && isKeyCompatibleWithAlgorithm(key, expectedAlg)) {
                    return key;
                }
            }
            return null;
        }
        for (JWK key : keys) {
            if (isKeyCompatibleWithAlgorithm(key, expectedAlg)) {
                return key;
            }
        }
        return null;
    }

    private static boolean isKeyCompatibleWithAlgorithm(JWK key, JWSAlgorithm expectedAlg) {
        if (key == null) {
            return false;
        }
        if (expectedAlg == null) {
            return true;
        }
        if (JWSAlgorithm.ES256.equals(expectedAlg)) {
            return key instanceof ECKey ec
                    && Curve.P_256.equals(ec.getCurve())
                    && (key.getAlgorithm() == null || JWSAlgorithm.ES256.equals(key.getAlgorithm()));
        }
        if (JWSAlgorithm.RS256.equals(expectedAlg)) {
            return key instanceof RSAKey
                    && (key.getAlgorithm() == null || JWSAlgorithm.RS256.equals(key.getAlgorithm()));
        }
        return false;
    }

    /**
     * 未知 {@code kid} 触发的带 10s 冷却锁防击穿异步刷新。
     *
     * @return 若通过冷却窗口实际发起了异步拉取则完成时返回 {@code true}，处于冷却期内直接返回已完成 {@code false}
     */
    public CompletableFuture<Boolean> triggerCooldownRefreshAsync() {
        long now = millisClock.getAsLong();
        while (true) {
            long prev = lastCooldownTriggerMs.get();
            if (prev > 0L && (now - prev) < unknownKidCooldownMillis) {
                return CompletableFuture.completedFuture(false);
            }
            if (lastCooldownTriggerMs.compareAndSet(prev, now)) {
                break;
            }
        }
        return refreshAsync();
    }

    /**
     * 立即在后台发起一次无阻塞 JWKS 拉取并原子更新缓存（支持在途请求 SingleFlight 复用，失败时保留旧缓存容灾）。
     */
    public CompletableFuture<Boolean> refreshAsync() {
        CompletableFuture<Boolean> existing = inFlightRefresh.get();
        if (existing != null && !existing.isDone()) {
            return existing;
        }
        CompletableFuture<Boolean> promise = new CompletableFuture<>();
        if (!inFlightRefresh.compareAndSet(existing, promise)) {
            CompletableFuture<Boolean> current = inFlightRefresh.get();
            if (current != null) {
                return current;
            }
        }
        executeRefreshInternalAsync().whenComplete((ok, ex) -> {
            inFlightRefresh.compareAndSet(promise, null);
            if (ex != null) {
                promise.complete(false);
            } else {
                promise.complete(Boolean.TRUE.equals(ok));
            }
        });
        return promise;
    }

    private CompletableFuture<Boolean> executeRefreshInternalAsync() {
        if (customJwksJsonFetcher != null) {
            refreshExecutionCount.incrementAndGet();
            try {
                return customJwksJsonFetcher.get()
                        .thenApply(this::applyJwksJsonSafely)
                        .exceptionally(ex -> {
                            log.warn("Custom JWKS async refresh failed, keeping cached JWKSet", ex);
                            return false;
                        });
            } catch (Throwable t) {
                log.warn("Custom JWKS fetcher threw synchronously, keeping cached JWKSet", t);
                return CompletableFuture.completedFuture(false);
            }
        }

        String directUri = resolvedJwksUri.get();
        if (directUri != null && !directUri.isBlank()) {
            refreshExecutionCount.incrementAndGet();
            return fetchHttpTextAsync(directUri)
                    .thenApply(this::applyJwksJsonSafely)
                    .exceptionally(ex -> {
                        log.warn("Async JWKS refresh from {} failed, keeping stale JWKSet", directUri, ex);
                        return false;
                    });
        }

        if (!configuredDiscoveryUri.isEmpty()) {
            refreshExecutionCount.incrementAndGet();
            return fetchHttpTextAsync(configuredDiscoveryUri)
                    .thenCompose(discoveryJson -> {
                        String discoveredUri = extractJwksUriFromDiscovery(discoveryJson);
                        if (discoveredUri == null || discoveredUri.isBlank()) {
                            return CompletableFuture.completedFuture(false);
                        }
                        resolvedJwksUri.set(discoveredUri);
                        return fetchHttpTextAsync(discoveredUri).thenApply(this::applyJwksJsonSafely);
                    })
                    .exceptionally(ex -> {
                        log.warn("Async OIDC discovery from {} failed, keeping stale JWKSet", configuredDiscoveryUri, ex);
                        return false;
                    });
        }

        return CompletableFuture.completedFuture(false);
    }

    public void updateCachedJwkSet(JWKSet jwkSet) {
        if (jwkSet != null) {
            cachedJwkSet.set(jwkSet);
        }
    }

    public JWKSet getCachedJwkSet() {
        return cachedJwkSet.get();
    }

    public long getRefreshExecutionCount() {
        return refreshExecutionCount.get();
    }

    private CompletableFuture<String> fetchHttpTextAsync(String uri) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(uri))
                .timeout(Duration.ofSeconds(5))
                .header("Accept", "application/json")
                .GET()
                .build();
        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(resp -> {
                    if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                        throw new IllegalStateException("Unexpected HTTP status " + resp.statusCode() + " from " + uri);
                    }
                    return resp.body();
                });
    }

    private String extractJwksUriFromDiscovery(String discoveryJson) {
        try {
            JsonNode root = objectMapper.readTree(discoveryJson);
            JsonNode node = root.get("jwks_uri");
            return node != null && node.isTextual() ? node.asText() : null;
        } catch (Exception e) {
            log.warn("Failed to parse OIDC discovery document", e);
            return null;
        }
    }

    private boolean applyJwksJsonSafely(String jwksJson) {
        if (jwksJson == null || jwksJson.isBlank()) {
            return false;
        }
        try {
            JWKSet parsed = JWKSet.parse(jwksJson);
            if (parsed.getKeys().isEmpty()) {
                log.warn("Ignored empty JWKSet response to preserve cached keys");
                return false;
            }
            cachedJwkSet.set(parsed);
            return true;
        } catch (ParseException e) {
            log.warn("Failed to parse JWKS JSON, preserving previous JWKSet", e);
            return false;
        }
    }

    @Override
    public synchronized void close() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }
}
