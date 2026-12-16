package com.dtc.gateway.protocol;

import com.github.luben.zstd.Zstd;
import com.github.luben.zstd.ZstdInputStream;
import jakarta.inject.Singleton;
import net.jpountz.lz4.LZ4Compressor;
import net.jpountz.lz4.LZ4Exception;
import net.jpountz.lz4.LZ4Factory;
import net.jpountz.lz4.LZ4FastDecompressor;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * 游戏帧载荷压缩器（支持 LZ4、Zstd 及 1MB 默认上限的 Zip Bomb 防护）。
 * <ul>
 *   <li>LZ4 格式：{@code [4B 大端原始长度][LZ4 压缩块]}，解压前强制校验原始长度 {@code <= maxUncompressedSize}；</li>
 *   <li>Zstd 格式：优先校验帧头声明大小 {@code <= maxUncompressedSize}，未知长度流式帧按块上限截断防护。</li>
 * </ul>
 */
@Singleton
public class PayloadCompressor {

    public static final int DEFAULT_MAX_UNCOMPRESSED_SIZE = 1024 * 1024; // 1MB
    public static final int DEFAULT_ZSTD_LEVEL = 3;

    private final int maxUncompressedSize;
    private final int zstdLevel;
    private final LZ4Compressor lz4Compressor;
    private final LZ4FastDecompressor lz4Decompressor;

    public PayloadCompressor() {
        this(DEFAULT_MAX_UNCOMPRESSED_SIZE, DEFAULT_ZSTD_LEVEL);
    }

    public PayloadCompressor(int maxUncompressedSize) {
        this(maxUncompressedSize, DEFAULT_ZSTD_LEVEL);
    }

    public PayloadCompressor(int maxUncompressedSize, int zstdLevel) {
        if (maxUncompressedSize <= 0) {
            throw new IllegalArgumentException("maxUncompressedSize must be positive");
        }
        this.maxUncompressedSize = maxUncompressedSize;
        this.zstdLevel = zstdLevel;
        LZ4Factory factory = LZ4Factory.fastestInstance();
        this.lz4Compressor = factory.fastCompressor();
        this.lz4Decompressor = factory.fastDecompressor();
    }

    public int getMaxUncompressedSize() {
        return maxUncompressedSize;
    }

    public byte[] compress(byte[] raw, CompressionType type) {
        byte[] safeRaw = (raw == null) ? GamePacket.EMPTY_PAYLOAD : raw;
        if (type == null || type == CompressionType.NONE) {
            if (safeRaw.length > maxUncompressedSize) {
                throw new GatewayProtocolException(
                        GatewayProtocolException.ERR_ZIP_BOMB,
                        "Payload size exceeds maxUncompressedSize: " + safeRaw.length + " > " + maxUncompressedSize);
            }
            return safeRaw;
        }
        if (safeRaw.length > maxUncompressedSize) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_ZIP_BOMB,
                    "Input size exceeds maxUncompressedSize before compression: "
                            + safeRaw.length + " > " + maxUncompressedSize);
        }
        return switch (type) {
            case LZ4 -> compressLz4(safeRaw);
            case ZSTD -> compressZstd(safeRaw);
            case NONE -> safeRaw;
        };
    }

    public byte[] decompress(byte[] compressed, CompressionType type) {
        byte[] safeInput = (compressed == null) ? GamePacket.EMPTY_PAYLOAD : compressed;
        if (type == null || type == CompressionType.NONE) {
            if (safeInput.length > maxUncompressedSize) {
                throw new GatewayProtocolException(
                        GatewayProtocolException.ERR_ZIP_BOMB,
                        "Uncompressed payload exceeds limit: " + safeInput.length + " > " + maxUncompressedSize);
            }
            return safeInput;
        }
        return switch (type) {
            case LZ4 -> decompressLz4(safeInput);
            case ZSTD -> decompressZstd(safeInput);
            case NONE -> safeInput;
        };
    }

    private byte[] compressLz4(byte[] raw) {
        int rawLen = raw.length;
        int maxCompressedLen = lz4Compressor.maxCompressedLength(rawLen);
        byte[] buffer = new byte[4 + maxCompressedLen];
        ByteBuffer.wrap(buffer, 0, 4).putInt(rawLen);
        int compressedLen = lz4Compressor.compress(raw, 0, rawLen, buffer, 4, maxCompressedLen);
        return Arrays.copyOf(buffer, 4 + compressedLen);
    }

    private byte[] decompressLz4(byte[] compressed) {
        if (compressed.length < 4) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "LZ4 payload truncated: missing 4-byte uncompressed length header");
        }
        int uncompressedLen = ByteBuffer.wrap(compressed, 0, 4).getInt();
        if (uncompressedLen < 0 || uncompressedLen > maxUncompressedSize) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_ZIP_BOMB,
                    "LZ4 uncompressed length rejected (zip bomb protection): "
                            + uncompressedLen + " (limit=" + maxUncompressedSize + ")");
        }
        if (uncompressedLen == 0) {
            if (compressed.length > 5) {
                throw new GatewayProtocolException(
                        GatewayProtocolException.ERR_MALFORMED_PACKET,
                        "LZ4 zero-length header with unexpected trailing bytes: " + (compressed.length - 4));
            }
            return GamePacket.EMPTY_PAYLOAD;
        }
        try {
            byte[] target = new byte[uncompressedLen];
            int consumed = lz4Decompressor.decompress(compressed, 4, target, 0, uncompressedLen);
            if (4 + consumed != compressed.length) {
                throw new GatewayProtocolException(
                        GatewayProtocolException.ERR_MALFORMED_PACKET,
                        "LZ4 compressed stream length mismatch: expected "
                                + (compressed.length - 4) + ", consumed " + consumed);
            }
            return target;
        } catch (LZ4Exception e) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "Failed to decompress LZ4 payload", e);
        }
    }

    private byte[] compressZstd(byte[] raw) {
        try {
            return Zstd.compress(raw, zstdLevel);
        } catch (RuntimeException e) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "Failed to compress Zstd payload", e);
        }
    }

    private byte[] decompressZstd(byte[] compressed) {
        if (compressed.length == 0) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "Empty Zstd compressed payload");
        }
        long declaredSize = Zstd.getFrameContentSize(compressed);
        if (declaredSize == -2L) { // CONTENTSIZE_ERROR
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "Corrupted Zstd frame header");
        }
        if (declaredSize > maxUncompressedSize) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_ZIP_BOMB,
                    "Zstd declared uncompressed length exceeds limit (zip bomb protection): "
                            + declaredSize + " > " + maxUncompressedSize);
        }
        // 流式安全解压：即使帧头未声明大小（-1）或拼接多帧，也绝不会分配超过 maxUncompressedSize 的内存
        try (ZstdInputStream zis = new ZstdInputStream(new ByteArrayInputStream(compressed))) {
            int initialCap = (declaredSize >= 0 && declaredSize <= 65536)
                    ? Math.max(32, (int) declaredSize)
                    : Math.min(4096, maxUncompressedSize);
            ByteArrayOutputStream out = new ByteArrayOutputStream(initialCap);
            byte[] chunk = new byte[Math.min(8192, maxUncompressedSize)];
            int total = 0;
            int read;
            while ((read = zis.read(chunk)) != -1) {
                total += read;
                if (total > maxUncompressedSize) {
                    throw new GatewayProtocolException(
                            GatewayProtocolException.ERR_ZIP_BOMB,
                            "Zstd decompressed stream exceeded maxUncompressedSize: " + maxUncompressedSize);
                }
                out.write(chunk, 0, read);
            }
            return total == 0 ? GamePacket.EMPTY_PAYLOAD : out.toByteArray();
        } catch (GatewayProtocolException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new GatewayProtocolException(
                    GatewayProtocolException.ERR_MALFORMED_PACKET,
                    "Failed to decompress Zstd payload", e);
        }
    }
}
