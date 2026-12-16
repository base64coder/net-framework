package com.dtc.gateway.session;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * 跨网关多端分槽全局会话目录契约（{@code gw:sess:{uid}} Hash，{@code field = clientType}）。
 * <ul>
 *   <li>同端互踢：同一 {@code uid + clientType} 原子覆盖槽位并返回旧槽位供本机/跨机顶号；</li>
 *   <li>跨端共存：同一 {@code uid} 的 {@code WEB / APP / MINIPROGRAM} 独立在线；</li>
 *   <li>封禁/家族吊销/{@code SSO-04} 下线秒级响应：联动吊销键与实时广播通道。</li>
 * </ul>
 */
public interface SessionDirectory extends AutoCloseable {

    record SessionSlotEntry(
            long userId,
            String clientType,
            String gateId,
            String sessionId,
            String jti,
            String sid,
            long loginAtEpochMs) {
    }

    enum KickScope {
        SINGLE_SESSION,
        ALL_USER_DEVICES
    }

    record KickEvent(
            KickScope scope,
            long userId,
            String clientType,
            String targetSessionId,
            String targetGateId,
            int errorCode,
            String reason) {
    }

    /**
     * 原子写入 {@code gw:sess:{uid}[clientType]} 并返回被顶替的旧槽位（若存在且 {@code sessionId} 不同）。
     */
    CompletableFuture<Optional<SessionSlotEntry>> registerAndSwapSlot(SessionSlotEntry newEntry);

    /**
     * 条件删除：仅当 {@code gw:sess:{uid}[clientType]} 当前 {@code sessionId == expectedSessionId} 时才移除，防误删新登录连接。
     */
    CompletableFuture<Boolean> removeSlotIfMatch(long userId, String clientType, String expectedSessionId);

    /**
     * 查询指定用户的全部在线终端槽位（{@code clientType -> SessionSlotEntry}）。
     */
    CompletableFuture<Map<String, SessionSlotEntry>> getUserSlots(long userId);

    /**
     * 移除指定用户的全部终端槽位。
     */
    CompletableFuture<Void> removeAllUserSlots(long userId);

    /**
     * 异步检查 Redis/全局黑名单键（{@code auth:banned:uid:{uid}}, {@code auth:revoked:jti:{jti}}, {@code auth:revoked:sid:{sid}}）。
     */
    CompletableFuture<Boolean> isRevokedOrBanned(long userId, String jti, String sid);

    /**
     * 热路径零阻塞纯内存本地黑名单快照检查。
     */
    boolean isRevokedOrBannedLocalCache(long userId, String jti, String sid);

    /**
     * 封禁账号并触发全端秒级齐踢事件（写入 {@code auth:banned:uid:{uid}} + 广播 {@link KickScope#ALL_USER_DEVICES}）。
     */
    CompletableFuture<Void> banUserAllDevices(long userId, Duration ttl, String reason);

    /**
     * 吊销单会话/单令牌（{@code SSO-04} 下线或令牌家族吊销）并触发踢线事件。
     */
    CompletableFuture<Void> revokeSessionOrToken(
            long userId,
            String clientType,
            String targetSessionId,
            String jti,
            String sid,
            boolean allDevices,
            Duration ttl,
            String reason);

    /**
     * 发布跨网关踢线通知。
     */
    CompletableFuture<Void> publishKickEvent(KickEvent event);

    /**
     * 订阅全局踢线/封禁/吊销通知。
     */
    void subscribeKickEvents(Consumer<KickEvent> listener);

    /**
     * 定期驱逐本地内存中已过期的封禁/吊销缓存键，防长稳运行内存累积。
     */
    default void evictExpiredLocalCaches() {
    }

    @Override
    default void close() {
    }
}
