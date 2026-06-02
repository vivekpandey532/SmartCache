# SmartCache — Integration & Usage Guide

A step-by-step guide to integrate and use the SmartCache in-memory caching library in any Java application.

---

## Table of Contents

1. [Prerequisites](#prerequisites)
2. [Adding the Dependency](#adding-the-dependency)
3. [Quick Start](#quick-start)
4. [Creating a Cache Instance](#creating-a-cache-instance)
5. [Basic CRUD Operations](#basic-crud-operations)
6. [Time-To-Live (TTL)](#time-to-live-ttl)
7. [Eviction Policies](#eviction-policies)
8. [Tagged Entries & Group Invalidation](#tagged-entries--group-invalidation)
9. [Event Listeners](#event-listeners)
10. [Statistics & Monitoring](#statistics--monitoring)
11. [Snapshot & Restore (Persistence)](#snapshot--restore-persistence)
12. [Real-World Integration Examples](#real-world-integration-examples)
13. [Thread Safety](#thread-safety)
14. [Best Practices](#best-practices)

---

## Prerequisites

- **Java 21+**
- **Maven** (for dependency management)
- **Jackson Databind 2.18.3** (pulled transitively)

---

## Adding the Dependency

### Option 1: Install to Local Maven Repository

Build and install SmartCache into your local `.m2` repository:

```bash
cd /path/to/CustomCache
mvn clean install -DskipTests
```

Then add to your project's `pom.xml`:

```xml
<dependency>
    <groupId>com.smartcache</groupId>
    <artifactId>SmartCache</artifactId>
    <version>1.0-SNAPSHOT</version>
</dependency>
```

### Option 2: Direct JAR Reference

```bash
cd /path/to/CustomCache
mvn clean package -DskipTests
```

Copy `target/SmartCache-1.0-SNAPSHOT.jar` into your project's `lib/` folder and add:

```xml
<dependency>
    <groupId>com.smartcache</groupId>
    <artifactId>SmartCache</artifactId>
    <version>1.0-SNAPSHOT</version>
    <scope>system</scope>
    <systemPath>${project.basedir}/lib/SmartCache-1.0-SNAPSHOT.jar</systemPath>
</dependency>
```

> **Note:** You'll also need Jackson Databind as a runtime dependency for snapshot/restore:
> ```xml
> <dependency>
>     <groupId>com.fasterxml.jackson.core</groupId>
>     <artifactId>jackson-databind</artifactId>
>     <version>2.18.3</version>
> </dependency>
> ```

---

## Quick Start

Minimal example to get a cache running in under 10 lines:

```java
import com.smartcache.builder.CacheBuilder;
import com.smartcache.core.Cache;
import java.util.concurrent.TimeUnit;

public class QuickStart {
    public static void main(String[] args) {
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(100)
                .ttl(5, TimeUnit.MINUTES)
                .build();

        cache.put("greeting", "Hello, SmartCache!");
        System.out.println(cache.get("greeting")); // Hello, SmartCache!
    }
}
```

---

## Creating a Cache Instance

All cache instances are created through `CacheBuilder` using a fluent API:

```java
Cache<String, Object> cache = new CacheBuilder<String, Object>()
        .maxSize(500)                                    // max 500 entries (default: 256)
        .ttl(10, TimeUnit.MINUTES)                       // global TTL of 10 min (default: 0 = no expiry)
        .evictionPolicy(EvictionPolicyType.LRU)          // LRU eviction (default: LRU)
        .build();
```

### Builder Options

| Method | Default | Description |
|--------|---------|-------------|
| `maxSize(int)` | 256 | Maximum number of entries before eviction kicks in |
| `ttl(long, TimeUnit)` | 0 (no expiry) | Global time-to-live for all entries |
| `evictionPolicy(EvictionPolicyType)` | LRU | Eviction strategy: `LRU`, `LFU`, `FIFO`, `ADAPTIVE` |
| `adaptiveWindowSize(int)` | 1000 | Evaluation window for ADAPTIVE policy (ignored for others) |

---

## Basic CRUD Operations

```java
Cache<String, String> cache = new CacheBuilder<String, String>()
        .maxSize(100)
        .build();

// PUT
cache.put("user:1", "Alice");

// GET — returns null if not found or expired
String user = cache.get("user:1");  // "Alice"

// CONTAINS
boolean exists = cache.containsKey("user:1");  // true

// REMOVE — returns the removed value
String removed = cache.remove("user:1");  // "Alice"

// SIZE
int count = cache.size();  // 0

// CLEAR — removes all entries and resets stats
cache.clear();
```

---

## Time-To-Live (TTL)

### Global TTL

Set once at build time — applies to all entries by default:

```java
Cache<String, String> cache = new CacheBuilder<String, String>()
        .maxSize(100)
        .ttl(30, TimeUnit.SECONDS)  // all entries expire after 30s
        .build();

cache.put("session", "abc123");
// After 30 seconds, cache.get("session") returns null
```

### Per-Key TTL

Override the global TTL for specific entries:

```java
// This entry expires in 5 seconds, regardless of the global 30s TTL
cache.put("otp", "991234", 5, TimeUnit.SECONDS);

// This entry uses the global 30s TTL
cache.put("token", "xyz789");
```

### Combined: Per-Key TTL + Tags

```java
cache.put("promo:summer", "20% off", 1, TimeUnit.HOURS, Set.of("promo", "seasonal"));
```

---

## Eviction Policies

When the cache reaches `maxSize`, the eviction policy decides which entry to remove.

### LRU (Least Recently Used) — Default

Evicts the entry that hasn't been accessed for the longest time. Best for general-purpose caching.

```java
Cache<String, String> cache = new CacheBuilder<String, String>()
        .maxSize(3)
        .evictionPolicy(EvictionPolicyType.LRU)
        .build();

cache.put("a", "1");
cache.put("b", "2");
cache.put("c", "3");
cache.get("a");        // "a" is now most-recently-used
cache.put("d", "4");   // evicts "b" (least recently used)
```

### LFU (Least Frequently Used)

Evicts the entry with the fewest total accesses. Best when some keys are accessed much more than others.

```java
Cache<String, String> cache = new CacheBuilder<String, String>()
        .maxSize(3)
        .evictionPolicy(EvictionPolicyType.LFU)
        .build();

cache.put("a", "1");
cache.put("b", "2");
cache.put("c", "3");
cache.get("a");  // a=2, b=1, c=1
cache.get("a");  // a=3, b=1, c=1
cache.get("b");  // a=3, b=2, c=1
cache.put("d", "4");  // evicts "c" (frequency = 1, lowest)
```

### FIFO (First In, First Out)

Evicts the oldest inserted entry regardless of access pattern. Best for time-ordered data.

```java
Cache<String, String> cache = new CacheBuilder<String, String>()
        .maxSize(3)
        .evictionPolicy(EvictionPolicyType.FIFO)
        .build();

cache.put("a", "1");  // inserted first
cache.put("b", "2");
cache.put("c", "3");
cache.put("d", "4");  // evicts "a" (oldest)
```

### ADAPTIVE (Auto-switching LRU ↔ LFU)

Monitors hit rates of shadow LRU and LFU policies and automatically switches to whichever performs better. Best when access patterns change over time.

```java
Cache<String, String> cache = new CacheBuilder<String, String>()
        .maxSize(1000)
        .evictionPolicy(EvictionPolicyType.ADAPTIVE)
        .adaptiveWindowSize(500)  // re-evaluate every 500 operations
        .build();
```

---

## Tagged Entries & Group Invalidation

Tags let you group related entries and invalidate them all at once.

### Adding Tags

```java
cache.put("product:101", "Laptop",  Set.of("electronics", "sale"));
cache.put("product:102", "Phone",   Set.of("electronics", "sale"));
cache.put("product:103", "T-Shirt", Set.of("clothing"));
```

### Querying by Tag

```java
List<String> electronics = cache.getByTag("electronics");
// ["Laptop", "Phone"]
```

### Group Invalidation

```java
cache.invalidateByTag("sale");
// Both product:101 and product:102 are removed
// product:103 is unaffected
```

### Use Case: Cache Invalidation on Data Update

```java
// When product catalog is updated, invalidate all cached products
public void onCatalogUpdate() {
    cache.invalidateByTag("product-catalog");
}
```

---

## Event Listeners

Subscribe to cache lifecycle events asynchronously. Listeners run on a separate thread pool and never block cache operations.

### Available Events

| Event | Fired When |
|-------|------------|
| `PUT` | Entry is stored or updated |
| `GET` | Every get() call |
| `HIT` | get() finds a non-expired entry |
| `MISS` | get() doesn't find the key or entry is expired |
| `EVICT` | Entry is removed by eviction policy |
| `EXPIRE` | Entry is removed by TTL cleanup |
| `REMOVE` | Entry is explicitly removed via remove() |

### Registering Listeners

```java
// Logging
cache.on(CacheEvent.EVICT, (key, value) ->
    logger.warn("Evicted: key={}, value={}", key, value));

// Metrics
cache.on(CacheEvent.HIT, (key, value) ->
    metricsCollector.incrementCounter("cache.hits"));

cache.on(CacheEvent.MISS, (key, value) ->
    metricsCollector.incrementCounter("cache.misses"));

// Alerting on high eviction
cache.on(CacheEvent.EVICT, (key, value) ->
    alertService.checkEvictionThreshold());
```

---

## Statistics & Monitoring

Get a real-time snapshot of cache performance:

```java
CacheStats stats = cache.getStats();

stats.getHitCount();            // total hits
stats.getMissCount();           // total misses
stats.getHitRate();             // 0.0 to 1.0
stats.getMissRate();            // 0.0 to 1.0
stats.getPutCount();            // total puts
stats.getEvictionCount();       // total evictions
stats.getExpireCount();         // total TTL expirations
stats.getRemoveCount();         // total explicit removes
stats.getCurrentSize();         // current entry count
stats.getEvictionRate();        // evictions / puts
stats.getEfficiencyScore();     // 0 to 100 composite score
stats.getEstimatedMemoryBytes();       // memory in bytes
stats.getEstimatedMemoryFormatted();   // "1.2 KB", "3.4 MB"
stats.getAvgGetLatencyNanos();         // avg get latency in ns
```

### Efficiency Score Breakdown

The score (0–100) is computed as:

| Component | Weight | Metric |
|-----------|--------|--------|
| Hit Rate | 50% | `hitRate × 50` |
| Eviction Rate | 30% | `(1 - evictionRate) × 30` |
| Latency | 20% | Full score if avg < 1ms, degrades to 0 at 11ms |

> A score above **70** generally indicates a well-tuned cache.

### Example: Periodic Health Check

```java
ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
scheduler.scheduleAtFixedRate(() -> {
    CacheStats stats = cache.getStats();
    logger.info("Cache health: {}", stats);
    if (stats.getEfficiencyScore() < 50) {
        logger.warn("Cache efficiency is low! Consider tuning maxSize or eviction policy.");
    }
}, 0, 1, TimeUnit.MINUTES);
```

---

## Snapshot & Restore (Persistence)

Save cache state to a JSON file and restore it later (e.g., across application restarts).

### Save Snapshot

```java
cache.snapshot("/tmp/cache-backup.json");
```

- Expired entries are **excluded** from the snapshot.
- The file is written in JSON format using Jackson.

### Restore from Snapshot

```java
Cache<String, String> newCache = new CacheBuilder<String, String>()
        .maxSize(1000)
        .build();

newCache.restore("/tmp/cache-backup.json");
```

- Entries that have expired since the snapshot was taken are **skipped**.
- Existing entries in the cache are **not overwritten**.
- Tags are preserved and restored.

### Use Case: Warm Restart

```java
public class AppLifecycle {

    private static final String SNAPSHOT_PATH = "/var/data/cache-snapshot.json";
    private Cache<String, Object> cache;

    public void onStartup() {
        cache = new CacheBuilder<String, Object>()
                .maxSize(10_000)
                .ttl(1, TimeUnit.HOURS)
                .evictionPolicy(EvictionPolicyType.LFU)
                .build();

        // Restore previous state if available
        File snapshot = new File(SNAPSHOT_PATH);
        if (snapshot.exists()) {
            cache.restore(SNAPSHOT_PATH);
            logger.info("Cache restored with {} entries", cache.size());
        }
    }

    public void onShutdown() {
        cache.snapshot(SNAPSHOT_PATH);
        logger.info("Cache snapshot saved with {} entries", cache.size());
    }
}
```

---

## Real-World Integration Examples

### 1. Spring Boot — Service Layer Caching

```java
import com.smartcache.builder.CacheBuilder;
import com.smartcache.core.Cache;
import com.smartcache.eviction.EvictionPolicyType;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;
import java.util.concurrent.TimeUnit;

@Service
public class UserService {

    private Cache<String, User> userCache;
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @PostConstruct
    void initCache() {
        userCache = new CacheBuilder<String, User>()
                .maxSize(5000)
                .ttl(15, TimeUnit.MINUTES)
                .evictionPolicy(EvictionPolicyType.LFU)
                .build();
    }

    public User getUserById(String userId) {
        User cached = userCache.get(userId);
        if (cached != null) return cached;

        User user = userRepository.findById(userId).orElse(null);
        if (user != null) {
            userCache.put(userId, user);
        }
        return user;
    }

    public void updateUser(String userId, User user) {
        userRepository.save(user);
        userCache.put(userId, user);  // update cache
    }

    public void deleteUser(String userId) {
        userRepository.deleteById(userId);
        userCache.remove(userId);
    }
}
```

### 2. Spring Boot — Cache as a Bean

```java
import com.smartcache.builder.CacheBuilder;
import com.smartcache.core.Cache;
import com.smartcache.event.CacheEvent;
import com.smartcache.eviction.EvictionPolicyType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.util.concurrent.TimeUnit;

@Configuration
public class CacheConfig {

    @Bean
    public Cache<String, Object> applicationCache() {
        Cache<String, Object> cache = new CacheBuilder<String, Object>()
                .maxSize(10_000)
                .ttl(30, TimeUnit.MINUTES)
                .evictionPolicy(EvictionPolicyType.ADAPTIVE)
                .adaptiveWindowSize(2000)
                .build();

        // Wire up monitoring
        cache.on(CacheEvent.EVICT, (k, v) ->
            log.debug("Cache eviction: {}", k));

        return cache;
    }
}
```

Then inject anywhere:

```java
@Service
public class ProductService {

    private final Cache<String, Object> cache;

    public ProductService(Cache<String, Object> cache) {
        this.cache = cache;
    }

    public Product getProduct(String id) {
        Product cached = (Product) cache.get("product:" + id);
        if (cached != null) return cached;

        Product product = productRepo.findById(id).orElse(null);
        if (product != null) {
            cache.put("product:" + id, product, Set.of("product", "catalog"));
        }
        return product;
    }

    public void refreshCatalog() {
        cache.invalidateByTag("catalog");
    }
}
```

### 3. REST API Rate Limiting

```java
public class RateLimiter {

    private final Cache<String, Integer> requestCounts;

    public RateLimiter(int maxRequestsPerMinute) {
        this.requestCounts = new CacheBuilder<String, Integer>()
                .maxSize(100_000)
                .ttl(1, TimeUnit.MINUTES)
                .evictionPolicy(EvictionPolicyType.LRU)
                .build();
    }

    public boolean isAllowed(String clientIp, int maxRequests) {
        Integer count = requestCounts.get(clientIp);
        if (count == null) {
            requestCounts.put(clientIp, 1);
            return true;
        }
        if (count >= maxRequests) return false;
        requestCounts.put(clientIp, count + 1);
        return true;
    }
}
```

### 4. Database Query Result Caching

```java
public class QueryCache {

    private final Cache<String, List<Map<String, Object>>> cache;

    public QueryCache() {
        this.cache = new CacheBuilder<String, List<Map<String, Object>>>()
                .maxSize(500)
                .ttl(5, TimeUnit.MINUTES)
                .evictionPolicy(EvictionPolicyType.LFU)
                .build();
    }

    public List<Map<String, Object>> executeQuery(String sql, Supplier<List<Map<String, Object>>> queryExecutor) {
        String cacheKey = Integer.toHexString(sql.hashCode());
        List<Map<String, Object>> cached = cache.get(cacheKey);
        if (cached != null) return cached;

        List<Map<String, Object>> result = queryExecutor.get();
        cache.put(cacheKey, result, Set.of("db-query"));
        return result;
    }

    public void invalidateAllQueries() {
        cache.invalidateByTag("db-query");
    }
}
```

---

## Thread Safety

SmartCache is fully thread-safe:

- The internal store uses `ConcurrentHashMap`.
- Eviction policy access is guarded by `ReentrantReadWriteLock`.
- Stats counters use `LongAdder` (lock-free atomic).
- Event listeners are dispatched asynchronously on a separate `ExecutorService`.
- TTL cleanup runs on a background daemon `ScheduledExecutorService`.

You can safely share a single cache instance across multiple threads without external synchronization.

---

## Best Practices

1. **Right-size `maxSize`** — Too small causes excessive evictions; too large wastes memory. Monitor `evictionRate` via stats.

2. **Choose the right eviction policy:**
   - `LRU` — General purpose, good default.
   - `LFU` — When some keys are "hot" and accessed far more than others.
   - `FIFO` — When insertion order matters (e.g., time-series data).
   - `ADAPTIVE` — When access patterns change over time and you don't want to manually tune.

3. **Set appropriate TTL** — Use global TTL for a baseline, per-key TTL for entries with different freshness requirements (e.g., OTPs vs. user profiles).

4. **Use tags for bulk invalidation** — Instead of tracking individual keys, tag related entries and call `invalidateByTag()` when the underlying data changes.

5. **Monitor with stats** — Periodically check `getStats()` and alert if `efficiencyScore` drops below 50.

6. **Use snapshot/restore for warm restarts** — Save state on shutdown, restore on startup to avoid cold-cache performance hits.

7. **Keep event listeners lightweight** — They run asynchronously but share a thread pool. Avoid blocking I/O in listeners.

8. **Use typed caches** — Create separate cache instances for different data types rather than one `Cache<String, Object>` for everything.
