package com.dtc.gateway.session;

import com.dtc.gateway.auth.GatewaySecurityConfig;
import com.dtc.gateway.protocol.GatewayProtocolException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.lettuce.core.RedisClient;
import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.async.RedisAsyncCommands;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 基于 Lettuce 纯异步 API + Redis Lua 原子脚本的跨网关多端分槽会话目录。
 * <ul>
 *   <li>会话槽位键：{@code gw:sess:{uid}}（Hash {@code field = clientType}）；</li>
 *   <li>吊销与封禁键：{@code auth:banned:uid:{uid}}、{@code auth:revoked:jti:{jti}}、{@code auth:revoked:sid:{sid}}；</li>
 *   <li>实时踢线订阅：通过 Redis PubSub 监听跨网关同端顶号、封禁全端齐踢与 {@code SSO-04} 单终端下线事件。</li>
 * </ul>
 */
public class RedisSessionDirectory implements SessionDirectory {

    private static final Logger log = LoggerFactory.getLogger(RedisSessionDirectory.class);

    public static final String KEY_PREFIX_SESSION = "gw:sess:";
    public static final String KEY_PREFIX_BANNED_UID = "auth:banned:uid:";
    public static final String KEY_PREFIX_REVOKED_JTI = "auth:revoked:jti:";
    public static final String KEY_PREFIX_REVOKED_SID = "auth:revoked:sid:";
    public static final String GATEWAY_KICK_CHANNEL = "gw:kick:events";

    private static final long DEFAULT_SESSION_TTL_MS = Duration.ofHours(24).toMillis();

    /**
     * 原子写入新终端槽位并返回旧槽位 JSON：
     * KEYS[1] = gw:sess:{uid}, ARGV[1] = clientType, ARGV[2] = newJson, ARGV[3] = ttlMs
     */
    static final String LUA_REGISTER_AND_SWAP =
            "local oldVal = redis.call('HGET', KEYS[1], ARGV[1])\n"
                    + "redis.call('HSET', KEYS[1], ARGV[1], ARGV[2])\n"
                    + "redis.call('PEXPIRE', KEYS[1], ARGV[3])\n"
                    + "return oldVal";

    /**
     * 条件原子删除（仅当槽位内 sessionId 等于 expectedSessionId 时删除）：
     * KEYS[1] = gw:sess:{uid}, ARGV[1] = clientType, ARGV[2] = expectedSessionId
     */
    static final String LUA_REMOVE_IF_MATCH =
            "local cur = redis.call('HGET', KEYS[1], ARGV[1])\n"
                    + "if cur and string.find(cur, '\"sessionId\":\"' .. ARGV[2] .. '\"', 1, true) then\n"
                    + "    redis.call('HDEL', KEYS[1], ARGV[1])\n"
                    + "    return 1\n"
                    + "end\n"
                    + "return 0";

    private final RedisClient ownedClient;
    private final StatefulRedisConnection<String, String> connection;
    private final RedisAsyncCommands<String, String> asyncCommands;
    private final StatefulRedisPubSubConnection<String, String> pubSubConnection;
    private final String iamRevocationChannel;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final ConcurrentHashMap<Long, Long> localBannedUidCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> localRevokedJtiCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> localRevokedSidCache = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<Consumer<KickEvent>> listeners = new CopyOnWriteArrayList<>();

    public RedisSessionDirectory(GatewaySecurityConfig config) {
        Objects.requireNonNull(config, "config");
        if (config.getRedisUri() == null || config.getRedisUri().isBlank()) {
            throw new IllegalArgumentException("dtc.redis.uri must not be blank for RedisSessionDirectory");
        }
        this.ownedClient = RedisClient.create(config.getRedisUri().trim());
        this.connection = ownedClient.connect();
        this.asyncCommands = connection.async();
        this.pubSubConnection = ownedClient.connectPubSub();
        this.iamRevocationChannel = (config.getRedisRevocationChannel() == null
                || config.getRedisRevocationChannel().isBlank())
                ? "iam:revocation:events"
                : config.getRedisRevocationChannel().trim();
        initializePubSubListener();
    }

    public RedisSessionDirectory(
            RedisAsyncCommands<String, String> asyncCommands,
            StatefulRedisPubSubConnection<String, String> pubSubConnection,
            String iamRevocationChannel) {
        this.ownedClient = null;
        this.connection = null;
        this.asyncCommands = Objects.requireNonNull(asyncCommands, "asyncCommands");
        this.pubSubConnection = pubSubConnection;
        this.iamRevocationChannel = iamRevocationChannel == null ? "iam:revocation:events" : iamRevocationChannel;
        if (this.pubSubConnection != null) {
            initializePubSubListener();
        }
    }

    private void initializePubSubListener() {
        pubSubConnection.addListener(new RedisPubSubAdapter<>() {
            @Override
            public void message(String channel, String message) {
                handleIncomingPubSubMessage(message);
            }
        });
        pubSubConnection.async().subscribe(GATEWAY_KICK_CHANNEL, iamRevocationChannel);
    }

    @Override
    public CompletableFuture<Optional<SessionSlotEntry>> registerAndSwapSlot(SessionSlotEntry newEntry) {
        Objects.requireNonNull(newEntry, "newEntry");
        String key = KEY_PREFIX_SESSION + newEntry.userId();
        String field = normalizeClientType(newEntry.clientType());
        final String json;
        try {
            json = objectMapper.writeValueAsString(newEntry);
        } catch (Exception e) {
            return CompletableFuture.failedFuture(e);
        }

        return asyncCommands.<String>eval(
                        LUA_REGISTER_AND_SWAP,
                        ScriptOutputType.VALUE,
                        new String[]{key},
                        field,
                        json,
                        String.valueOf(DEFAULT_SESSION_TTL_MS))
                .toCompletableFuture()
                .thenApply(oldJson -> {
                    if (oldJson == null || oldJson.isBlank()) {
                        return Optional.empty();
                    }
                    try {
                        SessionSlotEntry oldEntry = objectMapper.readValue(oldJson, SessionSlotEntry.class);
                        if (oldEntry != null && !oldEntry.sessionId().equals(newEntry.sessionId())) {
                            return Optional.of(oldEntry);
                        }
                    } catch (Exception e) {
                        log.warn("Failed to deserialize previous Redis session slot: {}", e.getMessage());
                    }
                    return Optional.empty();
                });
    }

    @Override
    public CompletableFuture<Boolean> removeSlotIfMatch(long userId, String clientType, String expectedSessionId) {
        if (expectedSessionId == null || expectedSessionId.isBlank()) {
            return CompletableFuture.completedFuture(false);
        }
        String key = KEY_PREFIX_SESSION + userId;
        String field = normalizeClientType(clientType);
        return asyncCommands.<Long>eval(
                        LUA_REMOVE_IF_MATCH,
                        ScriptOutputType.INTEGER,
                        new String[]{key},
                        field,
                        expectedSessionId)
                .toCompletableFuture()
                .thenApply(res -> res != null && res > 0L);
    }

    @Override
    public CompletableFuture<Map<String, SessionSlotEntry>> getUserSlots(long userId) {
        String key = KEY_PREFIX_SESSION + userId;
        return asyncCommands.hgetall(key)
                .toCompletableFuture()
                .thenApply(rawMap -> {
                    if (rawMap == null || rawMap.isEmpty()) {
                        return Collections.emptyMap();
                    }
                    Map<String, SessionSlotEntry> result = new LinkedHashMap<>(rawMap.size());
                    rawMap.forEach((field, json) -> {
                        try {
                            SessionSlotEntry entry = objectMapper.readValue(json, SessionSlotEntry.class);
                            if (entry != null) {
                                result.put(field, entry);
                            }
                        } catch (Exception e) {
                            log.warn("Invalid session entry JSON in {}: {}", key, e.getMessage());
                        }
                    });
                    return Collections.unmodifiableMap(result);
                });
    }

    @Override
    public CompletableFuture<Void> removeAllUserSlots(long userId) {
        return asyncCommands.del(KEY_PREFIX_SESSION + userId)
                .toCompletableFuture()
                .thenAccept(ignored -> {
                });
    }

    @Override
    public CompletableFuture<Boolean> isRevokedOrBanned(long userId, String jti, String sid) {
        if (isRevokedOrBannedLocalCache(userId, jti, sid)) {
            return CompletableFuture.completedFuture(true);
        }
        List<String> keys = new ArrayList<>(3);
        keys.add(KEY_PREFIX_BANNED_UID + userId);
        if (jti != null && !jti.isBlank()) {
            keys.add(KEY_PREFIX_REVOKED_JTI + jti);
        }
        if (sid != null && !sid.isBlank()) {
            keys.add(KEY_PREFIX_REVOKED_SID + sid);
        }
        return asyncCommands.exists(keys.toArray(new String[0]))
                .toCompletableFuture()
                .thenApply(count -> count != null && count > 0L);
    }

    @Override
    public boolean isRevokedOrBannedLocalCache(long userId, String jti, String sid) {
        long now = System.currentTimeMillis();
        if (isNotExpired(localBannedUidCache, userId, now)) {
            return true;
        }
        if (jti != null && !jti.isBlank() && isNotExpired(localRevokedJtiCache, jti, now)) {
            return true;
        }
        return sid != null && !sid.isBlank() && isNotExpired(localRevokedSidCache, sid, now);
    }

    @Override
    public CompletableFuture<Void> banUserAllDevices(long userId, Duration ttl, String reason) {
        long ttlMs = effectiveMillis(ttl);
        localBannedUidCache.put(userId, System.currentTimeMillis() + ttlMs);
        String banKey = KEY_PREFIX_BANNED_UID + userId;
        String sessKey = KEY_PREFIX_SESSION + userId;
        KickEvent event = new KickEvent(
                KickScope.ALL_USER_DEVICES,
                userId,
                "",
                "",
                "",
                GatewayProtocolException.ERR_BANNED_REVOKED,
                reason == null ? "Account banned" : reason);
        return asyncCommands.psetex(banKey, ttlMs, reason == null ? "banned" : reason)
                .toCompletableFuture()
                .thenCompose(ignored -> asyncCommands.del(sessKey).toCompletableFuture())
                .thenCompose(ignored -> publishKickEvent(event));
    }

    @Override
    public CompletableFuture<Void> revokeSessionOrToken(
            long userId,
            String clientType,
            String targetSessionId,
            String jti,
            String sid,
            boolean allDevices,
            Duration ttl,
            String reason) {
        long ttlMs = effectiveMillis(ttl);
        long expAt = System.currentTimeMillis() + ttlMs;
        List<CompletableFuture<?>> ops = new ArrayList<>(3);
        if (jti != null && !jti.isBlank()) {
            localRevokedJtiCache.put(jti, expAt);
            ops.add(asyncCommands.psetex(KEY_PREFIX_REVOKED_JTI + jti, ttlMs, "1").toCompletableFuture());
        }
        if (sid != null && !sid.isBlank()) {
            localRevokedSidCache.put(sid, expAt);
            ops.add(asyncCommands.psetex(KEY_PREFIX_REVOKED_SID + sid, ttlMs, "1").toCompletableFuture());
        }
        if (allDevices) {
            ops.add(removeAllUserSlots(userId));
        } else if (targetSessionId != null && !targetSessionId.isBlank()
                && clientType != null && !clientType.isBlank()) {
            ops.add(removeSlotIfMatch(userId, clientType, targetSessionId));
        }

        KickEvent event = new KickEvent(
                allDevices ? KickScope.ALL_USER_DEVICES : KickScope.SINGLE_SESSION,
                userId,
                clientType == null ? "" : clientType,
                targetSessionId == null ? "" : targetSessionId,
                "",
                GatewayProtocolException.ERR_BANNED_REVOKED,
                reason == null ? "Revoked" : reason);

        return CompletableFuture.allOf(ops.toArray(new CompletableFuture<?>[0]))
                .thenCompose(ignored -> publishKickEvent(event));
    }

    @Override
    public CompletableFuture<Void> publishKickEvent(KickEvent event) {
        if (event == null) {
            return CompletableFuture.completedFuture(null);
        }
        final String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (Exception e) {
            return CompletableFuture.failedFuture(e);
        }
        return asyncCommands.publish(GATEWAY_KICK_CHANNEL, payload)
                .toCompletableFuture()
                .thenAccept(ignored -> {
                });
    }

    @Override
    public void subscribeKickEvents(Consumer<KickEvent> listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    @Override
    public void evictExpiredLocalCaches() {
        long now = System.currentTimeMillis();
        localBannedUidCache.entrySet().removeIf(e -> e.getValue() <= now);
        localRevokedJtiCache.entrySet().removeIf(e -> e.getValue() <= now);
        localRevokedSidCache.entrySet().removeIf(e -> e.getValue() <= now);
    }

    /**
     * 解析来自 {@code gw:kick:events} 或 {@code Cinaval IAM} 吊销通道的 JSON 消息并分发踢线。
     */
    public void handleIncomingPubSubMessage(String jsonMessage) {
        if (jsonMessage == null || jsonMessage.isBlank()) {
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(jsonMessage);
            long now = System.currentTimeMillis();
            long defaultExp = now + DEFAULT_SESSION_TTL_MS;

            long uid = node.has("userId") ? node.get("userId").asLong(0L)
                    : (node.has("uid") ? node.get("uid").asLong(0L) : 0L);
            String jti = textField(node, "jti");
            String sid = textField(node, "sid");
            if (!jti.isEmpty()) {
                localRevokedJtiCache.put(jti, defaultExp);
            }
            if (!sid.isEmpty()) {
                localRevokedSidCache.put(sid, defaultExp);
            }

            KickScope scope;
            String rawScope = textField(node, "scope");
            String eventType = textField(node, "type");
            if ("ALL_USER_DEVICES".equalsIgnoreCase(rawScope)
                    || "BAN".equalsIgnoreCase(eventType)
                    || "FAMILY_REVOKED".equalsIgnoreCase(eventType)) {
                scope = KickScope.ALL_USER_DEVICES;
                if ("BAN".equalsIgnoreCase(eventType) && uid > 0) {
                    localBannedUidCache.put(uid, defaultExp);
                }
            } else {
                scope = KickScope.SINGLE_SESSION;
            }

            String clientType = textField(node, "clientType");
            String targetSessionId = textField(node, "targetSessionId");
            if (targetSessionId.isEmpty()) {
                targetSessionId = textField(node, "sessionId");
            }
            String targetGateId = textField(node, "targetGateId");
            int errorCode = node.has("errorCode")
                    ? node.get("errorCode").asInt(GatewayProtocolException.ERR_BANNED_REVOKED)
                    : GatewayProtocolException.ERR_BANNED_REVOKED;
            String reason = textField(node, "reason");
            if (reason.isEmpty()) {
                reason = "Revoked via PubSub";
            }

            KickEvent event = new KickEvent(scope, uid, clientType, targetSessionId, targetGateId, errorCode, reason);
            for (Consumer<KickEvent> listener : listeners) {
                listener.accept(event);
            }
        } catch (Exception e) {
            log.warn("Failed to process Redis revocation/kick PubSub message: {}", e.getMessage());
        }
    }

    private static String textField(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return (child != null && !child.isNull()) ? child.asText("").trim() : "";
    }

    private static <K> boolean isNotExpired(ConcurrentHashMap<K, Long> cache, K key, long now) {
        Long exp = cache.get(key);
        if (exp == null) {
            return false;
        }
        if (exp <= now) {
            cache.remove(key, exp);
            return false;
        }
        return true;
    }

    private static long effectiveMillis(Duration ttl) {
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            return DEFAULT_SESSION_TTL_MS;
        }
        return ttl.toMillis();
    }

    private static String normalizeClientType(String clientType) {
        return (clientType == null || clientType.isBlank()) ? "DEFAULT" : clientType.trim();
    }

    @PreDestroy
    @Override
    public void close() {
        if (pubSubConnection != null) {
            try {
                pubSubConnection.close();
            } catch (Exception ignored) {
            }
        }
        if (connection != null) {
            try {
                connection.close();
            } catch (Exception ignored) {
            }
        }
        if (ownedClient != null) {
            try {
                ownedClient.shutdown();
            } catch (Exception ignored) {
            }
        }
    }
}
