package com.dtc.core.network.netty.stomp;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.util.ReferenceCountUtil;

/**
 * 在 WebSocket 文本帧上承载 STOMP 1.2 子集：CONNECT、SUBSCRIBE、UNSUBSCRIBE、SEND、DISCONNECT；
 * 支持目的地精确匹配及以 {@code *} 结尾的前缀订阅（topic 等）。
 * <p>
 * 非 STOMP 帧原样向后传递，兼容纯 JSON WebSocket 客户端。
 * </p>
 */
public final class StompOverWebSocketBrokerHandler extends ChannelInboundHandlerAdapter {

    private static final Logger log = LoggerFactory.getLogger(StompOverWebSocketBrokerHandler.class);

    private static final Set<String> COMMANDS = Set.of("STOMP", "CONNECT", "SEND", "SUBSCRIBE", "UNSUBSCRIBE",
            "DISCONNECT", "ACK", "NACK", "BEGIN", "COMMIT", "ABORT");

    @Override
    public void channelRead(@NotNull ChannelHandlerContext ctx, @NotNull Object msg) throws Exception {
        if (msg instanceof TextWebSocketFrame twf) {
            String text = twf.text().replace("\r\n", "\n");
            if (looksLikeStomp(text)) {
                handleStompPayload(ctx, text);
                ReferenceCountUtil.release(msg);
                return;
            }
        } else if (msg instanceof BinaryWebSocketFrame bwf) {
            io.netty.buffer.ByteBuf content = bwf.content();
            if (content.isReadable() && isAsciiStompLeadByte(content.getByte(content.readerIndex()))) {
                String text = content.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
                if (looksLikeStomp(text)) {
                    handleStompPayload(ctx, text);
                    ReferenceCountUtil.release(msg);
                    return;
                }
            }
        }
        ctx.fireChannelRead(msg);
    }

    @Override
    public void handlerRemoved(@NotNull ChannelHandlerContext ctx) {
        StompBroker.get().disconnect(ctx);
    }

    private static boolean isAsciiStompLeadByte(byte b) {
        return (b >= 'A' && b <= 'Z') || (b >= 'a' && b <= 'z') || b == '\r' || b == '\n';
    }

    private static boolean looksLikeStomp(@NotNull String payload) {
        if (payload.isBlank()) {
            return false;
        }
        int nl = payload.indexOf('\n');
        String first = (nl < 0 ? payload : payload.substring(0, nl)).trim();
        return COMMANDS.contains(first.toUpperCase(Locale.ROOT));
    }

    private void handleStompPayload(@NotNull ChannelHandlerContext ctx, @NotNull String payload) {
        String[] rawFrames = payload.split("\0");
        for (String block : rawFrames) {
            if (block.isBlank()) {
                continue;
            }
            ParsedFrame f = parseFrame(block);
            if (f == null) {
                writeError(ctx, "Failed to parse STOMP frame");
                continue;
            }
            dispatch(ctx, f);
        }
    }

    private void dispatch(@NotNull ChannelHandlerContext ctx, @NotNull ParsedFrame f) {
        String cmd = f.command().toUpperCase(Locale.ROOT);
        switch (cmd) {
            case "STOMP":
            case "CONNECT":
                handleConnect(ctx, f);
                break;
            case "SUBSCRIBE":
                handleSubscribe(ctx, f);
                break;
            case "UNSUBSCRIBE":
                handleUnsubscribe(ctx, f);
                break;
            case "SEND":
                handleSend(ctx, f);
                break;
            case "DISCONNECT":
                handleDisconnect(ctx, f);
                break;
            case "ACK":
            case "NACK":
            case "BEGIN":
            case "COMMIT":
            case "ABORT":
                writeError(ctx, "Unsupported STOMP command: " + cmd);
                break;
            default:
                writeError(ctx, "Unknown STOMP command: " + cmd);
        }
    }

    private void handleConnect(@NotNull ChannelHandlerContext ctx, @NotNull ParsedFrame f) {
        String version = f.headers().getOrDefault("accept-version", "1.2");
        if (!version.contains("1.2") && !version.contains("1.1") && !version.contains("1.0")) {
            writeError(ctx, "Supported accept-version: 1.2,1.1,1.0");
            return;
        }
        String hb = f.headers().getOrDefault("heart-beat", "0,0");
        StringBuilder connected = new StringBuilder();
        connected.append("CONNECTED\n");
        connected.append("version:1.2\n");
        connected.append("heart-beat:").append(hb).append('\n');
        connected.append("server:net-framework\n");
        connected.append('\n');
        connected.append('\0');
        ctx.writeAndFlush(new TextWebSocketFrame(connected.toString()));
        log.debug("STOMP CONNECT from {}", ctx.channel().remoteAddress());
    }

    private void handleSubscribe(@NotNull ChannelHandlerContext ctx, @NotNull ParsedFrame f) {
        String id = f.headers().get("id");
        String dest = f.headers().get("destination");
        if (id == null || id.isBlank() || dest == null || dest.isBlank()) {
            writeError(ctx, "SUBSCRIBE requires id and destination headers");
            return;
        }
        StompBroker.Subscription sub = new StompBroker.Subscription(ctx.channel().id(), ctx, id.trim(), dest.trim());
        StompBroker.get().subscribe(sub);
        log.debug("STOMP SUBSCRIBE id={} destination={}", id, dest);
    }

    private void handleUnsubscribe(@NotNull ChannelHandlerContext ctx, @NotNull ParsedFrame f) {
        String id = f.headers().get("id");
        if (id == null || id.isBlank()) {
            writeError(ctx, "UNSUBSCRIBE requires id header");
            return;
        }
        StompBroker.get().unsubscribe(ctx, id.trim());
    }

    private void handleSend(@NotNull ChannelHandlerContext ctx, @NotNull ParsedFrame f) {
        String dest = f.headers().get("destination");
        if (dest == null || dest.isBlank()) {
            writeError(ctx, "SEND requires destination header");
            return;
        }
        StompBroker.get().dispatchSend(dest.trim(), f.body() == null ? "" : f.body(), f.headers());
    }

    private void handleDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull ParsedFrame f) {
        StompBroker.get().disconnect(ctx);
        String receipt = f.headers().get("receipt");
        if (receipt != null && !receipt.isBlank()) {
            StringBuilder rb = new StringBuilder();
            rb.append("RECEIPT\n");
            rb.append("receipt-id:").append(receipt.trim()).append('\n');
            rb.append('\n');
            rb.append('\0');
            ctx.writeAndFlush(new TextWebSocketFrame(rb.toString()));
        }
        ctx.close();
    }

    private static void writeError(@NotNull ChannelHandlerContext ctx, @NotNull String message) {
        StringBuilder sb = new StringBuilder();
        sb.append("ERROR\n");
        sb.append("message:").append(escapeHeader(message)).append('\n');
        sb.append("content-type:text/plain\n");
        sb.append('\n');
        sb.append(message);
        sb.append('\0');
        ctx.writeAndFlush(new TextWebSocketFrame(sb.toString()));
    }

    private static @NotNull String escapeHeader(@NotNull String s) {
        return s.replace("\\", "\\\\").replace("\n", "\\n").replace(":", "\\c");
    }

    private record ParsedFrame(@NotNull String command, @NotNull Map<String, String> headers, @Nullable String body) {
    }

    private static @Nullable ParsedFrame parseFrame(@NotNull String block) {
        String b = block.trim();
        int split = b.indexOf("\n\n");
        String headPart;
        String body;
        if (split < 0) {
            headPart = b;
            body = "";
        } else {
            headPart = b.substring(0, split);
            body = b.substring(split + 2);
        }
        String[] lines = headPart.split("\n");
        if (lines.length == 0) {
            return null;
        }
        String command = lines[0].trim();
        if (command.isEmpty()) {
            return null;
        }
        Map<String, String> headers = new LinkedHashMap<>();
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i];
            int c = line.indexOf(':');
            if (c <= 0) {
                continue;
            }
            String k = StompBroker.hkey(line.substring(0, c));
            String v = line.substring(c + 1).trim();
            headers.put(k, v);
        }
        return new ParsedFrame(command, headers, body);
    }
}
