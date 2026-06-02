package com.smartcache;

import com.smartcache.builder.CacheBuilder;
import com.smartcache.core.Cache;
import com.smartcache.event.CacheEvent;
import com.smartcache.eviction.EvictionPolicyType;
import com.smartcache.stats.CacheStats;

import java.io.File;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class Main {

    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== Custom In-Memory Cache Library Demo ===\n");

        demoBasicCRUD();
        demoLRUEviction();
        demoLFUEviction();
        demoFIFOEviction();
        demoPerKeyTTL();
        demoTaggedEntries();
        demoEventBus();
        demoStats();
        demoAdaptiveEviction();
        demoSnapshotRestore();

        System.out.println("=== All demos completed successfully! ===");
    }

    static void demoBasicCRUD() {
        System.out.println("--- 1. Basic CRUD ---");
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(10)
                .build();

        cache.put("name", "Alice");
        cache.put("city", "Seattle");

        System.out.println("get(name): " + cache.get("name"));
        System.out.println("size: " + cache.size());
        System.out.println("containsKey(city): " + cache.containsKey("city"));

        cache.remove("city");
        System.out.println("After remove(city), size: " + cache.size());

        cache.clear();
        System.out.println("After clear(), size: " + cache.size());
        System.out.println();
    }

    static void demoLRUEviction() {
        System.out.println("--- 2. LRU Eviction ---");
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(3)
                .evictionPolicy(EvictionPolicyType.LRU)
                .build();

        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");
        cache.get("a"); // access "a" so it's not LRU

        cache.put("d", "4"); // should evict "b" (least recently used)
        System.out.println("After adding d, get(a): " + cache.get("a") + " (kept — recently accessed)");
        System.out.println("After adding d, get(b): " + cache.get("b") + " (evicted — LRU)");
        System.out.println("After adding d, get(c): " + cache.get("c"));
        System.out.println("After adding d, get(d): " + cache.get("d"));
        System.out.println();
    }

    static void demoLFUEviction() {
        System.out.println("--- 3. LFU Eviction ---");
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(3)
                .evictionPolicy(EvictionPolicyType.LFU)
                .build();

        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");
        cache.get("a"); // freq: a=2, b=1, c=1
        cache.get("a"); // freq: a=3, b=1, c=1
        cache.get("b"); // freq: a=3, b=2, c=1

        cache.put("d", "4"); // should evict "c" (least frequently used)
        System.out.println("After adding d, get(a): " + cache.get("a") + " (kept — most frequent)");
        System.out.println("After adding d, get(c): " + cache.get("c") + " (evicted — LFU)");
        System.out.println();
    }

    static void demoFIFOEviction() {
        System.out.println("--- 4. FIFO Eviction ---");
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(3)
                .evictionPolicy(EvictionPolicyType.FIFO)
                .build();

        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");
        cache.get("a"); // access doesn't matter for FIFO

        cache.put("d", "4"); // should evict "a" (first inserted)
        System.out.println("After adding d, get(a): " + cache.get("a") + " (evicted — oldest)");
        System.out.println("After adding d, get(b): " + cache.get("b") + " (kept)");
        System.out.println();
    }

    static void demoPerKeyTTL() throws InterruptedException {
        System.out.println("--- 5. Per-Key TTL ---");
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(10, TimeUnit.SECONDS) // global TTL = 10s
                .build();

        cache.put("short-lived", "gone-soon", 1, TimeUnit.SECONDS); // per-key TTL = 1s
        cache.put("long-lived", "stays");                             // uses global 10s

        System.out.println("Before sleep — short-lived: " + cache.get("short-lived"));
        System.out.println("Before sleep — long-lived: " + cache.get("long-lived"));

        Thread.sleep(1500);

        System.out.println("After 1.5s — short-lived: " + cache.get("short-lived") + " (expired)");
        System.out.println("After 1.5s — long-lived: " + cache.get("long-lived") + " (still alive)");
        System.out.println();
    }

    static void demoTaggedEntries() {
        System.out.println("--- 6. Tagged Entries & Group Invalidation ---");
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(10)
                .build();

        cache.put("user:1", "Alice", Set.of("premium", "region:us"));
        cache.put("user:2", "Bob", Set.of("free", "region:us"));
        cache.put("user:3", "Charlie", Set.of("premium", "region:eu"));

        System.out.println("getByTag(premium): " + cache.getByTag("premium"));
        System.out.println("getByTag(region:us): " + cache.getByTag("region:us"));

        cache.invalidateByTag("premium");
        System.out.println("After invalidateByTag(premium):");
        System.out.println("  get(user:1): " + cache.get("user:1") + " (invalidated)");
        System.out.println("  get(user:2): " + cache.get("user:2") + " (kept — free tag)");
        System.out.println("  get(user:3): " + cache.get("user:3") + " (invalidated)");
        System.out.println("  size: " + cache.size());
        System.out.println();
    }

    static void demoEventBus() {
        System.out.println("--- 7. Event Bus ---");
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(2)
                .build();

        cache.on(CacheEvent.PUT, (k, v) -> System.out.println("  [EVENT] PUT: " + k + " = " + v));
        cache.on(CacheEvent.HIT, (k, v) -> System.out.println("  [EVENT] HIT: " + k));
        cache.on(CacheEvent.MISS, (k, v) -> System.out.println("  [EVENT] MISS: " + k));
        cache.on(CacheEvent.EVICT, (k, v) -> System.out.println("  [EVENT] EVICT: " + k));

        cache.put("x", "10");
        cache.put("y", "20");
        cache.get("x");
        cache.get("missing");
        cache.put("z", "30"); // triggers eviction

        // small delay to let async events print
        try { Thread.sleep(200); } catch (InterruptedException ignored) {}
        System.out.println();
    }

    static void demoStats() {
        System.out.println("--- 8. Stats & Efficiency Score ---");
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(5)
                .build();

        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");
        cache.get("a"); // hit
        cache.get("a"); // hit
        cache.get("b"); // hit
        cache.get("missing1"); // miss
        cache.get("missing2"); // miss

        CacheStats stats = cache.getStats();
        System.out.println("Hit count: " + stats.getHitCount());
        System.out.println("Miss count: " + stats.getMissCount());
        System.out.println("Hit rate: " + String.format("%.2f", stats.getHitRate()));
        System.out.println("Put count: " + stats.getPutCount());
        System.out.println("Efficiency score: " + String.format("%.1f", stats.getEfficiencyScore()) + " / 100");
        System.out.println("Memory: " + stats.getEstimatedMemoryFormatted());
        System.out.println("Full stats: " + stats);
        System.out.println();
    }

    static void demoAdaptiveEviction() {
        System.out.println("--- 9. Adaptive Eviction ---");
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(5)
                .evictionPolicy(EvictionPolicyType.ADAPTIVE)
                .adaptiveWindowSize(10) // small window for demo
                .build();

        // simulate some workload
        for (int i = 0; i < 20; i++) {
            cache.put("key" + i, "val" + i);
        }
        // access some keys frequently (LFU-friendly pattern)
        for (int i = 0; i < 5; i++) {
            cache.get("key19");
            cache.get("key18");
        }

        System.out.println("Adaptive cache size: " + cache.size());
        System.out.println("get(key19): " + cache.get("key19") + " (frequently accessed)");
        System.out.println("Stats: " + cache.getStats());
        System.out.println();
    }

    static void demoSnapshotRestore() {
        System.out.println("--- 10. Snapshot & Restore ---");
        String snapshotPath = System.getProperty("java.io.tmpdir") + "/cache_demo_snapshot.json";

        // Create and populate cache
        Cache<String, String> cache1 = new CacheBuilder<String, String>()
                .maxSize(10)
                .build();

        cache1.put("config:db", "localhost:5432", Set.of("config"));
        cache1.put("config:redis", "localhost:6379", Set.of("config"));
        cache1.put("user:1", "Alice", Set.of("user"));

        System.out.println("Original cache size: " + cache1.size());
        cache1.snapshot(snapshotPath);
        System.out.println("Snapshot saved to: " + snapshotPath);

        // Create new cache and restore
        Cache<String, String> cache2 = new CacheBuilder<String, String>()
                .maxSize(10)
                .build();

        cache2.restore(snapshotPath);
        System.out.println("Restored cache size: " + cache2.size());
        System.out.println("Restored get(config:db): " + cache2.get("config:db"));
        System.out.println("Restored get(user:1): " + cache2.get("user:1"));
        System.out.println("Restored getByTag(config): " + cache2.getByTag("config"));

        // cleanup
        new File(snapshotPath).delete();
        System.out.println();
    }
}
