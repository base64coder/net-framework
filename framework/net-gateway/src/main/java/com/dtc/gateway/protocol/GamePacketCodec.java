package com.dtc.gateway.protocol;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;
import io.netty.handler.codec.MessageToMessageDecoder;
import io.netty.handler.codec.MessageToMessageEncoder;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketFrame;

import java.util.List;
import java.util.Objects;

/**
 * {@link GamePacket} 10 字节定长头编解码器及 TCP / WebSocket 双栈同构管线适配器。
 */
public final class GamePacketCodec {

    private final PayloadCompressor compressor;

    public GamePacketCodec() {
        this(new PayloadCompressor());
    }

    public GamePacketCodec(PayloadCompressor compressor) {
        this.compressor = Objects.requireNonNull(compressor, "compressor");
    }

    public PayloadCompressor getCompressor() {
        return compressor;
    }

    /**
     * 将 {@link GamePacket} 编码为池化 {@link ByteBuf}。
     * 若 {@code packet.compressionType() != NONE} 且入参 {@code payload} 尚未预压缩，
     * 请调用 {@link #encode(ByteBufAllocator, GamePacket, CompressionType)}。
     */
    public ByteBuf encodeRaw(ByteBufAllocator allocator, GamePacket packet) {
        Objects.requireNonNull(allocator, "allocator");
        Objects.requireNonNull(packet, "packet");
        byte[] body = packet.payload();
        ByteBuf buf = allocator.buffer(GamePacket.HEADER_BYTES + body.length);
        boolean success = false;
        try {
            buf.writeByte(packet.frameType());
            buf.writeShort(packet.moduleId() & 0xFFFF);
            buf.writeShort(packet.cmdId() & 0xFFFF);
            buf.writeInt(packet.seqId());
            buf.writeByte(packet.flags());
            if (body.length > 0) {
                buf.writeBytes(body);
            }
            success = true;
            return buf;
        } finally {
            if (!success) {
                buf.release();
            }
        }
    }

    /**
     * 按目标压缩算法压缩（若需要）并编码为池化 {@link ByteBuf}。
     * <ul>
     *   <li>若 {@code targetCompression} 为 {@code null}，则使用 {@code packet.compressionType()} 压缩原始载荷；</li>
     *   <li>写入线缆的 {@code flags} 自动同步为对应压缩标志位。</li>
     * </ul>
     */
    public ByteBuf encode(ByteBufAllocator allocator, GamePacket packet, CompressionType targetCompression) {
        Objects.requireNonNull(allocator, "allocator");
        Objects.requireNonNull(packet, "packet");
        CompressionType effective = (targetCompression != null) ? targetCompression : packet.compressionType();
        byte[] wireBody = compressor.compress(packet.payload(), effective);
        byte wireFlags = effective.applyToFlags(packet.flags());

        ByteBuf buf = allocator.buffer(GamePacket.HEADER_BYTES + wireBody.length);
        boolean success = false;
        try {
            buf.writeByte(packet.frameType());
            buf.writeShort(packet.moduleId() & 0xFFFF);
            buf.writeShort(packet.cmdId() & 0xFFFF);
            buf.writeInt(packet.seqId());
            buf.writeByte(wireFlags);
            if (wireBody.length > 0) {
                buf.writeBytes(wireBody);
            }
            success = true;
            return buf;
        } finally {
            if (!success) {
                buf.release();
            }
        }
    }

    /**
     * 从剥离传输层外壳后的 {@link ByteBuf} 解码并自动按 {@code flags} 解压（带 Zip Bomb 防护）。
     * 注意：本方法不改变 {@code frame} 的引用计数，由调用方负责释放。
     */
    public GamePacket decode(ByteBuf frame) {
        return decode(frame, true);
    }

    /**
     * 从 {@link ByteBuf} 解码 {@link GamePacket}。
     *
     * @param frame             输入帧（首字节须为 {@code 0x10} 或 {@code 0x11}）
     * @param decompressPayload {@code true} 时网关自动解压并校验 Zip Bomb 上限；{@code false} 时保留线缆压缩字节直通透传
     */
    public GamePacket decode(ByteBuf frame, boolean decompressPayload) {
        if (frame == null || frame.readableBytes() < GamePacket.HEADER_BYTES) {
            int readable = frame == null ? 0 : frame.readableBytes();
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "GamePacket frame shorter than 10-byte header: " + readable);
        }
        int startIndex = frame.readerIndex();
        byte frameType = frame.getByte(startIndex);
        if (!GamePacket.isGameBinaryFrame(frameType)) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "Unsupported game frameType: 0x" + Integer.toHexString(frameType & 0xFF));
        }

        int moduleId = frame.getUnsignedShort(startIndex + 1);
        int cmdId = frame.getUnsignedShort(startIndex + 3);
        int seqId = frame.getInt(startIndex + 5);
        byte flags = frame.getByte(startIndex + 9);
        CompressionType compression = CompressionType.fromFlags(flags);

        int bodyLength = frame.readableBytes() - GamePacket.HEADER_BYTES;
        byte[] wireBody;
        if (bodyLength == 0) {
            wireBody = GamePacket.EMPTY_PAYLOAD;
        } else {
            wireBody = new byte[bodyLength];
            frame.getBytes(startIndex + GamePacket.HEADER_BYTES, wireBody);
        }
        // 推进 readerIndex 到末尾，符合 Netty 解码器消费语义
        frame.readerIndex(startIndex + GamePacket.HEADER_BYTES + bodyLength);

        if (!decompressPayload) {
            return new GamePacket(frameType, moduleId, cmdId, seqId, flags, wireBody);
        }
        byte[] plainBody = compressor.decompress(wireBody, compression);
        byte normalizedFlags = CompressionType.NONE.applyToFlags(flags);
        return new GamePacket(frameType, moduleId, cmdId, seqId, normalizedFlags, plainBody);
    }

    /**
     * 创建挂载在 TCP {@code LengthFieldBasedFrameDecoder} 之后的解码处理器：
     * 仅接管 {@code 0x10/0x11} 游戏二进制帧，存量 {@code 0x01~0x04} 帧 {@code retain()} 后原样放行。
     */
    public ChannelHandler newTcpDecoder() {
        return new MessageToMessageDecoder<ByteBuf>() {
            @Override
            protected void decode(ChannelHandlerContext ctx, ByteBuf msg, List<Object> out) {
                if (GamePacket.isGameBinaryFrame(msg)) {
                    DualStackFrameWriter.markTcp(ctx.channel());
                    out.add(GamePacketCodec.this.decode(msg, true));
                } else {
                    out.add(msg.retain());
                }
            }
        };
    }

    /**
     * 创建挂载在 TCP {@code LengthFieldPrepender(4)} 之后的编码处理器。
     */
    public ChannelHandler newTcpEncoder() {
        return new MessageToByteEncoder<GamePacket>() {
            @Override
            protected void encode(ChannelHandlerContext ctx, GamePacket msg, ByteBuf out) {
                CompressionType compression = msg.compressionType();
                byte[] wireBody = compressor.compress(msg.payload(), compression);
                byte wireFlags = compression.applyToFlags(msg.flags());
                out.writeByte(msg.frameType());
                out.writeShort(msg.moduleId() & 0xFFFF);
                out.writeShort(msg.cmdId() & 0xFFFF);
                out.writeInt(msg.seqId());
                out.writeByte(wireFlags);
                if (wireBody.length > 0) {
                    out.writeBytes(wireBody);
                }
            }
        };
    }

    /**
     * 创建挂载在 WebSocket 握手处理器之后的解码处理器：
     * {@link BinaryWebSocketFrame}（首字节 {@code 0x10/0x11}）直接解码为同一 {@link GamePacket}，其余帧原样放行。
     */
    public ChannelHandler newWebSocketDecoder() {
        return new MessageToMessageDecoder<WebSocketFrame>() {
            @Override
            protected void decode(ChannelHandlerContext ctx, WebSocketFrame frame, List<Object> out) {
                if (frame instanceof BinaryWebSocketFrame binaryFrame
                        && GamePacket.isGameBinaryFrame(binaryFrame.content())) {
                    DualStackFrameWriter.markWebSocket(ctx.channel());
                    out.add(GamePacketCodec.this.decode(binaryFrame.content(), true));
                } else {
                    out.add(frame.retain());
                }
            }
        };
    }

    /**
     * 创建 WebSocket 下行编码处理器：将 {@link GamePacket} 编码为同构 10B 头 + 载荷并包装为 {@link BinaryWebSocketFrame}。
     */
    public ChannelHandler newWebSocketEncoder() {
        return new MessageToMessageEncoder<GamePacket>() {
            @Override
            protected void encode(ChannelHandlerContext ctx, GamePacket msg, List<Object> out) {
                ByteBuf encoded = GamePacketCodec.this.encode(ctx.alloc(), msg, msg.compressionType());
                out.add(new BinaryWebSocketFrame(encoded));
            }
        };
    }
}
