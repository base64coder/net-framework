package com.dtc.core.network.mqtt.codec;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import io.netty.handler.codec.TooLongFrameException;

/**
 * MQTT 帧解码器：按规范 §2.2 Remaining Length 拆包，输出完整 MQTT Control Packet（含 Fixed Header）。
 */
public class MqttFrameDecoder extends ByteToMessageDecoder {

    private static final Logger log = LoggerFactory.getLogger(MqttFrameDecoder.class);

    private final int maxPacketSize;

    public MqttFrameDecoder() {
        this(1024 * 1024);
    }

    public MqttFrameDecoder(int maxPacketSize) {
        this.maxPacketSize = maxPacketSize;
    }

    @Override
    protected void decode(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf in, @NotNull List<Object> out) {
        if (in.readableBytes() < 2) {
            return;
        }

        int startIndex = in.readerIndex();
        int remainingLength = peekRemainingLength(in, startIndex + 1);
        if (remainingLength < 0) {
            return;
        }

        if (remainingLength > maxPacketSize) {
            throw new TooLongFrameException("MQTT packet too large: " + remainingLength);
        }

        int remainingLengthFieldBytes = remainingLengthFieldSize(in, startIndex + 1);
        if (remainingLengthFieldBytes <= 0) {
            return;
        }

        int frameLength = 1 + remainingLengthFieldBytes + remainingLength;
        if (in.readableBytes() < frameLength) {
            return;
        }

        ByteBuf frame = in.readRetainedSlice(frameLength);
        out.add(frame);
        log.trace("Decoded MQTT frame: {} bytes", frameLength);
    }

    /**
     * 窥视 Remaining Length，不移动 readerIndex；-1 表示数据不完整，-2 表示非法。
     */
    static int peekRemainingLength(@NotNull ByteBuf buffer, int index) {
        int multiplier = 1;
        int value = 0;
        int encodedByte;
        int iterations = 0;

        do {
            if (index >= buffer.writerIndex()) {
                return -1;
            }
            encodedByte = buffer.getByte(index++);
            value += (encodedByte & 0x7F) * multiplier;
            multiplier *= 128;
            iterations++;
            if (iterations > 4) {
                return -2;
            }
        } while ((encodedByte & 0x80) != 0);

        return value;
    }

    static int remainingLengthFieldSize(@NotNull ByteBuf buffer, int index) {
        int size = 0;
        int encodedByte;
        do {
            if (index + size >= buffer.writerIndex()) {
                return -1;
            }
            encodedByte = buffer.getByte(index + size);
            size++;
            if (size > 4) {
                return -1;
            }
        } while ((encodedByte & 0x80) != 0);
        return size;
    }
}
