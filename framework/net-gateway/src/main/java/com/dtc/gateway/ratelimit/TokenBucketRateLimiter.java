package com.dtc.gateway.ratelimit;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

/**
 * 单连接无锁令牌桶限流器（基于 GCRA 理论到达时间 {@link AtomicLong} CAS 实现，热路径零对象分配、零锁竞争）。
 */
public final class TokenBucketRateLimiter {

    private final int capacity;
    private final double permitsPerSecond;
    private final long emissionIntervalNanos;
    private final long maxBurstOffsetNanos;
    private final LongSupplier nanoClock;
    private final long originNanos;
    private final AtomicLong tatOffsetNanos = new AtomicLong(0L);

    public TokenBucketRateLimiter(int capacity, double permitsPerSecond) {
        this(capacity, permitsPerSecond, System::nanoTime);
    }

    public TokenBucketRateLimiter(int capacity, double permitsPerSecond, LongSupplier nanoClock) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be > 0");
        }
        if (permitsPerSecond <= 0.0) {
            throw new IllegalArgumentException("permitsPerSecond must be > 0");
        }
        this.capacity = capacity;
        this.permitsPerSecond = permitsPerSecond;
        this.emissionIntervalNanos = Math.max(1L, Math.round(1_000_000_000.0 / permitsPerSecond));
        this.maxBurstOffsetNanos = Math.multiplyExact((long) capacity, this.emissionIntervalNanos);
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock");
        this.originNanos = nanoClock.getAsLong();
    }

    public boolean tryAcquire() {
        return tryAcquire(1);
    }

    public boolean tryAcquire(int permits) {
        if (permits <= 0) {
            throw new IllegalArgumentException("permits must be > 0");
        }
        long cost = Math.multiplyExact((long) permits, emissionIntervalNanos);
        if (cost > maxBurstOffsetNanos) {
            return false;
        }
        long nowOffset = Math.max(0L, nanoClock.getAsLong() - originNanos);
        while (true) {
            long prevTat = tatOffsetNanos.get();
            long base = Math.max(prevTat, nowOffset);
            long nextTat = base + cost;
            if (nextTat - nowOffset > maxBurstOffsetNanos) {
                return false;
            }
            if (tatOffsetNanos.compareAndSet(prevTat, nextTat)) {
                return true;
            }
        }
    }

    public int getCapacity() {
        return capacity;
    }

    public double getPermitsPerSecond() {
        return permitsPerSecond;
    }
}
