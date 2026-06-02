package com.smartcache.stats;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CacheStatsTest {

    @Test
    void hitAndMissRates() {
        CacheStats stats = new CacheStats(80, 20, 100, 5, 10, 2, 50, 10000, 500);
        assertEquals(0.8, stats.getHitRate(), 0.001);
        assertEquals(0.2, stats.getMissRate(), 0.001);
    }

    @Test
    void evictionRate() {
        CacheStats stats = new CacheStats(50, 50, 100, 0, 25, 0, 50, 10000, 500);
        assertEquals(0.25, stats.getEvictionRate(), 0.001);
    }

    @Test
    void zeroGetsProducesZeroRates() {
        CacheStats stats = new CacheStats(0, 0, 10, 0, 0, 0, 5, 1000, 0);
        assertEquals(0.0, stats.getHitRate());
        assertEquals(0.0, stats.getMissRate());
    }

    @Test
    void zeroPutsProducesZeroEvictionRate() {
        CacheStats stats = new CacheStats(10, 5, 0, 0, 0, 0, 5, 1000, 0);
        assertEquals(0.0, stats.getEvictionRate());
    }

    @Test
    void efficiencyScorePerfectCache() {
        // 100% hit rate, 0% eviction, fast latency
        CacheStats stats = new CacheStats(100, 0, 100, 0, 0, 0, 50, 10000, 500);
        // hitScore=50, evictionScore=30, latencyScore=20 → 100
        assertEquals(100.0, stats.getEfficiencyScore(), 0.1);
    }

    @Test
    void efficiencyScoreWorstCase() {
        // 0% hit rate, 100% eviction, slow latency (>11ms)
        CacheStats stats = new CacheStats(0, 100, 100, 0, 100, 0, 50, 10000, 12_000_000);
        // hitScore=0, evictionScore=0, latencyScore=0 → 0
        assertEquals(0.0, stats.getEfficiencyScore(), 0.1);
    }

    @Test
    void efficiencyScoreWithHighLatency() {
        CacheStats stats = new CacheStats(50, 50, 100, 0, 0, 0, 50, 10000, 6_000_000);
        // hitScore=25, evictionScore=30, latencyScore partially degraded
        assertTrue(stats.getEfficiencyScore() > 40 && stats.getEfficiencyScore() < 70);
    }

    @Test
    void rawCounters() {
        CacheStats stats = new CacheStats(10, 20, 30, 5, 3, 2, 25, 5000, 1000);
        assertEquals(10, stats.getHitCount());
        assertEquals(20, stats.getMissCount());
        assertEquals(30, stats.getPutCount());
        assertEquals(5, stats.getRemoveCount());
        assertEquals(3, stats.getEvictionCount());
        assertEquals(2, stats.getExpireCount());
        assertEquals(25, stats.getCurrentSize());
        assertEquals(5000, stats.getEstimatedMemoryBytes());
        assertEquals(1000, stats.getAvgGetLatencyNanos(), 0.1);
    }

    @Test
    void memoryFormattedBytes() {
        CacheStats stats = new CacheStats(0, 0, 0, 0, 0, 0, 0, 500, 0);
        assertEquals("500 B", stats.getEstimatedMemoryFormatted());
    }

    @Test
    void memoryFormattedKB() {
        CacheStats stats = new CacheStats(0, 0, 0, 0, 0, 0, 0, 2048, 0);
        assertEquals("2.0 KB", stats.getEstimatedMemoryFormatted());
    }

    @Test
    void memoryFormattedMB() {
        CacheStats stats = new CacheStats(0, 0, 0, 0, 0, 0, 0, 2 * 1024 * 1024, 0);
        assertEquals("2.0 MB", stats.getEstimatedMemoryFormatted());
    }

    @Test
    void toStringContainsAllFields() {
        CacheStats stats = new CacheStats(10, 5, 20, 3, 2, 1, 15, 3000, 800);
        String str = stats.toString();
        assertTrue(str.contains("hits=10"));
        assertTrue(str.contains("misses=5"));
        assertTrue(str.contains("puts=20"));
        assertTrue(str.contains("efficiencyScore"));
    }
}
