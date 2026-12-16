package com.dtc.gateway.protocol;

import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketFrameDecoder;
import io.netty.handler.codec.http.websocketx.WebSocketFrameEncoder;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.util.AttributeKey;
import io.netty.util.ReferenceCountUtil;

import java.util.Locale;
import java.util.Map;

/**
 * TCP 与 WebSocket 双栈同构帧写出器。
 * <ul>
 *   <li>TCP 通道：直接写出 10B 头 + payload {@link ByteBuf}，由管线中的 {@code LengthFieldPrepender(4)} 自动补 4B 长度头；</li>
 *   <li>WebSocket 通道：自动包装为 {@code new BinaryWebSocketFrame(buf)} 写出，帧内首字节即 {@code 0x10/0x11}；</li>
 *   <li>异常或通道已关闭分支强制释放传入 {@link ByteBuf}，确保 {@code PARANOID} 级别零泄漏。</li>
 * </ul>
 */
public final class DualStackFrameWriter {

    public static final AttributeKey<String> TRANSPORT_PROTOCOL_KEY =
            AttributeKey.valueOf("dtc.gateway.transportProtocol");

    public static final String PROTOCOL_TCP = "tcp";
    public static final String PROTOCOL_WEBSOCKET = "websocket";

    private DualStackFrameWriter() {
    }

    public static void markProtocol(Channel channel, String transportProtocol) {
        if (channel == null || transportProtocol == null) {
            return;
        }
        String norm = transportProtocol.trim().toLowerCase(Locale.ROOT);
        if (norm.contains("ws") || norm.contains("websocket")) {
            channel.attr(TRANSPORT_PROTOCOL_KEY).set(PROTOCOL_WEBSOCKET);
        } else {
            channel.attr(TRANSPORT_PROTOCOL_KEY).set(PROTOCOL_TCP);
        }
    }

    public static void markWebSocket(Channel channel) {
        if (channel != null) {
            channel.attr(TRANSPORT_PROTOCOL_KEY).set(PROTOCOL_WEBSOCKET);
        }
    }

    public static void markTcp(Channel channel) {
        if (channel != null) {
            channel.attr(TRANSPORT_PROTOCOL_KEY).set(PROTOCOL_TCP);
        }
    }

    public static boolean isWebSocketChannel(Channel channel) {
        if (channel == null) {
            return false;
        }
        String marked = channel.attr(TRANSPORT_PROTOCOL_KEY).get();
        if (PROTOCOL_WEBSOCKET.equals(marked)) {
            return true;
        }
        if (PROTOCOL_TCP.equals(marked)) {
            return false;
        }
        ChannelPipeline pipeline = channel.pipeline();
        if (pipeline == null) {
            return false;
        }
        for (Map.Entry<String, ChannelHandler> entry : pipeline) {
            String name = entry.getKey();
            ChannelHandler handler = entry.getValue();
            if (handler instanceof WebSocketServerProtocolHandler
                    || handler instanceof WebSocketFrameEncoder
                    || handler instanceof WebSocketFrameDecoder
                    || "websocketHandler".equalsIgnoreCase(name)
                    || "wsDecoder".equalsIgnoreCase(name)
                    || "wsEncoder".equalsIgnoreCase(name)) {
                channel.attr(TRANSPORT_PROTOCOL_KEY).set(PROTOCOL_WEBSOCKET);
                return true;
            }
        }
        return false;
    }

    /**
     * 写出已编码的 10B 头 + 载荷 {@link ByteBuf}（接管 {@code encodedBuf} 所有权）。
     */
    public static ChannelFuture writeAndFlush(Channel channel, ByteBuf encodedBuf) {
        if (encodedBuf == null) {
            return null;
        }
        if (channel == null || !channel.isActive()) {
            ReferenceCountUtil.safeRelease(encodedBuf);
            return null;
        }
        try {
            if (isWebSocketChannel(channel)) {
                return channel.writeAndFlush(new BinaryWebSocketFrame(encodedBuf));
            }
            return channel.writeAndFlush(encodedBuf);
        } catch (Throwable t) {
            // 若包装或写出前抛异常且尚未移交 Netty 出站缓冲，兜底释放避免泄漏
            if (encodedBuf.refCnt() > 0) {
                ReferenceCountUtil.safeRelease(encodedBuf);
            }
            throw t;
        }
    }

    /**
     * 将 {@link GamePacket} 按双栈同构格式编码并写出到客户端。
     */
    public static ChannelFuture writeAndFlushPacket(
            Channel channel,
            GamePacket packet,
            GamePacketCodec codec,
            CompressionType compression) {
        if (channel == null || packet == null || codec == null || !channel.isActive()) {
            return null;
        }
        ByteBuf buf = codec.encode(channel.alloc(), packet, compression);
        return writeAndFlush(channel, buf);
    }
}
