package com.smartcache.stats;

/**
 * Immutable snapshot of cache statistics at a point in time.
 *
 * <p>Contains raw counters (hits, misses, puts, evictions, expires, removes),
 * computed rates (hit rate, miss rate, eviction rate), a composite efficiency score,
 * estimated memory usage, and average get latency.</p>
 *
 * <p>The efficiency score is computed as:</p>
 * <pre>
 * Score = (hitRate × 50) + ((1 - evictionRate) × 30) + (latencyScore × 20)
 *
 * Where:
 *   hitRate       = hits / (hits + misses)
 *   evictionRate  = evictions / totalPuts
 *   latencyScore  = 1.0 if avgLatency &lt; 1ms, degrades linearly to 0 at 11ms
 * </pre>
 *
 * @see StatsCollector
 */
public class CacheStats {

    private final long hitCount;
    private final long missCount;
    private final long putCount;
    private final long removeCount;
    private final long evictionCount;
    private final long expireCount;
    private final int currentSize;
    private final double hitRate;
    private final double missRate;
    private final double evictionRate;
    private final double efficiencyScore;
    private final long estimatedMemoryBytes;
    private final double avgGetLatencyNanos;

    /**
     * Creates a stats snapshot and computes all derived metrics.
     *
     * @param hitCount             total cache hits
     * @param missCount            total cache misses
     * @param putCount             total put operations
     * @param removeCount          total explicit remove operations
     * @param evictionCount        total evictions triggered by capacity limits
     * @param expireCount          total entries expired by TTL
     * @param currentSize          current number of entries in the cache
     * @param estimatedMemoryBytes estimated memory usage in bytes
     * @param avgGetLatencyNanos   average get operation latency in nanoseconds
     */
    public CacheStats(long hitCount, long missCount, long putCount, long removeCount,
                      long evictionCount, long expireCount, int currentSize,
                      long estimatedMemoryBytes, double avgGetLatencyNanos) {
        this.hitCount = hitCount;
        this.missCount = missCount;
        this.putCount = putCount;
        this.removeCount = removeCount;
        this.evictionCount = evictionCount;
        this.expireCount = expireCount;
        this.currentSize = currentSize;
        this.estimatedMemoryBytes = estimatedMemoryBytes;
        this.avgGetLatencyNanos = avgGetLatencyNanos;

        long totalGets = hitCount + missCount;
        this.hitRate = (totalGets > 0) ? (double) hitCount / totalGets : 0.0;
        this.missRate = (totalGets > 0) ? (double) missCount / totalGets : 0.0;
        this.evictionRate = (putCount > 0) ? (double) evictionCount / putCount : 0.0;

        double hitScore = hitRate * 50;
        double evictionScore = (1.0 - Math.min(evictionRate, 1.0)) * 30;
        double latencyScore = (avgGetLatencyNanos < 1_000_000) ? 1.0
                : Math.max(0.0, 1.0 - (avgGetLatencyNanos - 1_000_000) / 10_000_000.0);
        this.efficiencyScore = hitScore + evictionScore + (latencyScore * 20);
    }

    /** Returns the total number of cache hits. */
    public long getHitCount() { return hitCount; }

    /** Returns the total number of cache misses. */
    public long getMissCount() { return missCount; }

    /** Returns the total number of put operations. */
    public long getPutCount() { return putCount; }

    /** Returns the total number of explicit remove operations. */
    public long getRemoveCount() { return removeCount; }

    /** Returns the total number of evictions triggered by capacity limits. */
    public long getEvictionCount() { return evictionCount; }

    /** Returns the total number of entries expired by TTL. */
    public long getExpireCount() { return expireCount; }

    /** Returns the current number of entries in the cache. */
    public int getCurrentSize() { return currentSize; }

    /** Returns the hit rate as a value between 0.0 and 1.0. */
    public double getHitRate() { return hitRate; }

    /** Returns the miss rate as a value between 0.0 and 1.0. */
    public double getMissRate() { return missRate; }

    /** Returns the eviction rate (evictions / puts) as a value between 0.0 and 1.0. */
    public double getEvictionRate() { return evictionRate; }

    /**
     * Returns the composite efficiency score (0 to 100).
     * Higher is better. A score above 70 generally indicates a well-tuned cache.
     */
    public double getEfficiencyScore() { return efficiencyScore; }

    /** Returns the estimated memory usage in bytes (heuristic: ~200 bytes per entry). */
    public long getEstimatedMemoryBytes() { return estimatedMemoryBytes; }

    /** Returns the average get operation latency in nanoseconds. */
    public double getAvgGetLatencyNanos() { return avgGetLatencyNanos; }

    /**
     * Returns the estimated memory usage in a human-readable format (B, KB, or MB).
     *
     * @return formatted memory string
     */
    public String getEstimatedMemoryFormatted() {
        if (estimatedMemoryBytes < 1024) return estimatedMemoryBytes + " B";
        if (estimatedMemoryBytes < 1024 * 1024) return String.format("%.1f KB", estimatedMemoryBytes / 1024.0);
        return String.format("%.1f MB", estimatedMemoryBytes / (1024.0 * 1024));
    }

    @Override
    public String toString() {
        return String.format(
            "CacheStats{size=%d, hits=%d, misses=%d, hitRate=%.2f, missRate=%.2f, " +
            "puts=%d, evictions=%d, expires=%d, evictionRate=%.2f, " +
            "efficiencyScore=%.1f/100, memory=%s, avgGetLatency=%.0fns}",
            currentSize, hitCount, missCount, hitRate, missRate,
            putCount, evictionCount, expireCount, evictionRate,
            efficiencyScore, getEstimatedMemoryFormatted(), avgGetLatencyNanos
        );
    }
}
