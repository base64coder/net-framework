package com.dtc.gateway.ratelimit;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 上行 {@code uint32 seqId} 严格单调递增防重放校验器（无锁 CAS）。
 */
public final class ReplaySeqValidator {

    private final AtomicLong lastAcceptedSeq;

    public ReplaySeqValidator() {
        this(0L);
    }

    public ReplaySeqValidator(long initialLastSeq) {
        if (initialLastSeq < 0L) {
            throw new IllegalArgumentException("initialLastSeq must be >= 0");
        }
        this.lastAcceptedSeq = new AtomicLong(initialLastSeq);
    }

    /**
     * 校验并推进上行 32 位无符号包序号（严格要求 {@code unsigned(seqId) > lastAcceptedSeq}）。
     */
    public boolean validateAndAdvance(int seqId) {
        long candidate = Integer.toUnsignedLong(seqId);
        while (true) {
            long prev = lastAcceptedSeq.get();
            if (candidate <= prev) {
                return false;
            }
            if (lastAcceptedSeq.compareAndSet(prev, candidate)) {
                return true;
            }
        }
    }

    public long getLastAcceptedSeq() {
        return lastAcceptedSeq.get();
    }

    public void reset(long lastSeq) {
        if (lastSeq < 0L) {
            throw new IllegalArgumentException("lastSeq must be >= 0");
        }
        lastAcceptedSeq.set(lastSeq);
    }
}
