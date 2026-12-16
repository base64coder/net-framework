package com.dtc.gateway.auth;

import com.dtc.core.bootstrap.config.ConfigurationService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 游戏网关全局安全、鉴权、会话、限流与代理配置。
 * 支持从 {@link ConfigurationService}（{@code application.yml}）自动加载，亦可通过编程式 Builder 构建供单元测试使用。
 */
@Singleton
public class GatewaySecurityConfig {

    public enum JwtMode {
        JWKS,
        PUBLIC_KEY,
        HS256
    }

    private String gateId = "gate-1";
    private JwtMode jwtMode = JwtMode.JWKS;
    private String jwksUri = "";
    private String oidcDiscoveryUri = "";
    private String expectedIssuer = "";
    private String expectedAudience = "";
    private String staticPublicKey = "";
    private String hs256Secret = "";
    private long jwksRefreshIntervalSeconds = 300L;
    private long jwksUnknownKidCooldownMillis = 10_000L;
    private long clockSkewSeconds = 30L;

    private long firstPacketAuthTimeoutMillis = 5_000L;
    private long tokenExpiringRemindBeforeSeconds = 120L;
    private long tokenExpiredGraceSeconds = 60L;
    private long reconnectWindowSeconds = 60L;
    private int outboundReplayBufferCapacity = 128;

    private int rateLimitCapacity = 200;
    private double rateLimitPermitsPerSecond = 100.0;
    private int maxUncompressedSize = 1024 * 1024;

    private boolean abacEnabled = false;
    private String abacAppCode = "game-gateway";
    private String abacSnapshotUri = "";
    private String abacEventsSseUri = "";
    private long abacPollIntervalSeconds = 60L;

    private String redisUri = "";
    private String redisRevocationChannel = "iam:revocation:events";

    private final Set<Integer> rawTokenWhitelistModules = new HashSet<>();
    private final Set<Integer> statefulModules = new HashSet<>(Set.of(4));
    private final Map<Integer, String> moduleServiceMapping = new HashMap<>(Map.of(
            2, "lobby-service",
            3, "match-service",
            4, "room-service"
    ));

    public GatewaySecurityConfig() {
    }

    @Inject
    public GatewaySecurityConfig(ConfigurationService configService) {
        if (configService != null) {
            bindFrom(configService);
        }
    }

    public final void bindFrom(ConfigurationService cs) {
        this.gateId = cs.getConfiguration("dtc.gateway.id", this.gateId);
        String modeRaw = cs.getConfiguration("dtc.gateway.auth.jwt-mode", this.jwtMode.name());
        if (modeRaw != null && !modeRaw.isBlank()) {
            this.jwtMode = JwtMode.valueOf(modeRaw.trim().toUpperCase(Locale.ROOT));
        }
        this.jwksUri = cs.getConfiguration("dtc.gateway.auth.jwks-uri", this.jwksUri);
        this.oidcDiscoveryUri = cs.getConfiguration("dtc.gateway.auth.discovery-uri", this.oidcDiscoveryUri);
        this.expectedIssuer = cs.getConfiguration("dtc.gateway.auth.issuer", this.expectedIssuer);
        this.expectedAudience = cs.getConfiguration("dtc.gateway.auth.audience", this.expectedAudience);
        this.staticPublicKey = cs.getConfiguration("dtc.gateway.auth.public-key", this.staticPublicKey);
        this.hs256Secret = cs.getConfiguration("dtc.gateway.auth.hs256-secret", this.hs256Secret);
        this.jwksRefreshIntervalSeconds = parseLong(
                cs.getConfiguration("dtc.gateway.auth.jwks-refresh-seconds"), this.jwksRefreshIntervalSeconds);
        this.jwksUnknownKidCooldownMillis = parseLong(
                cs.getConfiguration("dtc.gateway.auth.jwks-cooldown-ms"), this.jwksUnknownKidCooldownMillis);
        this.clockSkewSeconds = parseLong(
                cs.getConfiguration("dtc.gateway.auth.clock-skew-seconds"), this.clockSkewSeconds);

        this.firstPacketAuthTimeoutMillis = parseLong(
                cs.getConfiguration("dtc.gateway.session.auth-timeout-ms"), this.firstPacketAuthTimeoutMillis);
        this.tokenExpiringRemindBeforeSeconds = parseLong(
                cs.getConfiguration("dtc.gateway.session.renew-remind-seconds"), this.tokenExpiringRemindBeforeSeconds);
        this.tokenExpiredGraceSeconds = parseLong(
                cs.getConfiguration("dtc.gateway.session.expired-grace-seconds"), this.tokenExpiredGraceSeconds);
        this.reconnectWindowSeconds = parseLong(
                cs.getConfiguration("dtc.gateway.session.reconnect-window-seconds"), this.reconnectWindowSeconds);
        this.outboundReplayBufferCapacity = (int) parseLong(
                cs.getConfiguration("dtc.gateway.session.replay-buffer-size"), this.outboundReplayBufferCapacity);

        this.rateLimitCapacity = (int) parseLong(
                cs.getConfiguration("dtc.gateway.ratelimit.capacity"), this.rateLimitCapacity);
        this.rateLimitPermitsPerSecond = parseDouble(
                cs.getConfiguration("dtc.gateway.ratelimit.permits-per-second"), this.rateLimitPermitsPerSecond);
        this.maxUncompressedSize = (int) parseLong(
                cs.getConfiguration("dtc.gateway.protocol.max-uncompressed-bytes"), this.maxUncompressedSize);

        String abacFlag = cs.getConfiguration("dtc.gateway.abac.enabled");
        if (abacFlag != null) {
            this.abacEnabled = Boolean.parseBoolean(abacFlag.trim());
        }
        this.abacAppCode = cs.getConfiguration("dtc.gateway.abac.app-code", this.abacAppCode);
        this.abacSnapshotUri = cs.getConfiguration("dtc.gateway.abac.snapshot-uri", this.abacSnapshotUri);
        this.abacEventsSseUri = cs.getConfiguration("dtc.gateway.abac.events-uri", this.abacEventsSseUri);
        this.abacPollIntervalSeconds = parseLong(
                cs.getConfiguration("dtc.gateway.abac.poll-seconds"), this.abacPollIntervalSeconds);

        this.redisUri = cs.getConfiguration("dtc.redis.uri", this.redisUri);
        this.redisRevocationChannel = cs.getConfiguration(
                "dtc.redis.revocation-channel", this.redisRevocationChannel);

        parseIntSetInto(cs.getConfiguration("dtc.gateway.proxy.raw-token-modules"), this.rawTokenWhitelistModules);
        String statefulRaw = cs.getConfiguration("dtc.gateway.proxy.stateful-modules");
        if (statefulRaw != null && !statefulRaw.isBlank()) {
            this.statefulModules.clear();
            parseIntSetInto(statefulRaw, this.statefulModules);
        }
    }

    private static long parseLong(String raw, long fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static double parseDouble(String raw, double fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static void parseIntSetInto(String csv, Set<Integer> target) {
        if (csv == null || csv.isBlank()) {
            return;
        }
        for (String token : csv.split(",")) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                try {
                    target.add(Integer.parseInt(trimmed));
                } catch (NumberFormatException ignored) {
                    // ignore malformed token
                }
            }
        }
    }

    public String getGateId() {
        return gateId;
    }

    public GatewaySecurityConfig setGateId(String gateId) {
        this.gateId = gateId;
        return this;
    }

    public JwtMode getJwtMode() {
        return jwtMode;
    }

    public GatewaySecurityConfig setJwtMode(JwtMode jwtMode) {
        this.jwtMode = jwtMode;
        return this;
    }

    public String getJwksUri() {
        return jwksUri;
    }

    public GatewaySecurityConfig setJwksUri(String jwksUri) {
        this.jwksUri = jwksUri;
        return this;
    }

    public String getOidcDiscoveryUri() {
        return oidcDiscoveryUri;
    }

    public GatewaySecurityConfig setOidcDiscoveryUri(String oidcDiscoveryUri) {
        this.oidcDiscoveryUri = oidcDiscoveryUri;
        return this;
    }

    public String getExpectedIssuer() {
        return expectedIssuer;
    }

    public GatewaySecurityConfig setExpectedIssuer(String expectedIssuer) {
        this.expectedIssuer = expectedIssuer;
        return this;
    }

    public String getExpectedAudience() {
        return expectedAudience;
    }

    public GatewaySecurityConfig setExpectedAudience(String expectedAudience) {
        this.expectedAudience = expectedAudience;
        return this;
    }

    public String getStaticPublicKey() {
        return staticPublicKey;
    }

    public GatewaySecurityConfig setStaticPublicKey(String staticPublicKey) {
        this.staticPublicKey = staticPublicKey;
        return this;
    }

    public String getHs256Secret() {
        return hs256Secret;
    }

    public GatewaySecurityConfig setHs256Secret(String hs256Secret) {
        this.hs256Secret = hs256Secret;
        return this;
    }

    public long getJwksRefreshIntervalSeconds() {
        return jwksRefreshIntervalSeconds;
    }

    public GatewaySecurityConfig setJwksRefreshIntervalSeconds(long jwksRefreshIntervalSeconds) {
        this.jwksRefreshIntervalSeconds = jwksRefreshIntervalSeconds;
        return this;
    }

    public long getJwksUnknownKidCooldownMillis() {
        return jwksUnknownKidCooldownMillis;
    }

    public GatewaySecurityConfig setJwksUnknownKidCooldownMillis(long jwksUnknownKidCooldownMillis) {
        this.jwksUnknownKidCooldownMillis = jwksUnknownKidCooldownMillis;
        return this;
    }

    public long getClockSkewSeconds() {
        return clockSkewSeconds;
    }

    public GatewaySecurityConfig setClockSkewSeconds(long clockSkewSeconds) {
        this.clockSkewSeconds = clockSkewSeconds;
        return this;
    }

    public long getFirstPacketAuthTimeoutMillis() {
        return firstPacketAuthTimeoutMillis;
    }

    public GatewaySecurityConfig setFirstPacketAuthTimeoutMillis(long firstPacketAuthTimeoutMillis) {
        this.firstPacketAuthTimeoutMillis = firstPacketAuthTimeoutMillis;
        return this;
    }

    public long getTokenExpiringRemindBeforeSeconds() {
        return tokenExpiringRemindBeforeSeconds;
    }

    public GatewaySecurityConfig setTokenExpiringRemindBeforeSeconds(long tokenExpiringRemindBeforeSeconds) {
        this.tokenExpiringRemindBeforeSeconds = tokenExpiringRemindBeforeSeconds;
        return this;
    }

    public long getTokenExpiredGraceSeconds() {
        return tokenExpiredGraceSeconds;
    }

    public GatewaySecurityConfig setTokenExpiredGraceSeconds(long tokenExpiredGraceSeconds) {
        this.tokenExpiredGraceSeconds = tokenExpiredGraceSeconds;
        return this;
    }

    public long getReconnectWindowSeconds() {
        return reconnectWindowSeconds;
    }

    public GatewaySecurityConfig setReconnectWindowSeconds(long reconnectWindowSeconds) {
        this.reconnectWindowSeconds = reconnectWindowSeconds;
        return this;
    }

    public int getOutboundReplayBufferCapacity() {
        return outboundReplayBufferCapacity;
    }

    public GatewaySecurityConfig setOutboundReplayBufferCapacity(int outboundReplayBufferCapacity) {
        this.outboundReplayBufferCapacity = outboundReplayBufferCapacity;
        return this;
    }

    public int getRateLimitCapacity() {
        return rateLimitCapacity;
    }

    public GatewaySecurityConfig setRateLimitCapacity(int rateLimitCapacity) {
        this.rateLimitCapacity = rateLimitCapacity;
        return this;
    }

    public double getRateLimitPermitsPerSecond() {
        return rateLimitPermitsPerSecond;
    }

    public GatewaySecurityConfig setRateLimitPermitsPerSecond(double rateLimitPermitsPerSecond) {
        this.rateLimitPermitsPerSecond = rateLimitPermitsPerSecond;
        return this;
    }

    public int getMaxUncompressedSize() {
        return maxUncompressedSize;
    }

    public GatewaySecurityConfig setMaxUncompressedSize(int maxUncompressedSize) {
        this.maxUncompressedSize = maxUncompressedSize;
        return this;
    }

    public boolean isAbacEnabled() {
        return abacEnabled;
    }

    public GatewaySecurityConfig setAbacEnabled(boolean abacEnabled) {
        this.abacEnabled = abacEnabled;
        return this;
    }

    public String getAbacAppCode() {
        return abacAppCode;
    }

    public GatewaySecurityConfig setAbacAppCode(String abacAppCode) {
        this.abacAppCode = abacAppCode;
        return this;
    }

    public String getAbacSnapshotUri() {
        return abacSnapshotUri;
    }

    public GatewaySecurityConfig setAbacSnapshotUri(String abacSnapshotUri) {
        this.abacSnapshotUri = abacSnapshotUri;
        return this;
    }

    public String getAbacEventsSseUri() {
        return abacEventsSseUri;
    }

    public GatewaySecurityConfig setAbacEventsSseUri(String abacEventsSseUri) {
        this.abacEventsSseUri = abacEventsSseUri;
        return this;
    }

    public long getAbacPollIntervalSeconds() {
        return abacPollIntervalSeconds;
    }

    public GatewaySecurityConfig setAbacPollIntervalSeconds(long abacPollIntervalSeconds) {
        this.abacPollIntervalSeconds = abacPollIntervalSeconds;
        return this;
    }

    public String getRedisUri() {
        return redisUri;
    }

    public GatewaySecurityConfig setRedisUri(String redisUri) {
        this.redisUri = redisUri;
        return this;
    }

    public String getRedisRevocationChannel() {
        return redisRevocationChannel;
    }

    public GatewaySecurityConfig setRedisRevocationChannel(String redisRevocationChannel) {
        this.redisRevocationChannel = redisRevocationChannel;
        return this;
    }

    public Set<Integer> getRawTokenWhitelistModules() {
        return Collections.unmodifiableSet(rawTokenWhitelistModules);
    }

    public GatewaySecurityConfig addRawTokenWhitelistModule(int moduleId) {
        this.rawTokenWhitelistModules.add(moduleId);
        return this;
    }

    public boolean isRawTokenWhitelisted(int moduleId) {
        return rawTokenWhitelistModules.contains(moduleId);
    }

    public Set<Integer> getStatefulModules() {
        return Collections.unmodifiableSet(statefulModules);
    }

    public GatewaySecurityConfig addStatefulModule(int moduleId) {
        this.statefulModules.add(moduleId);
        return this;
    }

    public boolean isStatefulModule(int moduleId) {
        return statefulModules.contains(moduleId);
    }

    public String resolveServiceName(int moduleId) {
        return moduleServiceMapping.getOrDefault(moduleId, "game-module-" + moduleId);
    }

    public GatewaySecurityConfig mapModuleService(int moduleId, String serviceName) {
        this.moduleServiceMapping.put(moduleId, serviceName);
        return this;
    }
}
