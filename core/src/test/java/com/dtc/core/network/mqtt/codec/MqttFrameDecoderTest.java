package com.dtc.core.network.mqtt.codec;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

@DisplayName("MqttFrameDecoder")
class MqttFrameDecoderTest {

    @Test
    @DisplayName("拆包 CONNECT 帧")
    void decodesConnectFrame() {
        byte[] connect = buildConnectPacket("live-test-client");
        EmbeddedChannel channel = new EmbeddedChannel(new MqttFrameDecoder());

        channel.writeInbound(Unpooled.wrappedBuffer(connect));
        ByteBuf frame = channel.readInbound();

        assertEquals(connect.length, frame.readableBytes());
        assertEquals(0x10, frame.getByte(0) & 0xF0);

        frame.release();
        assertNull(channel.readInbound());
    }

    @Test
    @DisplayName("粘包拆成两帧")
    void decodesTwoFramesFromSingleBuffer() {
        byte[] connect = buildConnectPacket("a");
        byte[] ping = new byte[] { (byte) 0xC0, 0x00 };
        byte[] combined = new byte[connect.length + ping.length];
        System.arraycopy(connect, 0, combined, 0, connect.length);
        System.arraycopy(ping, 0, combined, connect.length, ping.length);

        EmbeddedChannel channel = new EmbeddedChannel(new MqttFrameDecoder());
        channel.writeInbound(Unpooled.wrappedBuffer(combined));

        ByteBuf first = channel.readInbound();
        ByteBuf second = channel.readInbound();
        assertEquals(connect.length, first.readableBytes());
        assertEquals(2, second.readableBytes());
        assertEquals(0xC0, second.getByte(0) & 0xF0);

        first.release();
        second.release();
    }

    private static byte[] buildConnectPacket(String clientId) {
        byte[] id = clientId.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        int rem = 2 + 4 + 2 + 1 + 1 + 2 + id.length;
        ByteBuf buf = Unpooled.buffer();
        buf.writeByte(0x10);
        writeRemainingLength(buf, rem);
        buf.writeShort(4);
        buf.writeBytes("MQTT".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        buf.writeByte(4);
        buf.writeByte(0x02);
        buf.writeByte(0x00);
        buf.writeByte(60);
        buf.writeShort(id.length);
        buf.writeBytes(id);
        byte[] out = new byte[buf.readableBytes()];
        buf.readBytes(out);
        buf.release();
        return out;
    }

    private static void writeRemainingLength(ByteBuf buf, int length) {
        do {
            int digit = length % 128;
            length /= 128;
            if (length > 0) {
                digit |= 0x80;
            }
            buf.writeByte(digit);
        } while (length > 0);
    }
}
