package com.dtc.gateway.reconnect;

import com.dtc.gateway.protocol.GamePacket;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 60s 闪断重连环形下行滑窗缓存（按单调递增下行序号缓存最近 N 条下行报文，支持 {@code seq > lastReceivedSeq} 按序补发）。
 */
public final class OutboundReplayRingBuffer {

    public record BufferedPacket(long sequence, GamePacket packet, long recordedAtMillis) {
    }

    private final int capacity;
    private final BufferedPacket[] ring;
    private int writeCursor = 0;
    private int count = 0;
    private final AtomicLong seqGenerator = new AtomicLong(0L);

    public OutboundReplayRingBuffer(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be > 0");
        }
        this.capacity = capacity;
        this.ring = new BufferedPacket[capacity];
    }

    public long nextSequence() {
        return seqGenerator.incrementAndGet();
    }

    public long currentSequence() {
        return seqGenerator.get();
    }

    /**
     * 为下行 Push 帧分配会话级严格单调递增序号并写入环形滑窗：
     * <ul>
     *   <li>若传入帧序号 {@code > currentSequence}，推进会话序号生成器并原样缓存；</li>
     *   <li>若传入帧未编号（{@code seqId == 0}）或为落后于当前会话序号的房间局部序号（{@code <= currentSequence}），
     *       自动分配下一个会话单调序号并重写包头 {@code seqId}，确保客户端 {@code lastReceivedSeq} 与滑窗补发 100% 对齐。</li>
     * </ul>
     */
    public synchronized GamePacket assignAndRecord(GamePacket packet, long nowMillis) {
        Objects.requireNonNull(packet, "packet");
        long unsigned = packet.unsignedSeqId();
        long current = seqGenerator.get();
        final long effectiveSeq;
        final GamePacket packetToStore;
        if (unsigned > current) {
            seqGenerator.set(unsigned);
            effectiveSeq = unsigned;
            packetToStore = packet;
        } else {
            effectiveSeq = seqGenerator.incrementAndGet();
            packetToStore = new GamePacket(
                    packet.frameType(),
                    packet.moduleId(),
                    packet.cmdId(),
                    (int) effectiveSeq,
                    packet.flags(),
                    packet.payload());
        }
        ring[writeCursor] = new BufferedPacket(effectiveSeq, packetToStore, nowMillis);
        writeCursor = (writeCursor + 1) % capacity;
        if (count < capacity) {
            count++;
        }
        return packetToStore;
    }

    /**
     * 按序收集所有 {@code sequence > lastReceivedSeq} 且未超过 {@code maxAgeMillis} 的漏包。
     */
    public synchronized List<GamePacket> collectMissedAfter(long lastReceivedSeq, long nowMillis, long maxAgeMillis) {
        if (count == 0) {
            return Collections.emptyList();
        }
        List<GamePacket> result = new ArrayList<>(count);
        int oldestIdx = (writeCursor - count + capacity) % capacity;
        for (int i = 0; i < count; i++) {
            int idx = (oldestIdx + i) % capacity;
            BufferedPacket slot = ring[idx];
            if (slot == null) {
                continue;
            }
            if (maxAgeMillis > 0 && (nowMillis - slot.recordedAtMillis()) > maxAgeMillis) {
                continue;
            }
            if (slot.sequence() > lastReceivedSeq) {
                result.add(slot.packet());
            }
        }
        return result;
    }

    public synchronized int size() {
        return count;
    }

    public int capacity() {
        return capacity;
    }

    public synchronized void clear() {
        for (int i = 0; i < capacity; i++) {
            ring[i] = null;
        }
        writeCursor = 0;
        count = 0;
    }
}
