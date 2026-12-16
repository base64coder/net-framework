package com.dtc.gateway.session;

import com.dtc.gateway.protocol.GatewayProtocolException;
import jakarta.inject.Singleton;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * 零外部依赖的内存版多端分槽会话目录（单机部署与离线单元测试默认实现，语义与 {@link RedisSessionDirectory} Lua 脚本 100% 一致）。
 */
@Singleton
public class InMemorySessionDirectory implements SessionDirectory {

    private final ConcurrentHashMap<Long, ConcurrentHashMap<String, SessionSlotEntry>> userSlots =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Long> bannedUsersExpiryMs = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> revokedJtiExpiryMs = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> revokedSidExpiryMs = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<Consumer<KickEvent>> listeners = new CopyOnWriteArrayList<>();
    private final LongSupplier millisClock;

    public InMemorySessionDirectory() {
        this(System::currentTimeMillis);
    }

    public InMemorySessionDirectory(LongSupplier millisClock) {
        this.millisClock = Objects.requireNonNull(millisClock, "millisClock");
    }

    @Override
    public CompletableFuture<Optional<SessionSlotEntry>> registerAndSwapSlot(SessionSlotEntry newEntry) {
        Objects.requireNonNull(newEntry, "newEntry");
        String slotKey = normalizeClientType(newEntry.clientType());
        ConcurrentHashMap<String, SessionSlotEntry> slots =
                userSlots.computeIfAbsent(newEntry.userId(), k -> new ConcurrentHashMap<>());
        AtomicReference<SessionSlotEntry> displaced = new AtomicReference<>();
        slots.compute(slotKey, (k, existing) -> {
            if (existing != null && !existing.sessionId().equals(newEntry.sessionId())) {
                displaced.set(existing);
            }
            return newEntry;
        });
        return CompletableFuture.completedFuture(Optional.ofNullable(displaced.get()));
    }

    @Override
    public CompletableFuture<Boolean> removeSlotIfMatch(long userId, String clientType, String expectedSessionId) {
        if (expectedSessionId == null || expectedSessionId.isBlank()) {
            return CompletableFuture.completedFuture(false);
        }
        ConcurrentHashMap<String, SessionSlotEntry> slots = userSlots.get(userId);
        if (slots == null) {
            return CompletableFuture.completedFuture(false);
        }
        String slotKey = normalizeClientType(clientType);
        boolean[] removed = new boolean[]{false};
        slots.computeIfPresent(slotKey, (k, existing) -> {
            if (existing.sessionId().equals(expectedSessionId)) {
                removed[0] = true;
                return null;
            }
            return existing;
        });
        return CompletableFuture.completedFuture(removed[0]);
    }

    @Override
    public CompletableFuture<Map<String, SessionSlotEntry>> getUserSlots(long userId) {
        ConcurrentHashMap<String, SessionSlotEntry> slots = userSlots.get(userId);
        if (slots == null || slots.isEmpty()) {
            return CompletableFuture.completedFuture(Collections.emptyMap());
        }
        return CompletableFuture.completedFuture(Map.copyOf(slots));
    }

    @Override
    public CompletableFuture<Void> removeAllUserSlots(long userId) {
        userSlots.remove(userId);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Boolean> isRevokedOrBanned(long userId, String jti, String sid) {
        return CompletableFuture.completedFuture(isRevokedOrBannedLocalCache(userId, jti, sid));
    }

    @Override
    public boolean isRevokedOrBannedLocalCache(long userId, String jti, String sid) {
        long now = millisClock.getAsLong();
        if (isActiveExpiry(bannedUsersExpiryMs, userId, now)) {
            return true;
        }
        if (jti != null && !jti.isBlank() && isActiveExpiry(revokedJtiExpiryMs, jti, now)) {
            return true;
        }
        return sid != null && !sid.isBlank() && isActiveExpiry(revokedSidExpiryMs, sid, now);
    }

    @Override
    public CompletableFuture<Void> banUserAllDevices(long userId, Duration ttl, String reason) {
        long expiry = millisClock.getAsLong() + effectiveMillis(ttl);
        bannedUsersExpiryMs.put(userId, expiry);
        userSlots.remove(userId);
        return publishKickEvent(new KickEvent(
                KickScope.ALL_USER_DEVICES,
                userId,
                "",
                "",
                "",
                GatewayProtocolException.ERR_BANNED_REVOKED,
                reason == null ? "Account banned" : reason));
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
        long expiry = millisClock.getAsLong() + effectiveMillis(ttl);
        if (jti != null && !jti.isBlank()) {
            revokedJtiExpiryMs.put(jti, expiry);
        }
        if (sid != null && !sid.isBlank()) {
            revokedSidExpiryMs.put(sid, expiry);
        }
        if (allDevices) {
            userSlots.remove(userId);
            return publishKickEvent(new KickEvent(
                    KickScope.ALL_USER_DEVICES,
                    userId,
                    "",
                    "",
                    "",
                    GatewayProtocolException.ERR_BANNED_REVOKED,
                    reason == null ? "Token family revoked" : reason));
        }
        if (targetSessionId != null && !targetSessionId.isBlank() && clientType != null && !clientType.isBlank()) {
            removeSlotIfMatch(userId, clientType, targetSessionId);
        }
        return publishKickEvent(new KickEvent(
                KickScope.SINGLE_SESSION,
                userId,
                clientType == null ? "" : clientType,
                targetSessionId == null ? "" : targetSessionId,
                "",
                GatewayProtocolException.ERR_BANNED_REVOKED,
                reason == null ? "Session revoked (SSO-04)" : reason));
    }

    @Override
    public CompletableFuture<Void> publishKickEvent(KickEvent event) {
        if (event != null) {
            for (Consumer<KickEvent> listener : listeners) {
                listener.accept(event);
            }
        }
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void subscribeKickEvents(Consumer<KickEvent> listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    @Override
    public void evictExpiredLocalCaches() {
        long now = millisClock.getAsLong();
        bannedUsersExpiryMs.entrySet().removeIf(e -> e.getValue() <= now);
        revokedJtiExpiryMs.entrySet().removeIf(e -> e.getValue() <= now);
        revokedSidExpiryMs.entrySet().removeIf(e -> e.getValue() <= now);
    }

    private static <K> boolean isActiveExpiry(ConcurrentHashMap<K, Long> map, K key, long now) {
        Long exp = map.get(key);
        if (exp == null) {
            return false;
        }
        if (exp <= now) {
            map.remove(key, exp);
            return false;
        }
        return true;
    }

    private static long effectiveMillis(Duration ttl) {
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            return Duration.ofHours(24).toMillis();
        }
        return ttl.toMillis();
    }

    private static String normalizeClientType(String clientType) {
        return (clientType == null || clientType.isBlank()) ? "DEFAULT" : clientType.trim();
    }
}
