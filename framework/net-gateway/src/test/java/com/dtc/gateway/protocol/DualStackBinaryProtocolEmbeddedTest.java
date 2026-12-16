package com.dtc.gateway.protocol;

import com.dtc.gateway.ratelimit.ReplaySeqValidator;
import com.dtc.gateway.ratelimit.TokenBucketRateLimiter;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.codec.LengthFieldPrepender;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 {@code Type=0x10/0x11} 游戏二进制协议在 TCP 与 WebSocket 双通道字节级 100% 同构、
 * LZ4/Zstd 压缩与超 1MB Zip Bomb 防护、限流防重放及 {@code ByteBuf.refCnt() == 0} 零内存泄漏。
 */
class DualStackBinaryProtocolEmbeddedTest {

    private static final int MAX_1MB = 1024 * 1024;

    @ParameterizedTest
    @EnumSource(CompressionType.class)
    void tcpAndWebSocketPipelinesAreByteForByteIsomorphicWithZeroByteBufLeaks(CompressionType compression) {
        PayloadCompressor compressor = new PayloadCompressor(MAX_1MB);
        GamePacketCodec codec = new GamePacketCodec(compressor);

        byte[] rawPayload = ("{\"roomId\":8801,\"action\":\"CAST_SKILL\",\"skillId\":42,\"trace\":\""
                + "X".repeat(2048) + "\"}").getBytes(StandardCharsets.UTF_8);
        GamePacket outboundPacket = GamePacket.request(4, 101, 77, compression, rawPayload);

        EmbeddedChannel tcpChannel = new EmbeddedChannel(
                new LengthFieldBasedFrameDecoder(MAX_1MB * 2, 0, 4, 0, 4),
                new LengthFieldPrepender(4),
                codec.newTcpDecoder(),
                codec.newTcpEncoder()
        );
        EmbeddedChannel wsChannel = new EmbeddedChannel(
                codec.newWebSocketDecoder(),
                codec.newWebSocketEncoder()
        );
        DualStackFrameWriter.markTcp(tcpChannel);
        DualStackFrameWriter.markWebSocket(wsChannel);

        try {
            // 1. 测试下行 DualStackFrameWriter 双栈编码同构性
            ByteBuf tcpRawOut = codec.encode(PooledByteBufAllocator.DEFAULT, outboundPacket, compression);
            ByteBuf wsRawOut = codec.encode(PooledByteBufAllocator.DEFAULT, outboundPacket, compression);
            assertNotNull(DualStackFrameWriter.writeAndFlush(tcpChannel, tcpRawOut));
            assertNotNull(DualStackFrameWriter.writeAndFlush(wsChannel, wsRawOut));

            // TCP 出站经 LengthFieldPrepender(4) 会产出 4B 长度头 + 实际帧（或合并帧）
            byte[] tcpWireBytes = drainTcpOutboundBytesAndRelease(tcpChannel);
            assertTrue(tcpWireBytes.length >= 4 + GamePacket.HEADER_BYTES);
            int declaredLength = ByteBuffer.wrap(tcpWireBytes, 0, 4).getInt();
            assertEquals(tcpWireBytes.length - 4, declaredLength);
            byte[] tcpAppFrameBytes = Arrays.copyOfRange(tcpWireBytes, 4, tcpWireBytes.length);

            BinaryWebSocketFrame wsOutboundFrame = wsChannel.readOutbound();
            assertNotNull(wsOutboundFrame);
            byte[] wsAppFrameBytes;
            try {
                wsAppFrameBytes = ByteBufUtil.getBytes(wsOutboundFrame.content());
            } finally {
                wsOutboundFrame.release();
            }
            assertEquals(0, wsOutboundFrame.refCnt(), "WebSocket outbound frame refCnt must reach 0");

            // 核心断言：剥离 TCP 4B 长度头后，TCP 与 WebSocket 应用层二进制字节流 100% 一模一样！
            assertArrayEquals(tcpAppFrameBytes, wsAppFrameBytes,
                    "TCP and WebSocket binary frames must be 100% byte-for-byte isomorphic");
            assertEquals(GamePacket.FRAME_TYPE_REQ_RESP, tcpAppFrameBytes[0]);

            // 2. 将同一份线上字节分别送入 TCP 与 WebSocket 入站管线，验证解码结果完全一致且 refCnt 归零
            ByteBuf tcpInboundBuf = PooledByteBufAllocator.DEFAULT.buffer(tcpWireBytes.length);
            tcpInboundBuf.writeBytes(tcpWireBytes);
            assertTrue(tcpChannel.writeInbound(tcpInboundBuf));
            assertEquals(0, tcpInboundBuf.refCnt(), "TCP inbound ByteBuf refCnt must reach 0");

            ByteBuf wsInboundContent = PooledByteBufAllocator.DEFAULT.buffer(wsAppFrameBytes.length);
            wsInboundContent.writeBytes(wsAppFrameBytes);
            BinaryWebSocketFrame wsInboundFrame = new BinaryWebSocketFrame(wsInboundContent);
            assertTrue(wsChannel.writeInbound(wsInboundFrame));
            assertEquals(0, wsInboundFrame.refCnt(), "WebSocket inbound BinaryWebSocketFrame refCnt must reach 0");

            GamePacket decodedFromTcp = tcpChannel.readInbound();
            GamePacket decodedFromWs = wsChannel.readInbound();
            assertNotNull(decodedFromTcp);
            assertNotNull(decodedFromWs);
            assertEquals(decodedFromTcp, decodedFromWs);
            assertEquals(4, decodedFromTcp.moduleId());
            assertEquals(101, decodedFromTcp.cmdId());
            assertEquals(77, decodedFromTcp.seqId());
            assertEquals(CompressionType.NONE, decodedFromTcp.compressionType());
            assertArrayEquals(rawPayload, decodedFromTcp.payload());
        } finally {
            tcpChannel.finishAndReleaseAll();
            wsChannel.finishAndReleaseAll();
        }
    }

    @Test
    void legacyFramesPassThroughWithoutMutationOrLeak() {
        GamePacketCodec codec = new GamePacketCodec(new PayloadCompressor(MAX_1MB));
        EmbeddedChannel tcpChannel = new EmbeddedChannel(codec.newTcpDecoder());
        EmbeddedChannel wsChannel = new EmbeddedChannel(codec.newWebSocketDecoder());

        try {
            // TCP 存量 0x02 JSON 文本帧透传
            ByteBuf legacyTcp = PooledByteBufAllocator.DEFAULT.buffer(16);
            legacyTcp.writeByte(0x02);
            legacyTcp.writeBytes("{\"ping\":1}".getBytes(StandardCharsets.UTF_8));
            assertTrue(tcpChannel.writeInbound(legacyTcp));
            ByteBuf passedTcp = tcpChannel.readInbound();
            assertNotNull(passedTcp);
            assertEquals(0x02, passedTcp.readByte());
            passedTcp.release();
            assertEquals(0, legacyTcp.refCnt());

            // WebSocket 存量 TextWebSocketFrame (STOMP) 透传
            TextWebSocketFrame stompText = new TextWebSocketFrame("CONNECT\naccept-version:1.2\n\n\0");
            assertTrue(wsChannel.writeInbound(stompText));
            TextWebSocketFrame passedText = wsChannel.readInbound();
            assertNotNull(passedText);
            assertTrue(passedText.text().startsWith("CONNECT"));
            passedText.release();
            assertEquals(0, stompText.refCnt());
        } finally {
            tcpChannel.finishAndReleaseAll();
            wsChannel.finishAndReleaseAll();
        }
    }

    @Test
    void zipBombOverOneMegabyteIsBlockedImmediatelyInBothLz4AndZstd() {
        PayloadCompressor strictCompressor = new PayloadCompressor(MAX_1MB);
        PayloadCompressor oversizedProducer = new PayloadCompressor(MAX_1MB * 4);
        GamePacketCodec strictCodec = new GamePacketCodec(strictCompressor);

        byte[] twoMegabytesZeros = new byte[MAX_1MB + 65536]; // > 1MB

        // 1. LZ4 真实超 1MB 压缩包在解码时被立即拦截，且输入 ByteBuf 正常释放无泄漏
        byte[] lz4BombBody = oversizedProducer.compress(twoMegabytesZeros, CompressionType.LZ4);
        assertTrue(lz4BombBody.length < 16384, "Compressed 1MB+ zero array should be tiny on wire");
        ByteBuf lz4Frame = buildRawWireFrame(GamePacket.FRAME_TYPE_REQ_RESP, 4, 1, 1,
                CompressionType.LZ4.getCode(), lz4BombBody);
        try {
            GatewayProtocolException ex = assertThrows(
                    GatewayProtocolException.class,
                    () -> strictCodec.decode(lz4Frame, true));
            assertEquals(GatewayProtocolException.ERR_ZIP_BOMB, ex.getErrorCode());
        } finally {
            lz4Frame.release();
            assertEquals(0, lz4Frame.refCnt());
        }

        // 2. LZ4 伪造 1GB 原始长度头：必须在分配数组前零 OOM 拒绝
        byte[] forgedLz4Header = ByteBuffer.allocate(8).putInt(1024 * 1024 * 1024).putInt(0).array();
        GatewayProtocolException forgedEx = assertThrows(
                GatewayProtocolException.class,
                () -> strictCompressor.decompress(forgedLz4Header, CompressionType.LZ4));
        assertEquals(GatewayProtocolException.ERR_ZIP_BOMB, forgedEx.getErrorCode());

        // 3. Zstd 真实超 1MB 压缩炸弹在 EmbeddedChannel 管线中被拦截且 ByteBuf refCnt 归零
        byte[] zstdBombBody = oversizedProducer.compress(twoMegabytesZeros, CompressionType.ZSTD);
        EmbeddedChannel wsChannel = new EmbeddedChannel(strictCodec.newWebSocketDecoder());
        ByteBuf zstdBuf = buildRawWireFrame(GamePacket.FRAME_TYPE_PUSH, 4, 2, 9,
                CompressionType.ZSTD.getCode(), zstdBombBody);
        BinaryWebSocketFrame bombWsFrame = new BinaryWebSocketFrame(zstdBuf);
        try {
            DecoderException decEx = assertThrows(DecoderException.class, () -> wsChannel.writeInbound(bombWsFrame));
            GatewayProtocolException cause = assertInstanceOf(GatewayProtocolException.class, decEx.getCause());
            assertEquals(GatewayProtocolException.ERR_ZIP_BOMB, cause.getErrorCode());
            assertEquals(0, bombWsFrame.refCnt(), "Rejected Zip Bomb frame must still be released to refCnt 0");
        } finally {
            wsChannel.finishAndReleaseAll();
        }
    }

    @Test
    void tokenBucketRateLimiterAndReplaySeqValidatorEnforceStrictGuards() {
        AtomicLong fakeNano = new AtomicLong(1_000_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(3, 10.0, fakeNano::get);
        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire(), "4th immediate packet must be rate-limited");

        // 推进 100ms（10 permits/s 刚好恢复 1 个令牌）
        fakeNano.addAndGet(100_000_000L);
        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());

        // ReplaySeqValidator 支持 uint32 无符号严格递增（包含跨 Integer.MAX_VALUE 高位区间）
        ReplaySeqValidator validator = new ReplaySeqValidator();
        assertFalse(validator.validateAndAdvance(0), "seqId 0 must be rejected when initial is 0");
        assertTrue(validator.validateAndAdvance(1));
        assertFalse(validator.validateAndAdvance(1), "Duplicate seqId must be rejected");
        assertTrue(validator.validateAndAdvance(2));
        assertFalse(validator.validateAndAdvance(1), "Rollback seqId must be rejected");

        int unsignedHigh = Integer.parseUnsignedInt("3000000000");
        assertTrue(validator.validateAndAdvance(unsignedHigh));
        assertTrue(validator.validateAndAdvance(Integer.parseUnsignedInt("3000000001")));
    }

    private static ByteBuf buildRawWireFrame(
            byte frameType, int moduleId, int cmdId, int seqId, byte flags, byte[] wireBody) {
        ByteBuf buf = PooledByteBufAllocator.DEFAULT.buffer(GamePacket.HEADER_BYTES + wireBody.length);
        buf.writeByte(frameType);
        buf.writeShort(moduleId);
        buf.writeShort(cmdId);
        buf.writeInt(seqId);
        buf.writeByte(flags);
        buf.writeBytes(wireBody);
        return buf;
    }

    private static byte[] drainTcpOutboundBytesAndRelease(EmbeddedChannel channel) {
        ByteBuf composite = Unpooled.buffer();
        try {
            Object msg;
            while ((msg = channel.readOutbound()) != null) {
                ByteBuf part = (ByteBuf) msg;
                try {
                    composite.writeBytes(part);
                } finally {
                    part.release();
                    assertEquals(0, part.refCnt());
                }
            }
            return ByteBufUtil.getBytes(composite);
        } finally {
            composite.release();
        }
    }
}
