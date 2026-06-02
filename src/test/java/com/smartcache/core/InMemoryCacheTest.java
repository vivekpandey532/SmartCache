package com.smartcache.core;

import com.smartcache.builder.CacheBuilder;
import com.smartcache.event.CacheEvent;
import com.smartcache.eviction.EvictionPolicyType;
import com.smartcache.exception.CacheException;
import com.smartcache.stats.CacheStats;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryCacheTest {

    private Cache<String, String> cache;

    @BeforeEach
    void setUp() {
        cache = new CacheBuilder<String, String>()
                .maxSize(5)
                .build();
    }

    // --- Basic CRUD ---

    @Test
    void putAndGet() {
        cache.put("key", "value");
        assertEquals("value", cache.get("key"));
    }

    @Test
    void getReturnsNullForMissingKey() {
        assertNull(cache.get("missing"));
    }

    @Test
    void putUpdatesExistingKey() {
        cache.put("key", "v1");
        cache.put("key", "v2");
        assertEquals("v2", cache.get("key"));
        assertEquals(1, cache.size());
    }

    @Test
    void remove() {
        cache.put("key", "value");
        assertEquals("value", cache.remove("key"));
        assertNull(cache.get("key"));
        assertEquals(0, cache.size());
    }

    @Test
    void removeReturnsNullForMissingKey() {
        assertNull(cache.remove("missing"));
    }

    @Test
    void clear() {
        cache.put("a", "1");
        cache.put("b", "2");
        cache.clear();
        assertEquals(0, cache.size());
        assertNull(cache.get("a"));
    }

    @Test
    void size() {
        assertEquals(0, cache.size());
        cache.put("a", "1");
        assertEquals(1, cache.size());
        cache.put("b", "2");
        assertEquals(2, cache.size());
    }

    @Test
    void containsKey() {
        cache.put("key", "value");
        assertTrue(cache.containsKey("key"));
        assertFalse(cache.containsKey("missing"));
    }

    // --- Null Validation ---

    @Test
    void putNullKeyThrows() {
        assertThrows(CacheException.class, () -> cache.put(null, "value"));
    }

    @Test
    void putNullValueThrows() {
        assertThrows(CacheException.class, () -> cache.put("key", null));
    }

    @Test
    void getNullKeyThrows() {
        assertThrows(CacheException.class, () -> cache.get(null));
    }

    @Test
    void removeNullKeyThrows() {
        assertThrows(CacheException.class, () -> cache.remove(null));
    }

    @Test
    void containsKeyNullThrows() {
        assertThrows(CacheException.class, () -> cache.containsKey(null));
    }

    @Test
    void invalidateByTagNullThrows() {
        assertThrows(CacheException.class, () -> cache.invalidateByTag(null));
    }

    // --- LRU Eviction ---

    @Test
    void lruEviction() {
        Cache<String, String> lruCache = new CacheBuilder<String, String>()
                .maxSize(3)
                .evictionPolicy(EvictionPolicyType.LRU)
                .build();

        lruCache.put("a", "1");
        lruCache.put("b", "2");
        lruCache.put("c", "3");
        lruCache.get("a"); // access "a"
        lruCache.put("d", "4"); // evicts "b"

        assertNull(lruCache.get("b"));
        assertEquals("1", lruCache.get("a"));
    }

    // --- LFU Eviction ---

    @Test
    void lfuEviction() {
        Cache<String, String> lfuCache = new CacheBuilder<String, String>()
                .maxSize(3)
                .evictionPolicy(EvictionPolicyType.LFU)
                .build();

        lfuCache.put("a", "1");
        lfuCache.put("b", "2");
        lfuCache.put("c", "3");
        lfuCache.get("a");
        lfuCache.get("a");
        lfuCache.get("b");
        lfuCache.put("d", "4"); // evicts "c" (least frequent)

        assertNull(lfuCache.get("c"));
        assertEquals("1", lfuCache.get("a"));
    }

    // --- FIFO Eviction ---

    @Test
    void fifoEviction() {
        Cache<String, String> fifoCache = new CacheBuilder<String, String>()
                .maxSize(3)
                .evictionPolicy(EvictionPolicyType.FIFO)
                .build();

        fifoCache.put("a", "1");
        fifoCache.put("b", "2");
        fifoCache.put("c", "3");
        fifoCache.get("a"); // doesn't matter for FIFO
        fifoCache.put("d", "4"); // evicts "a" (first in)

        assertNull(fifoCache.get("a"));
        assertEquals("2", fifoCache.get("b"));
    }

    // --- Global TTL ---

    @Test
    void globalTtlExpiry() throws InterruptedException {
        Cache<String, String> ttlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(1, TimeUnit.SECONDS)
                .build();

        ttlCache.put("key", "value");
        assertEquals("value", ttlCache.get("key"));

        Thread.sleep(1500);
        assertNull(ttlCache.get("key"));
    }

    @Test
    void containsKeyReturnsFalseForExpired() throws InterruptedException {
        Cache<String, String> ttlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(1, TimeUnit.SECONDS)
                .build();

        ttlCache.put("key", "value");
        Thread.sleep(1500);
        assertFalse(ttlCache.containsKey("key"));
    }

    // --- Per-Key TTL ---

    @Test
    void perKeyTtlOverridesGlobal() throws InterruptedException {
        Cache<String, String> ttlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(10, TimeUnit.SECONDS)
                .build();

        ttlCache.put("short", "gone", 1, TimeUnit.SECONDS);
        ttlCache.put("long", "stays");

        Thread.sleep(1500);
        assertNull(ttlCache.get("short"));
        assertEquals("stays", ttlCache.get("long"));
    }

    @Test
    void perKeyTtlWithTags() throws InterruptedException {
        Cache<String, String> ttlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(10, TimeUnit.SECONDS)
                .build();

        ttlCache.put("key", "val", 1, TimeUnit.SECONDS, Set.of("tag1"));
        Thread.sleep(1500);
        assertNull(ttlCache.get("key"));
    }

    // --- Tagged Entries ---

    @Test
    void putWithTags() {
        cache.put("user:1", "Alice", Set.of("premium", "us"));
        assertEquals("Alice", cache.get("user:1"));
    }

    @Test
    void getByTag() {
        cache.put("u1", "Alice", Set.of("premium"));
        cache.put("u2", "Bob", Set.of("free"));
        cache.put("u3", "Charlie", Set.of("premium"));

        List<String> premiumUsers = cache.getByTag("premium");
        assertEquals(2, premiumUsers.size());
        assertTrue(premiumUsers.contains("Alice"));
        assertTrue(premiumUsers.contains("Charlie"));
    }

    @Test
    void getByTagReturnsEmptyForUnknownTag() {
        assertTrue(cache.getByTag("unknown").isEmpty());
    }

    @Test
    void invalidateByTag() {
        cache.put("u1", "Alice", Set.of("premium", "us"));
        cache.put("u2", "Bob", Set.of("free", "us"));
        cache.put("u3", "Charlie", Set.of("premium", "eu"));

        cache.invalidateByTag("premium");
        assertNull(cache.get("u1"));
        assertEquals("Bob", cache.get("u2"));
        assertNull(cache.get("u3"));
        assertEquals(1, cache.size());
    }

    @Test
    void invalidateByTagCleansOtherTags() {
        cache.put("u1", "Alice", Set.of("premium", "us"));
        cache.invalidateByTag("premium");
        // "u1" should also be removed from "us" tag
        assertTrue(cache.getByTag("us").isEmpty());
    }

    @Test
    void tagsSurviveValueUpdate() {
        cache.put("key", "v1", Set.of("tag1"));
        cache.put("key", "v2", Set.of("tag2")); // update with new tags
        List<String> tag2Values = cache.getByTag("tag2");
        assertEquals(1, tag2Values.size());
        assertEquals("v2", tag2Values.get(0));
    }

    // --- Events ---

    @Test
    void hitEventFires() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> hitKey = new AtomicReference<>();

        cache.on(CacheEvent.HIT, (k, v) -> { hitKey.set(k); latch.countDown(); });
        cache.put("key", "val");
        cache.get("key");

        assertTrue(latch.await(2, TimeUnit.SECONDS));
        assertEquals("key", hitKey.get());
    }

    @Test
    void missEventFires() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        cache.on(CacheEvent.MISS, (k, v) -> latch.countDown());
        cache.get("missing");
        assertTrue(latch.await(2, TimeUnit.SECONDS));
    }

    @Test
    void putEventFires() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        cache.on(CacheEvent.PUT, (k, v) -> latch.countDown());
        cache.put("key", "val");
        assertTrue(latch.await(2, TimeUnit.SECONDS));
    }

    @Test
    void removeEventFires() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        cache.on(CacheEvent.REMOVE, (k, v) -> latch.countDown());
        cache.put("key", "val");
        cache.remove("key");
        assertTrue(latch.await(2, TimeUnit.SECONDS));
    }

    @Test
    void evictEventFires() throws InterruptedException {
        Cache<String, String> smallCache = new CacheBuilder<String, String>()
                .maxSize(2)
                .build();

        CountDownLatch latch = new CountDownLatch(1);
        smallCache.on(CacheEvent.EVICT, (k, v) -> latch.countDown());

        smallCache.put("a", "1");
        smallCache.put("b", "2");
        smallCache.put("c", "3"); // triggers eviction

        assertTrue(latch.await(2, TimeUnit.SECONDS));
    }

    @Test
    void expireEventFires() throws InterruptedException {
        Cache<String, String> ttlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(10, TimeUnit.SECONDS)
                .build();

        CountDownLatch latch = new CountDownLatch(1);
        ttlCache.on(CacheEvent.EXPIRE, (k, v) -> latch.countDown());

        ttlCache.put("key", "val", 1, TimeUnit.SECONDS);
        Thread.sleep(1500);
        ttlCache.get("key"); // triggers lazy expiry

        assertTrue(latch.await(2, TimeUnit.SECONDS));
    }

    // --- Stats ---

    @Test
    void statsTrackHitsAndMisses() {
        cache.put("a", "1");
        cache.get("a"); // hit
        cache.get("a"); // hit
        cache.get("missing"); // miss

        CacheStats stats = cache.getStats();
        assertEquals(2, stats.getHitCount());
        assertEquals(1, stats.getMissCount());
    }

    @Test
    void statsTrackPuts() {
        cache.put("a", "1");
        cache.put("b", "2");
        assertEquals(2, cache.getStats().getPutCount());
    }

    @Test
    void statsTrackRemoves() {
        cache.put("a", "1");
        cache.remove("a");
        assertEquals(1, cache.getStats().getRemoveCount());
    }

    @Test
    void statsTrackEvictions() {
        Cache<String, String> smallCache = new CacheBuilder<String, String>()
                .maxSize(2)
                .build();
        smallCache.put("a", "1");
        smallCache.put("b", "2");
        smallCache.put("c", "3"); // eviction
        assertEquals(1, smallCache.getStats().getEvictionCount());
    }

    @Test
    void statsResetOnClear() {
        cache.put("a", "1");
        cache.get("a");
        cache.clear();
        CacheStats stats = cache.getStats();
        assertEquals(0, stats.getHitCount());
        assertEquals(0, stats.getPutCount());
    }

    @Test
    void statsEfficiencyScore() {
        cache.put("a", "1");
        cache.get("a");
        CacheStats stats = cache.getStats();
        assertTrue(stats.getEfficiencyScore() > 0);
    }

    // --- Snapshot & Restore ---

    @Test
    void snapshotAndRestore(@TempDir Path tempDir) {
        String path = tempDir.resolve("snapshot.json").toString();

        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");
        cache.snapshot(path);

        Cache<String, String> newCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .build();
        newCache.restore(path);

        assertEquals(3, newCache.size());
        assertEquals("1", newCache.get("a"));
        assertEquals("2", newCache.get("b"));
        assertEquals("3", newCache.get("c"));
    }

    @Test
    void restorePreservesTags(@TempDir Path tempDir) {
        String path = tempDir.resolve("snapshot.json").toString();

        cache.put("u1", "Alice", Set.of("premium"));
        cache.put("u2", "Bob", Set.of("free"));
        cache.snapshot(path);

        Cache<String, String> newCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .build();
        newCache.restore(path);

        List<String> premium = newCache.getByTag("premium");
        assertEquals(1, premium.size());
        assertEquals("Alice", premium.get(0));
    }

    @Test
    void restoreSkipsExpiredEntries(@TempDir Path tempDir) throws InterruptedException {
        String path = tempDir.resolve("snapshot.json").toString();

        Cache<String, String> ttlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(10, TimeUnit.SECONDS)
                .build();

        ttlCache.put("short", "gone", 1, TimeUnit.SECONDS);
        ttlCache.put("long", "stays");
        ttlCache.snapshot(path);

        Thread.sleep(1500);

        Cache<String, String> newCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(10, TimeUnit.SECONDS)
                .build();
        newCache.restore(path);

        assertNull(newCache.get("short"));
        assertEquals("stays", newCache.get("long"));
    }

    @Test
    void restoreDoesNotOverwriteExisting(@TempDir Path tempDir) {
        String path = tempDir.resolve("snapshot.json").toString();

        cache.put("key", "original");
        cache.snapshot(path);

        Cache<String, String> newCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .build();
        newCache.put("key", "existing");
        newCache.restore(path);

        assertEquals("existing", newCache.get("key")); // not overwritten
    }

    @Test
    void restoreRespectsMaxSize(@TempDir Path tempDir) {
        String path = tempDir.resolve("snapshot.json").toString();

        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");
        cache.snapshot(path);

        Cache<String, String> tinyCache = new CacheBuilder<String, String>()
                .maxSize(2)
                .build();
        tinyCache.restore(path);

        assertEquals(2, tinyCache.size());
    }

    @Test
    void restoreFileNotFoundThrows() {
        assertThrows(CacheException.class, () -> cache.restore("/nonexistent/path.json"));
    }

    @Test
    void snapshotToInvalidPathThrows() {
        assertThrows(CacheException.class, () -> cache.snapshot("/nonexistent/dir/file.json"));
    }

    // --- Shutdown ---

    @Test
    void shutdownDoesNotThrow() {
        Cache<String, String> ttlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(1, TimeUnit.SECONDS)
                .build();
        assertDoesNotThrow(() -> ((InMemoryCache<String, String>) ttlCache).shutdown());
    }

    @Test
    void shutdownWithoutTtlDoesNotThrow() {
        assertDoesNotThrow(() -> ((InMemoryCache<String, String>) cache).shutdown());
    }

    // --- Background TTL Cleanup ---

    @Test
    void backgroundCleanupRemovesExpiredEntries() throws InterruptedException {
        Cache<String, String> ttlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(1, TimeUnit.SECONDS)
                .build();

        ttlCache.put("a", "1");
        ttlCache.put("b", "2");
        assertEquals(2, ttlCache.size());

        // wait for TTL + cleanup interval
        Thread.sleep(2500);
        assertEquals(0, ttlCache.size());
    }

    @Test
    void backgroundCleanupFiresExpireEvent() throws InterruptedException {
        Cache<String, String> ttlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(1, TimeUnit.SECONDS)
                .build();

        CountDownLatch latch = new CountDownLatch(1);
        ttlCache.on(CacheEvent.EXPIRE, (k, v) -> latch.countDown());
        ttlCache.put("key", "val");

        assertTrue(latch.await(3, TimeUnit.SECONDS));
    }

    @Test
    void backgroundCleanupTracksExpireStats() throws InterruptedException {
        Cache<String, String> ttlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(1, TimeUnit.SECONDS)
                .build();

        ttlCache.put("a", "1");
        Thread.sleep(2500);
        assertTrue(ttlCache.getStats().getExpireCount() >= 1);
    }

    // --- Edge Cases ---

    @Test
    void putWithPerKeyTtlNoGlobalTtl() throws InterruptedException {
        Cache<String, String> noTtlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .build();

        noTtlCache.put("key", "val", 1, TimeUnit.SECONDS);
        assertEquals("val", noTtlCache.get("key"));
        Thread.sleep(1500);
        assertNull(noTtlCache.get("key"));
    }

    @Test
    void removeNonExistentDoesNotFireEvent() throws InterruptedException {
        AtomicInteger count = new AtomicInteger(0);
        cache.on(CacheEvent.REMOVE, (k, v) -> count.incrementAndGet());
        cache.remove("nonexistent");
        Thread.sleep(200);
        assertEquals(0, count.get());
    }

    @Test
    void removeNonExistentDoesNotTrackStats() {
        cache.remove("nonexistent");
        assertEquals(0, cache.getStats().getRemoveCount());
    }

    @Test
    void putWithTagsThenEvictionCleansTagIndex() {
        Cache<String, String> smallCache = new CacheBuilder<String, String>()
                .maxSize(2)
                .build();

        smallCache.put("a", "1", Set.of("tag1"));
        smallCache.put("b", "2", Set.of("tag1"));
        smallCache.put("c", "3", Set.of("tag2")); // evicts "a"

        List<String> tag1Values = smallCache.getByTag("tag1");
        // "a" was evicted, only "b" should remain under tag1
        assertEquals(1, tag1Values.size());
        assertEquals("2", tag1Values.get(0));
    }

    @Test
    void getByTagFiltersExpiredEntries() throws InterruptedException {
        Cache<String, String> ttlCache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(10, TimeUnit.SECONDS)
                .build();

        ttlCache.put("a", "1", 1, TimeUnit.SECONDS, Set.of("group"));
        ttlCache.put("b", "2", Set.of("group"));

        Thread.sleep(1500);
        List<String> values = ttlCache.getByTag("group");
        assertEquals(1, values.size());
        assertEquals("2", values.get(0));
    }

    @Test
    void putWithTagsAndPerKeyTtlOverload() {
        cache.put("key", "val", 60, TimeUnit.SECONDS, Set.of("t1", "t2"));
        assertEquals("val", cache.get("key"));
        assertTrue(cache.getByTag("t1").contains("val"));
        assertTrue(cache.getByTag("t2").contains("val"));
    }

    @Test
    void invalidateByTagOnEmptyCache() {
        assertDoesNotThrow(() -> cache.invalidateByTag("nonexistent"));
    }
}
