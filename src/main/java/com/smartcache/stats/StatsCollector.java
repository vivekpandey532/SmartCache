package com.smartcache.stats;

import java.util.concurrent.atomic.LongAdder;

/**
 * Thread-safe statistics collector for cache operations.
 *
 * <p>Uses {@link LongAdder} for all counters to minimize contention under high-throughput
 * concurrent access. Provides a {@link #snapshot(int)} method to produce an immutable
 * {@link CacheStats} at any point in time.</p>
 *
 * @see CacheStats
 */
public class StatsCollector {

    /** Estimated memory overhead per cache entry in bytes (heuristic). */
    private static final long ESTIMATED_ENTRY_OVERHEAD_BYTES = 200;

    private final LongAdder hitCount = new LongAdder();
    private final LongAdder missCount = new LongAdder();
    private final LongAdder putCount = new LongAdder();
    private final LongAdder removeCount = new LongAdder();
    private final LongAdder evictionCount = new LongAdder();
    private final LongAdder expireCount = new LongAdder();
    private final LongAdder totalGetLatencyNanos = new LongAdder();
    private final LongAdder getCount = new LongAdder();

    /** Records a cache hit. */
    public void recordHit() { hitCount.increment(); }

    /** Records a cache miss. */
    public void recordMiss() { missCount.increment(); }

    /** Records a put operation. */
    public void recordPut() { putCount.increment(); }

    /** Records an explicit remove operation. */
    public void recordRemove() { removeCount.increment(); }

    /** Records an eviction triggered by capacity limits. */
    public void recordEviction() { evictionCount.increment(); }

    /** Records a TTL expiration. */
    public void recordExpire() { expireCount.increment(); }

    /**
     * Records the latency of a get operation.
     *
     * @param nanos the latency in nanoseconds
     */
    public void recordGetLatency(long nanos) {
        totalGetLatencyNanos.add(nanos);
        getCount.increment();
    }

    /**
     * Creates an immutable snapshot of the current statistics.
     * Computes average get latency and estimated memory usage.
     *
     * @param currentSize the current number of entries in the cache
     * @return an immutable {@link CacheStats} snapshot
     */
    public CacheStats snapshot(int currentSize) {
        long gets = getCount.sum();
        double avgLatency = (gets > 0) ? (double) totalGetLatencyNanos.sum() / gets : 0.0;
        long memoryEstimate = currentSize * ESTIMATED_ENTRY_OVERHEAD_BYTES;

        return new CacheStats(
                hitCount.sum(), missCount.sum(), putCount.sum(), removeCount.sum(),
                evictionCount.sum(), expireCount.sum(), currentSize,
                memoryEstimate, avgLatency
        );
    }

    /**
     * Resets all counters to zero. Called when the cache is cleared.
     */
    public void reset() {
        hitCount.reset();
        missCount.reset();
        putCount.reset();
        removeCount.reset();
        evictionCount.reset();
        expireCount.reset();
        totalGetLatencyNanos.reset();
        getCount.reset();
    }
}
