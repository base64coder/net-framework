package com.dtc.gateway.protocol;

import io.netty.buffer.ByteBuf;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * 游戏二进制双栈同构协议帧（TCP 与 {@code BinaryWebSocketFrame} 100% 字节级同构）。
 *
 * <pre>
 * +---------------+---------------+---------------+---------------+---------------+---------------+
 * | frameType(1B) | moduleId(2B)  |  cmdId(2B)    |   seqId(4B)   |   flags(1B)   | payload(N B)  |
 * |  0x10 / 0x11  |   uint16 BE   |   uint16 BE   |   uint32 BE   | comp|err|resv |   raw bytes   |
 * +---------------+---------------+---------------+---------------+---------------+---------------+
 * </pre>
 */
public final class GamePacket {

    /** 上行请求 / 下行响应帧类型 */
    public static final byte FRAME_TYPE_REQ_RESP = 0x10;
    /** 服务端主动下行 Push 帧类型 */
    public static final byte FRAME_TYPE_PUSH = 0x11;
    /** 定长包头字节数 */
    public static final int HEADER_BYTES = 10;

    /** flags bits[0..1]：压缩算法掩码（0=NONE, 1=LZ4, 2=ZSTD） */
    public static final byte FLAG_COMPRESSION_MASK = 0x03;
    /** flags bit[2]：错误响应标志（0x04） */
    public static final byte FLAG_ERROR = 0x04;

    public static final byte[] EMPTY_PAYLOAD = new byte[0];

    private final byte frameType;
    private final int moduleId;
    private final int cmdId;
    private final int seqId;
    private final byte flags;
    private final byte[] payload;

    public GamePacket(byte frameType, int moduleId, int cmdId, int seqId, byte flags, byte[] payload) {
        if (!isGameBinaryFrame(frameType)) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "Invalid game binary frameType: 0x" + Integer.toHexString(frameType & 0xFF));
        }
        if (moduleId < 0 || moduleId > 0xFFFF) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "moduleId out of uint16 range: " + moduleId);
        }
        if (cmdId < 0 || cmdId > 0xFFFF) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "cmdId out of uint16 range: " + cmdId);
        }
        // 校验压缩位合法性
        CompressionType.fromFlags(flags);
        this.frameType = frameType;
        this.moduleId = moduleId;
        this.cmdId = cmdId;
        this.seqId = seqId;
        this.flags = flags;
        this.payload = (payload == null || payload.length == 0) ? EMPTY_PAYLOAD : payload;
    }

    public static GamePacket request(int moduleId, int cmdId, int seqId, byte[] payload) {
        return new GamePacket(FRAME_TYPE_REQ_RESP, moduleId, cmdId, seqId, (byte) 0, payload);
    }

    public static GamePacket request(int moduleId, int cmdId, int seqId, CompressionType compression, byte[] payload) {
        byte flags = compression == null ? 0 : compression.applyToFlags((byte) 0);
        return new GamePacket(FRAME_TYPE_REQ_RESP, moduleId, cmdId, seqId, flags, payload);
    }

    public static GamePacket response(int moduleId, int cmdId, int seqId, byte[] payload) {
        return new GamePacket(FRAME_TYPE_REQ_RESP, moduleId, cmdId, seqId, (byte) 0, payload);
    }

    public static GamePacket push(int moduleId, int cmdId, int seqId, byte[] payload) {
        return new GamePacket(FRAME_TYPE_PUSH, moduleId, cmdId, seqId, (byte) 0, payload);
    }

    public static GamePacket push(int moduleId, int cmdId, int seqId, byte flags, byte[] payload) {
        return new GamePacket(FRAME_TYPE_PUSH, moduleId, cmdId, seqId, flags, payload);
    }

    public static GamePacket errorResponse(int moduleId, int cmdId, int seqId, int errorCode, String message) {
        String json = "{\"code\":" + errorCode + ",\"message\":\"" + escapeJson(message) + "\"}";
        return new GamePacket(
                FRAME_TYPE_REQ_RESP,
                moduleId & 0xFFFF,
                cmdId & 0xFFFF,
                seqId,
                FLAG_ERROR,
                json.getBytes(StandardCharsets.UTF_8));
    }

    public static GamePacket errorPush(int moduleId, int cmdId, int seqId, int errorCode, String message) {
        String json = "{\"code\":" + errorCode + ",\"message\":\"" + escapeJson(message) + "\"}";
        return new GamePacket(
                FRAME_TYPE_PUSH,
                moduleId & 0xFFFF,
                cmdId & 0xFFFF,
                seqId,
                FLAG_ERROR,
                json.getBytes(StandardCharsets.UTF_8));
    }

    public static boolean isGameBinaryFrame(byte frameType) {
        return frameType == FRAME_TYPE_REQ_RESP || frameType == FRAME_TYPE_PUSH;
    }

    public static boolean isGameBinaryFrame(ByteBuf buf) {
        return buf != null && buf.isReadable() && isGameBinaryFrame(buf.getByte(buf.readerIndex()));
    }

    public byte frameType() {
        return frameType;
    }

    public int moduleId() {
        return moduleId;
    }

    public int cmdId() {
        return cmdId;
    }

    public int seqId() {
        return seqId;
    }

    public long unsignedSeqId() {
        return Integer.toUnsignedLong(seqId);
    }

    public byte flags() {
        return flags;
    }

    public byte[] payload() {
        return payload;
    }

    public int opcode() {
        return ((moduleId & 0xFFFF) << 16) | (cmdId & 0xFFFF);
    }

    public CompressionType compressionType() {
        return CompressionType.fromFlags(flags);
    }

    public boolean isError() {
        return (flags & FLAG_ERROR) != 0;
    }

    public boolean isPush() {
        return frameType == FRAME_TYPE_PUSH;
    }

    private static String escapeJson(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(input.length() + 8);
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof GamePacket that)) {
            return false;
        }
        return frameType == that.frameType
                && moduleId == that.moduleId
                && cmdId == that.cmdId
                && seqId == that.seqId
                && flags == that.flags
                && Arrays.equals(payload, that.payload);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(frameType, moduleId, cmdId, seqId, flags);
        result = 31 * result + Arrays.hashCode(payload);
        return result;
    }

    @Override
    public String toString() {
        return "GamePacket{type=0x" + Integer.toHexString(frameType & 0xFF)
                + ", module=" + moduleId
                + ", cmd=" + cmdId
                + ", seq=" + unsignedSeqId()
                + ", flags=0x" + Integer.toHexString(flags & 0xFF)
                + ", payloadBytes=" + payload.length + '}';
    }
}
