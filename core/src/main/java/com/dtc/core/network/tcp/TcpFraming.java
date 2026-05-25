package com.dtc.core.network.tcp;

import java.nio.charset.StandardCharsets;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;

/**
 * TCP 应用层帧格式：载荷为 {@code [1B 类型][N B 数据]}。
 * <p>Netty {@link io.netty.handler.codec.LengthFieldBasedFrameDecoder} /
 * {@link io.netty.handler.codec.LengthFieldPrepender} 负责在链路上添加/剥离 4 字节长度前缀。
 */
public final class TcpFraming {

    public static final byte TYPE_HEARTBEAT = 0x01;
    public static final byte TYPE_DATA = 0x02;
    public static final byte TYPE_CONTROL = 0x03;
    public static final byte TYPE_ERROR = 0x04;
    public static final byte TYPE_UNKNOWN = (byte) 0xFF;

    private TcpFraming() {
    }

    /**
     * 写出应用层帧（类型 + 体）；由 {@code LengthFieldPrepender} 自动加 4 字节长度前缀。
     */
    public static void writeFrame(
            @NotNull ChannelHandlerContext ctx,
            byte type,
            @NotNull byte[] body) {
        ByteBuf buf = ctx.alloc().buffer(1 + body.length);
        buf.writeByte(type);
        buf.writeBytes(body);
        ctx.writeAndFlush(buf);
    }

    public static void writeData(@NotNull ChannelHandlerContext ctx, @NotNull String text) {
        writeFrame(ctx, TYPE_DATA, text.getBytes(StandardCharsets.UTF_8));
    }

    public static void writeError(@NotNull ChannelHandlerContext ctx, @NotNull byte[] jsonPayload) {
        writeFrame(ctx, TYPE_ERROR, jsonPayload);
    }

    public static void writeHeartbeatAck(@NotNull ChannelHandlerContext ctx) {
        writeFrame(ctx, TYPE_HEARTBEAT, new byte[0]);
    }

    public static void writeControlAck(@NotNull ChannelHandlerContext ctx) {
        writeFrame(ctx, TYPE_CONTROL, new byte[0]);
    }

    public static void writeUnknownAck(@NotNull ChannelHandlerContext ctx) {
        writeFrame(ctx, TYPE_UNKNOWN, new byte[0]);
    }

    @Nullable
    public static String readUtf8Body(@NotNull ByteBuf messageBody) {
        if (messageBody.readableBytes() == 0) {
            return "";
        }
        byte[] data = new byte[messageBody.readableBytes()];
        messageBody.readBytes(data);
        return new String(data, StandardCharsets.UTF_8);
    }
}
