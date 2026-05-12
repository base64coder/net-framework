package com.dtc.core.network.netty.stomp;

import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.dtc.api.annotations.NotNull;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelId;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;

/**
 * 进程内简易 STOMP 目的地路由：{@code SUBSCRIBE} 注册订阅，{@code SEND} 向匹配目的地推送 {@code MESSAGE}。
 * <p>
 * 匹配规则：与 Spring 常见用法一致，{@code SEND destination:/topic/a} 投递给订阅了 {@code /topic/a} 的会话；
 * 订阅 {@code /topic/**} 形式的前缀匹配：若 destination 以该前缀开头即命中（前缀需以 {@code /} 结尾的“目录”语义，如 {@code /topic/orders/}）。
 * </p>
 */
public final class StompBroker {

    private static final StompBroker INSTANCE = new StompBroker();

    public static @NotNull StompBroker get() {
        return INSTANCE;
    }

    public record Subscription(@NotNull ChannelId channelId, @NotNull ChannelHandlerContext ctx,
            @NotNull String subscriptionId, @NotNull String destination) {
    }

    /** destination -> subscribers */
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<Subscription>> byDestination = new ConcurrentHashMap<>();

    private StompBroker() {
    }

    public void subscribe(@NotNull Subscription sub) {
        String dest = normalizeDest(sub.destination());
        byDestination.computeIfAbsent(dest, d -> new CopyOnWriteArrayList<>()).addIfAbsent(sub);
    }

    public void unsubscribe(@NotNull ChannelHandlerContext ctx, @NotNull String subscriptionId) {
        ChannelId id = ctx.channel().id();
        for (CopyOnWriteArrayList<Subscription> list : byDestination.values()) {
            list.removeIf(s -> id.equals(s.channelId()) && subscriptionId.equals(s.subscriptionId()));
        }
        pruneEmpty();
    }

    public void disconnect(@NotNull ChannelHandlerContext ctx) {
        ChannelId id = ctx.channel().id();
        for (CopyOnWriteArrayList<Subscription> list : byDestination.values()) {
            list.removeIf(s -> id.equals(s.channelId()));
        }
        pruneEmpty();
    }

    /**
     * 将 SEND 投递到所有匹配的订阅者（精确 + 前缀通配）。
     */
    public void dispatchSend(@NotNull String destination, @NotNull String body,
            @NotNull Map<String, String> sendHeaders) {
        String dest = normalizeDest(destination);
        String contentType = sendHeaders.getOrDefault("content-type", "text/plain");
        for (Map.Entry<String, CopyOnWriteArrayList<Subscription>> e : byDestination.entrySet()) {
            if (!destinationMatches(e.getKey(), dest)) {
                continue;
            }
            for (Subscription s : e.getValue()) {
                if (!s.ctx().channel().isActive()) {
                    continue;
                }
                String msgId = UUID.randomUUID().toString();
                String frame = buildMessageFrame(s.subscriptionId(), dest, msgId, contentType, body);
                s.ctx().channel().eventLoop().execute(() -> {
                    if (s.ctx().channel().isActive()) {
                        s.ctx().writeAndFlush(new TextWebSocketFrame(frame));
                    }
                });
            }
        }
    }

    private static boolean destinationMatches(@NotNull String subscribedPattern, @NotNull String sendDest) {
        if (subscribedPattern.endsWith("*")) {
            String prefix = subscribedPattern.substring(0, subscribedPattern.length() - 1);
            return sendDest.startsWith(prefix);
        }
        return subscribedPattern.equals(sendDest);
    }

    private static @NotNull String normalizeDest(@NotNull String d) {
        String t = d.trim();
        if (t.isEmpty()) {
            return t;
        }
        return t.startsWith("/") ? t : "/" + t;
    }

    private void pruneEmpty() {
        Iterator<Map.Entry<String, CopyOnWriteArrayList<Subscription>>> it = byDestination.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().isEmpty()) {
                it.remove();
            }
        }
    }

    private static @NotNull String buildMessageFrame(@NotNull String subscriptionId, @NotNull String destination,
            @NotNull String messageId, @NotNull String contentType, @NotNull String body) {
        StringBuilder sb = new StringBuilder(128 + body.length());
        sb.append("MESSAGE\n");
        sb.append("subscription:").append(subscriptionId).append('\n');
        sb.append("message-id:").append(messageId).append('\n');
        sb.append("destination:").append(destination).append('\n');
        sb.append("content-type:").append(contentType).append('\n');
        sb.append('\n');
        sb.append(body);
        sb.append('\0');
        return sb.toString();
    }

    /** 调试：当前注册目的地数量 */
    public int destinationCount() {
        return byDestination.size();
    }

    /** 规范化 STOMP header key（小写） */
    public static @NotNull String hkey(@NotNull String raw) {
        return raw.trim().toLowerCase(Locale.ROOT);
    }
}
