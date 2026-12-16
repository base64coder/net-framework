package com.dtc.gateway.protocol;

/**
 * 游戏二进制帧载荷压缩算法定义（映射 {@code flags} 的 {@code bits[0..1]}）。
 */
public enum CompressionType {

    NONE((byte) 0),
    LZ4((byte) 1),
    ZSTD((byte) 2);

    private final byte code;

    CompressionType(byte code) {
        this.code = code;
    }

    public byte getCode() {
        return code;
    }

    public byte applyToFlags(byte flags) {
        return (byte) ((flags & ~GamePacket.FLAG_COMPRESSION_MASK) | (code & GamePacket.FLAG_COMPRESSION_MASK));
    }

    public static CompressionType fromFlags(byte flags) {
        int raw = flags & GamePacket.FLAG_COMPRESSION_MASK;
        return switch (raw) {
            case 0 -> NONE;
            case 1 -> LZ4;
            case 2 -> ZSTD;
            default -> throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "Unsupported compression flag bits: " + raw);
        };
    }
}
