package com.dtc.gateway.broadcast;

import com.dtc.gateway.auth.GatewaySecurityConfig;
import com.dtc.gateway.protocol.CompressionType;
import com.dtc.gateway.protocol.DualStackFrameWriter;
import com.dtc.gateway.protocol.GamePacket;
import com.dtc.gateway.protocol.GamePacketCodec;
import com.dtc.gateway.protocol.PayloadCompressor;
import com.dtc.gateway.session.GameSession;
import com.dtc.gateway.session.SessionState;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.CompositeByteBuf;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.channel.Channel;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Collection;
import java.util.Objects;

/**
 * 零拷贝扇出多播器（{@code ByteBuf.retainedDuplicate()}）。
 * <ul>
 *   <li>对同一房间/广播报文仅执行 <strong>1 次序列化与压缩</strong> 生成池化 {@code baseBuf}；</li>
 *   <li>遍历目标连接时执行 {@code channel.isActive() && channel.isWritable()} 慢连接背压保护；</li>
 *   <li>TCP 通道写出 {@code baseBuf.retainedDuplicate()}，WebSocket 通道包装 {@code new BinaryWebSocketFrame(baseBuf.retainedDuplicate())}；</li>
 *   <li>{@code finally} 块强制执行 {@code baseBuf.release()}，确保 {@code PARANOID} 泄漏检测下引用计数严格闭环。</li>
 * </ul>
 */
@Singleton
public class ZeroCopyBroadcaster {

    public record BroadcastReport(int deliveredCount, int skippedSlowOrInactiveCount) {
    }

    private final GamePacketCodec codec;
    private final ByteBufAllocator allocator;

    public ZeroCopyBroadcaster() {
        this(new GamePacketCodec(), PooledByteBufAllocator.DEFAULT);
    }

    @Inject
    public ZeroCopyBroadcaster(GatewaySecurityConfig config) {
        this(
                new GamePacketCodec(new PayloadCompressor(config.getMaxUncompressedSize())),
                PooledByteBufAllocator.DEFAULT);
    }

    public ZeroCopyBroadcaster(GamePacketCodec codec, ByteBufAllocator allocator) {
        this.codec = Objects.requireNonNull(codec, "codec");
        this.allocator = Objects.requireNonNull(allocator, "allocator");
    }

    public GamePacketCodec getCodec() {
        return codec;
    }

    /**
     * 预编码单份池化基础缓冲区（调用方须传入 {@link #fanOutChannelsAndRelease} 或 {@link #fanOutSessionsAndRelease} 消费释放）。
     */
    public ByteBuf encodeBaseBuffer(GamePacket packet, CompressionType compression) {
        return codec.encode(allocator, packet, compression);
    }

    /**
     * 向一组 {@link GameSession} 执行零拷贝广播并可选记入各会话 60s 重连滑窗。
     */
    public BroadcastReport broadcastToSessions(
            GamePacket packet,
            CompressionType compression,
            Collection<GameSession> targetSessions,
            boolean recordForReconnect) {
        if (packet == null || targetSessions == null || targetSessions.isEmpty()) {
            return new BroadcastReport(0, 0);
        }
        ByteBuf baseBuf = encodeBaseBuffer(packet, compression);
        return fanOutSessionsAndRelease(baseBuf, packet, targetSessions, recordForReconnect, System.currentTimeMillis());
    }

    /**
     * 向一组原始 {@link Channel} 执行零拷贝广播（自动识别 TCP / WebSocket 双栈）。
     */
    public BroadcastReport broadcastToChannels(
            GamePacket packet,
            CompressionType compression,
            Collection<? extends Channel> targetChannels) {
        if (packet == null || targetChannels == null || targetChannels.isEmpty()) {
            return new BroadcastReport(0, 0);
        }
        ByteBuf baseBuf = encodeBaseBuffer(packet, compression);
        return fanOutChannelsAndRelease(baseBuf, targetChannels);
    }

    /**
     * 使用外部已编码的 {@code baseBuf} 对目标会话扇出写出，并在 {@code finally} 中释放 {@code baseBuf} 的基础引用。
     */
    public BroadcastReport fanOutSessionsAndRelease(
            ByteBuf baseBuf,
            GamePacket logicalPacket,
            Collection<GameSession> targetSessions,
            boolean recordForReconnect,
            long nowMillis) {
        Objects.requireNonNull(baseBuf, "baseBuf");
        int delivered = 0;
        int skipped = 0;
        try {
            if (targetSessions == null || targetSessions.isEmpty()) {
                return new BroadcastReport(0, 0);
            }
            for (GameSession session : targetSessions) {
                if (session == null || session.getState() == SessionState.CLOSED) {
                    skipped++;
                    continue;
                }
                GamePacket sequenced = null;
                if (recordForReconnect && logicalPacket != null) {
                    sequenced = session.getOutboundReplayBuffer().assignAndRecord(logicalPacket, nowMillis);
                }
                Channel ch = session.getChannel();
                if (ch != null && ch.isActive() && ch.isWritable()) {
                    if (sequenced == null || sequenced.seqId() == logicalPacket.seqId()) {
                        DualStackFrameWriter.writeAndFlush(ch, baseBuf.retainedDuplicate());
                    } else {
                        writeSessionSequencedZeroCopy(ch, baseBuf, sequenced.seqId());
                    }
                    delivered++;
                } else {
                    skipped++;
                }
            }
            return new BroadcastReport(delivered, skipped);
        } finally {
            baseBuf.release();
        }
    }

    /**
     * 当会话分配了独立单调下行 {@code seqId} 时，仅生成 10B 轻量包头并通过 {@code baseBuf.retainedSlice} 零拷贝共享已压缩载荷。
     */
    private void writeSessionSequencedZeroCopy(Channel ch, ByteBuf baseBuf, int sessionSeqId) {
        int baseIdx = baseBuf.readerIndex();
        int totalBytes = baseBuf.readableBytes();
        ByteBuf headerBuf = allocator.buffer(GamePacket.HEADER_BYTES, GamePacket.HEADER_BYTES);
        boolean handedOff = false;
        try {
            headerBuf.writeByte(baseBuf.getByte(baseIdx));
            headerBuf.writeShort(baseBuf.getUnsignedShort(baseIdx + 1));
            headerBuf.writeShort(baseBuf.getUnsignedShort(baseIdx + 3));
            headerBuf.writeInt(sessionSeqId);
            headerBuf.writeByte(baseBuf.getByte(baseIdx + 9));

            int bodyBytes = totalBytes - GamePacket.HEADER_BYTES;
            if (bodyBytes <= 0) {
                handedOff = true;
                DualStackFrameWriter.writeAndFlush(ch, headerBuf);
            } else {
                ByteBuf bodySlice = baseBuf.retainedSlice(baseIdx + GamePacket.HEADER_BYTES, bodyBytes);
                CompositeByteBuf composite = allocator.compositeBuffer(2);
                try {
                    composite.addComponents(true, headerBuf, bodySlice);
                } catch (Throwable t) {
                    bodySlice.release();
                    composite.release();
                    throw t;
                }
                handedOff = true;
                DualStackFrameWriter.writeAndFlush(ch, composite);
            }
        } finally {
            if (!handedOff && headerBuf.refCnt() > 0) {
                headerBuf.release();
            }
        }
    }

    /**
     * 使用外部已编码的 {@code baseBuf} 对目标 {@link Channel} 列表扇出写出，并在 {@code finally} 中释放 {@code baseBuf}。
     */
    public BroadcastReport fanOutChannelsAndRelease(
            ByteBuf baseBuf,
            Collection<? extends Channel> targetChannels) {
        Objects.requireNonNull(baseBuf, "baseBuf");
        int delivered = 0;
        int skipped = 0;
        try {
            if (targetChannels == null || targetChannels.isEmpty()) {
                return new BroadcastReport(0, 0);
            }
            for (Channel ch : targetChannels) {
                if (ch != null && ch.isActive() && ch.isWritable()) {
                    DualStackFrameWriter.writeAndFlush(ch, baseBuf.retainedDuplicate());
                    delivered++;
                } else {
                    skipped++;
                }
            }
            return new BroadcastReport(delivered, skipped);
        } finally {
            baseBuf.release();
        }
    }
}
