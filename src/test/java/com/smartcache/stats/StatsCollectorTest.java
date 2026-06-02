package com.smartcache.stats;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StatsCollectorTest {

    private StatsCollector collector;

    @BeforeEach
    void setUp() {
        collector = new StatsCollector();
    }

    @Test
    void recordHitIncrementsCounter() {
        collector.recordHit();
        collector.recordHit();
        CacheStats stats = collector.snapshot(0);
        assertEquals(2, stats.getHitCount());
    }

    @Test
    void recordMissIncrementsCounter() {
        collector.recordMiss();
        CacheStats stats = collector.snapshot(0);
        assertEquals(1, stats.getMissCount());
    }

    @Test
    void recordPutIncrementsCounter() {
        collector.recordPut();
        collector.recordPut();
        collector.recordPut();
        CacheStats stats = collector.snapshot(0);
        assertEquals(3, stats.getPutCount());
    }

    @Test
    void recordRemoveIncrementsCounter() {
        collector.recordRemove();
        CacheStats stats = collector.snapshot(0);
        assertEquals(1, stats.getRemoveCount());
    }

    @Test
    void recordEvictionIncrementsCounter() {
        collector.recordEviction();
        collector.recordEviction();
        CacheStats stats = collector.snapshot(0);
        assertEquals(2, stats.getEvictionCount());
    }

    @Test
    void recordExpireIncrementsCounter() {
        collector.recordExpire();
        CacheStats stats = collector.snapshot(0);
        assertEquals(1, stats.getExpireCount());
    }

    @Test
    void recordGetLatencyComputesAverage() {
        collector.recordGetLatency(1000);
        collector.recordGetLatency(3000);
        CacheStats stats = collector.snapshot(0);
        assertEquals(2000.0, stats.getAvgGetLatencyNanos(), 0.1);
    }

    @Test
    void snapshotIncludesCurrentSize() {
        CacheStats stats = collector.snapshot(42);
        assertEquals(42, stats.getCurrentSize());
    }

    @Test
    void snapshotEstimatesMemory() {
        CacheStats stats = collector.snapshot(10);
        assertEquals(2000, stats.getEstimatedMemoryBytes()); // 10 * 200
    }

    @Test
    void resetClearsAllCounters() {
        collector.recordHit();
        collector.recordMiss();
        collector.recordPut();
        collector.recordRemove();
        collector.recordEviction();
        collector.recordExpire();
        collector.recordGetLatency(5000);

        collector.reset();
        CacheStats stats = collector.snapshot(0);

        assertEquals(0, stats.getHitCount());
        assertEquals(0, stats.getMissCount());
        assertEquals(0, stats.getPutCount());
        assertEquals(0, stats.getRemoveCount());
        assertEquals(0, stats.getEvictionCount());
        assertEquals(0, stats.getExpireCount());
        assertEquals(0.0, stats.getAvgGetLatencyNanos());
    }

    @Test
    void zeroGetLatencyWhenNoGets() {
        CacheStats stats = collector.snapshot(0);
        assertEquals(0.0, stats.getAvgGetLatencyNanos());
    }
}
