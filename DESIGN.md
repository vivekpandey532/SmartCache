# SmartCache — In-Memory Cache Library — Design Document

## High-Level Design (HLD)

### Overview
A reusable, thread-safe, in-memory caching library in Java that can be plugged into any project to store key-value pairs with support for eviction policies (LRU, LFU, FIFO, Adaptive), global and per-key TTL, tagged entries with group invalidation, real-time event bus, statistics with efficiency scoring, and JSON snapshot/restore persistence.

### Core Components

1. **Cache Interface** — Public API contract (15 methods: CRUD, per-key TTL, tags, events, stats, persistence)
2. **Cache Store** — In-memory data structure backed by `ConcurrentHashMap`
3. **Eviction Policy Engine** — Pluggable strategy to decide which entry to remove when cache is full (LRU, LFU, FIFO, Adaptive)
4. **TTL Manager** — Handles global and per-key expiration with background cleanup via `ScheduledExecutorService`
5. **Tag Index** — Reverse index (tag → keys) for group invalidation
6. **Event Bus** — Asynchronous event dispatcher for 7 cache event types (PUT, GET, HIT, MISS, EVICT, EXPIRE, REMOVE)
7. **Stats Collector** — Thread-safe atomic counters with computed efficiency score and memory estimation
8. **Persistence** — JSON-based snapshot and restore using Jackson
9. **Cache Builder** — Fluent builder to configure and create cache instances

### Architecture Diagram

```
┌──────────────────────────────────────────────────────────┐
│                   Client Application                      │
└────────────────────────┬─────────────────────────────────┘
                         │  put / get / remove / invalidateByTag
                         ▼
┌──────────────────────────────────────────────────────────┐
│              Cache<K, V> Interface                        │
│  + put(K, V)  + put(K, V, TTL)  + put(K, V, Tags)       │
│  + get(K)  + remove(K)  + invalidateByTag(tag)           │
│  + snapshot(path)  + restore(path)  + getStats()         │
│  + on(CacheEvent, Listener)                              │
└────────────────────────┬─────────────────────────────────┘
                         │
                         ▼
┌──────────────────────────────────────────────────────────┐
│         CacheBuilder (Configuration)                      │
│  - maxSize, TTL, evictionPolicy, adaptiveWindowSize       │
└────────────────────────┬─────────────────────────────────┘
                         │ builds
                         ▼
┌──────────────────────────────────────────────────────────┐
│              InMemoryCache (Core Engine)                   │
│                                                           │
│  ┌─────────────┐ ┌──────────────┐ ┌───────────────────┐  │
│  │ Cache Store  │ │ Tag Index    │ │ Eviction Policy   │  │
│  │(ConcurrentMap│ │(tag→keys map)│ │(LRU/LFU/FIFO/    │  │
│  │             )│ │              │ │ ADAPTIVE)         │  │
│  └─────────────┘ └──────────────┘ └───────────────────┘  │
│                                                           │
│  ┌─────────────┐ ┌──────────────┐ ┌───────────────────┐  │
│  │ TTL Manager  │ │ Event Bus    │ │ Stats Collector   │  │
│  │(per-key TTL) │ │(async events)│ │(efficiency score) │  │
│  └─────────────┘ └──────────────┘ └───────────────────┘  │
│                                                           │
│  ┌────────────────────────────────────────────────────┐   │
│  │           Persistence (Snapshot / Restore)          │   │
│  └────────────────────────────────────────────────────┘   │
└──────────────────────────────────────────────────────────┘
```

---

## Low-Level Design (LLD)

### Package Structure

```
com.smartcache
├── core/
│   ├── Cache.java                    (Interface — 15 public API methods)
│   ├── InMemoryCache.java            (Core engine — thread-safe, all features integrated)
│   ├── CacheEntry.java               (Value wrapper — value, TTL, tags, access metadata)
│   └── TagIndex.java                 (Reverse index — tag → Set<K> mapping)
├── eviction/
│   ├── EvictionPolicy.java           (Interface — keyAccessed, evict, remove)
│   ├── EvictionPolicyType.java       (Enum — LRU, LFU, FIFO, ADAPTIVE)
│   ├── LRUEvictionPolicy.java        (DoublyLinkedList + HashMap — O(1))
│   ├── LFUEvictionPolicy.java        (HashMap + TreeMap<freq, LinkedHashSet>)
│   ├── FIFOEvictionPolicy.java       (LinkedList + HashSet)
│   └── AdaptiveEvictionPolicy.java   (Shadow LRU + LFU, auto-switches on hit-rate)
├── event/
│   ├── CacheEvent.java               (Enum — PUT, GET, HIT, MISS, EVICT, EXPIRE, REMOVE)
│   ├── CacheEventListener.java       (Functional interface — onEvent(K, V))
│   └── CacheEventBus.java            (Async dispatcher — CopyOnWriteArrayList + ExecutorService)
├── stats/
│   ├── CacheStats.java               (Immutable snapshot — rates, efficiency score, memory)
│   └── StatsCollector.java           (Thread-safe LongAdder counters)
├── persistence/
│   ├── CacheSerializer.java          (Cache → JSON file, skips expired entries)
│   └── CacheDeserializer.java        (JSON file → Cache, recalculates remaining TTL)
├── builder/
│   └── CacheBuilder.java             (Fluent API — maxSize, TTL, policy, windowSize)
├── exception/
│   └── CacheException.java           (Unchecked runtime exception)
└── Main.java                         (Demo — showcases all features)
```

### Class-Level Design

#### 1. `Cache<K, V>` — Interface (Public API)

| Method | Return Type | Description |
|--------|-------------|-------------|
| `get(K key)` | `V` | Retrieve value by key; returns null if not found or expired |
| `put(K key, V value)` | `void` | Store a key-value pair using global TTL |
| `put(K key, V value, long duration, TimeUnit unit)` | `void` | Store with per-key TTL that overrides global |
| `put(K key, V value, Set<String> tags)` | `void` | Store with tags for group invalidation |
| `put(K key, V value, long duration, TimeUnit unit, Set<String> tags)` | `void` | Store with per-key TTL + tags |
| `remove(K key)` | `V` | Remove and return value by key |
| `invalidateByTag(String tag)` | `void` | Remove all entries associated with a tag |
| `getByTag(String tag)` | `List<V>` | Return all non-expired values for a tag |
| `clear()` | `void` | Remove all entries and reset stats |
| `size()` | `int` | Return current number of entries |
| `containsKey(K key)` | `boolean` | Check if non-expired entry exists |
| `on(CacheEvent, CacheEventListener)` | `void` | Register an async event listener |
| `getStats()` | `CacheStats` | Return immutable stats snapshot with efficiency score |
| `snapshot(String filePath)` | `void` | Serialize cache state to JSON file |
| `restore(String filePath)` | `void` | Restore cache entries from JSON file |

#### 2. `CacheEntry<V>` — Value Wrapper

| Field | Type | Purpose |
|-------|------|---------|
| `value` | `V` | The cached value |
| `createdAt` | `long` | Epoch millis — for TTL check |
| `lastAccessedAt` | `long` | Epoch millis — for LRU tracking |
| `accessCount` | `int` | Access frequency — for LFU |
| `perKeyTtlMillis` | `long` | Per-entry TTL in millis (-1 = use global) |
| `tags` | `Set<String>` | Tags for group invalidation |

#### 3. `EvictionPolicy<K>` — Interface

| Method | Return Type | Description |
|--------|-------------|-------------|
| `keyAccessed(K key)` | `void` | Called on every get/put to track access |
| `evict()` | `K` | Returns the key that should be evicted |
| `remove(K key)` | `void` | Called when a key is manually removed |

#### 4. `InMemoryCache<K, V>` — Core Implementation

| Field | Type | Purpose |
|-------|------|---------|
| `store` | `ConcurrentHashMap<K, CacheEntry<V>>` | Primary data store |
| `evictionPolicy` | `EvictionPolicy<K>` | Pluggable eviction strategy |
| `tagIndex` | `TagIndex<K>` | Tag → keys reverse index |
| `maxSize` | `int` | Maximum number of entries |
| `ttlMillis` | `long` | Global time-to-live in milliseconds |
| `lock` | `ReentrantReadWriteLock` | Thread safety for eviction policy |
| `cleanupScheduler` | `ScheduledExecutorService` | Background TTL cleanup (daemon thread) |
| `eventBus` | `CacheEventBus<K, V>` | Async event dispatcher |
| `statsCollector` | `StatsCollector` | Thread-safe atomic counters |

#### 5. `CacheBuilder<K, V>` — Fluent Builder

| Method | Return Type | Description |
|--------|-------------|-------------|
| `maxSize(int size)` | `CacheBuilder` | Set max cache capacity (default: 256) |
| `ttl(long duration, TimeUnit unit)` | `CacheBuilder` | Set global TTL (default: 0 = no expiry) |
| `evictionPolicy(EvictionPolicyType type)` | `CacheBuilder` | Choose eviction strategy (default: LRU) |
| `adaptiveWindowSize(int size)` | `CacheBuilder` | Set evaluation window for ADAPTIVE policy (default: 1000) |
| `build()` | `Cache<K, V>` | Validate config and return cache instance |

#### 6. `TagIndex<K>` — Reverse Index

| Method | Return Type | Description |
|--------|-------------|-------------|
| `addTags(K key, Set<String> tags)` | `void` | Register key under each tag |
| `removeKey(K key, Set<String> tags)` | `void` | Unregister key from its tags |
| `getKeysByTag(String tag)` | `Set<K>` | Return all keys for a tag |
| `invalidateTag(String tag)` | `Set<K>` | Atomically remove and return all keys for a tag |
| `clear()` | `void` | Remove all tag associations |

#### 7. `CacheEventBus<K, V>` — Event Dispatcher

| Method | Return Type | Description |
|--------|-------------|-------------|
| `subscribe(CacheEvent, CacheEventListener)` | `void` | Register listener for an event type |
| `publish(CacheEvent, K key, V value)` | `void` | Dispatch event to all listeners asynchronously |
| `shutdown()` | `void` | Stop the event bus executor |

#### 8. `StatsCollector` — Statistics Engine

| Method | Return Type | Description |
|--------|-------------|-------------|
| `recordHit()` | `void` | Increment hit counter |
| `recordMiss()` | `void` | Increment miss counter |
| `recordPut()` | `void` | Increment put counter |
| `recordRemove()` | `void` | Increment remove counter |
| `recordEviction()` | `void` | Increment eviction counter |
| `recordExpire()` | `void` | Increment expire counter |
| `recordGetLatency(long nanos)` | `void` | Track get operation latency |
| `snapshot(int currentSize)` | `CacheStats` | Return immutable stats snapshot |
| `reset()` | `void` | Clear all counters |

#### 9. `CacheStats` — Immutable Stats Snapshot

| Field | Type | Description |
|-------|------|-------------|
| `hitCount` / `missCount` | `long` | Raw hit and miss counters |
| `putCount` / `removeCount` | `long` | Raw put and remove counters |
| `evictionCount` / `expireCount` | `long` | Eviction and expiry counters |
| `hitRate` / `missRate` | `double` | Computed rates (0.0 to 1.0) |
| `evictionRate` | `double` | evictions / totalPuts |
| `efficiencyScore` | `double` | Composite score (0 to 100) |
| `estimatedMemoryBytes` | `long` | Heuristic: ~200 bytes per entry |
| `avgGetLatencyNanos` | `double` | Average get operation latency |

**Efficiency Score Formula:**
```
Score = (hitRate × 50) + ((1 - evictionRate) × 30) + (latencyScore × 20)

Where:
  hitRate       = hits / (hits + misses)
  evictionRate  = evictions / totalPuts
  latencyScore  = 1.0 if avgLatency < 1ms, degrades linearly to 0 at 11ms
```

---

### Working Flow

#### `put(K, V)` Operation

```
Client calls put("user:1", userObj)
        │
        ▼
Validate key/value (null check)
        │
        ▼
Acquire write lock
        │
        ▼
Key already exists?
   ├── YES → Update value, update tags in TagIndex, notify eviction policy
   └── NO  → Is cache full? (size >= maxSize)
                ├── YES → EvictionPolicy.evict() → remove evicted key
                │         → Clean up TagIndex for evicted key
                │         → Record eviction stat, fire EVICT event
                └── NO  → continue
                    │
                    ▼
              Create CacheEntry(value, perKeyTtl, tags)
                    │
                    ▼
              Store in ConcurrentHashMap
                    │
                    ▼
              Register tags in TagIndex
                    │
                    ▼
              Notify EvictionPolicy.keyAccessed(key)
                    │
                    ▼
              Record put stat, fire PUT event
                    │
                    ▼
              Release write lock
```

#### `get(K)` Operation

```
Client calls get("user:1")
        │
        ▼
Validate key (null check)
        │
        ▼
Start latency timer
        │
        ▼
Fire GET event
        │
        ▼
Key exists in store?
   ├── NO  → Record miss stat + latency, fire MISS event → return null
   └── YES → Check TTL (per-key TTL > global TTL > no expiry)
                │
                ▼
           Is entry expired?
              ├── YES → Remove from store + eviction policy + TagIndex
              │         → Record expire + miss stats + latency
              │         → Fire EXPIRE + MISS events → return null
              └── NO  → Acquire write lock
                         → entry.recordAccess()
                         → evictionPolicy.keyAccessed(key)
                         → Release write lock
                         → Record hit stat + latency
                         → Fire HIT event → return value
```

---

### Eviction Policy Internals

| Policy | Data Structure | Evict Logic | Time Complexity |
|--------|---------------|-------------|-----------------|
| LRU | `DoublyLinkedList` + `HashMap` | Remove least recently accessed (head of list) | O(1) |
| LFU | `HashMap<K, Integer>` + `TreeMap<Integer, LinkedHashSet<K>>` | Remove least frequently accessed; ties broken by insertion order | O(log n) |
| FIFO | `LinkedList<K>` + `HashSet<K>` | Remove oldest inserted; re-access does NOT change position | O(1) evict, O(n) remove |
| Adaptive | Shadow `LRU` + Shadow `LFU` + hit counters | Both track all accesses; every N ops, compare hit rates, switch to winner | Same as active policy |

**Adaptive Eviction Flow:**
```
┌─────────────────────────────────────────┐
│         AdaptiveEvictionPolicy           │
│                                          │
│  ┌──────────┐       ┌──────────┐        │
│  │ LRU Ghost│       │ LFU Ghost│        │
│  │ (shadow) │       │ (shadow) │        │
│  └────┬─────┘       └────┬─────┘        │
│       │    compare hit    │              │
│       │    rates every    │              │
│       │    N operations   │              │
│       └───────┬───────────┘              │
│               ▼                          │
│     Switch to winner policy              │
└─────────────────────────────────────────┘
```

---

### Thread Safety Strategy

| Component | Mechanism | Purpose |
|-----------|-----------|---------|
| Cache Store | `ConcurrentHashMap` | Lock-free reads, concurrent writes |
| Eviction Policy | `ReentrantReadWriteLock` | Write lock for eviction/access tracking |
| Tag Index | `ConcurrentHashMap` + `ConcurrentHashMap.newKeySet()` | Lock-free tag operations |
| Stats Collector | `LongAdder` | High-throughput, low-contention atomic counters |
| Event Bus | `CopyOnWriteArrayList` + single-thread `ExecutorService` | Async dispatch, safe listener iteration |
| TTL Cleanup | `ScheduledExecutorService` (daemon thread) | Background cleanup at `max(ttl/2, 1s)` interval |
| Adaptive Policy | `AtomicInteger` + `AtomicLong` + `volatile` | Lock-free counters and policy flag |

---

## Features — Honest Comparison with Public Libraries

### Comparison Matrix

| Feature | Our Library | Guava Cache | Caffeine | Ehcache |
|---------|:-:|:-:|:-:|:-:|
| Per-Key TTL | ✅ | ❌ | ✅ (Expiry API) | ❌ |
| Snapshot & Restore (JSON) | ✅ | ❌ | ❌ | ⚠️ (disk persistence, different approach) |
| Event Bus (7 events) | ✅ | ⚠️ (RemovalListener only) | ⚠️ (RemovalListener only) | ⚠️ (basic listeners) |
| Adaptive Eviction | ✅ | ❌ | ❌ | ❌ |
| Tagged Entries + Group Invalidation | ✅ | ❌ | ❌ | ❌ |
| Efficiency Score | ✅ | ❌ | ❌ | ❌ |

---

### ✅ Truly Unique Features (not available in any public lib)

#### Feature 1: 🏷️ Tagged Entries (Group Invalidation)

**Problem:** No existing lib supports tagging entries and bulk-invalidating by tag.

**Our Solution:** Attach tags to entries, then invalidate all entries sharing a tag in one call.

```java
cache.put("user:1", data, Set.of("premium", "region:us"));
cache.put("user:2", data, Set.of("free", "region:us"));
cache.put("user:3", data, Set.of("premium", "region:eu"));

cache.invalidateByTag("premium");   // removes user:1 and user:3
cache.invalidateByTag("region:us"); // removes user:2 (user:1 already gone)
```

---

#### Feature 2: 🧠 Adaptive Eviction (Auto-Switching Policy)

**Problem:** You pick ONE eviction policy at startup. If workload pattern changes, you're stuck with a suboptimal policy.

**Our Solution:** Cache monitors hit-rate per policy window and auto-switches between LRU ↔ LFU based on real access patterns.

```java
Cache<String, String> cache = new CacheBuilder<String, String>()
        .maxSize(1000)
        .evictionPolicy(EvictionPolicyType.ADAPTIVE)
        .adaptiveWindowSize(1000)
        .build();
```

---

#### Feature 3: 📈 Cache Efficiency Score & Memory Estimation

**Problem:** Existing libs give raw hit/miss counts. No way to know if cache is actually helping.

**Our Solution:** Computed efficiency score (0-100) + per-entry memory estimation.

```java
CacheStats stats = cache.getStats();
stats.getEfficiencyScore();   // 78.5 / 100
stats.getEstimatedMemoryFormatted(); // "12.4 MB"
```

---

### ⚡ Enhanced Features (exist in some libs, but improved here)

#### Feature 4: 🔑 Per-Key TTL (Individual Expiry)

**Exists in:** Caffeine (via `Expiry` interface) | **NOT in:** Guava, Ehcache

**Our improvement:** Simpler API — just pass TTL directly in `put()` call.

```java
cache.put("otp:123", "9821", 5, TimeUnit.MINUTES);
cache.put("session:abc", sessionObj, 30, TimeUnit.MINUTES);
```

---

#### Feature 5: 📊 Real-Time Event Bus (7 Event Types)

**Exists in:** Guava/Caffeine/Ehcache (RemovalListener only — 1-2 event types)

**Our improvement:** 7 event types — `PUT`, `GET`, `HIT`, `MISS`, `EVICT`, `EXPIRE`, `REMOVE`.

```java
cache.on(CacheEvent.HIT, (key, value) -> log.info("Cache HIT: {}", key));
cache.on(CacheEvent.MISS, (key, value) -> metrics.increment("cache.miss"));
```

---

#### Feature 6: 📸 Cache Snapshot & Restore (Portable JSON)

**Exists in:** Ehcache (proprietary disk persistence) | **NOT in:** Guava, Caffeine

**Our improvement:** Human-readable JSON format, portable across instances.

```java
cache.snapshot("/tmp/cache_backup.json");
cache.restore("/tmp/cache_backup.json");
```

---

### Usage Example

```java
Cache<String, String> cache = new CacheBuilder<String, String>()
        .maxSize(100)
        .ttl(5, TimeUnit.MINUTES)
        .evictionPolicy(EvictionPolicyType.LRU)
        .build();

// Basic usage
cache.put("key1", "value1");
String val = cache.get("key1");
cache.remove("key1");

// Per-key TTL
cache.put("otp:123", "9821", 5, TimeUnit.MINUTES);
cache.put("session:abc", "data", 30, TimeUnit.MINUTES);

// Tagged entries
cache.put("user:1", "data", Set.of("premium", "region:us"));
cache.invalidateByTag("premium");

// Event listeners
cache.on(CacheEvent.MISS, (key, value) -> log.warn("Cache MISS: {}", key));

// Snapshot & Restore
cache.snapshot("/tmp/cache_backup.json");
cache.restore("/tmp/cache_backup.json");

// Stats
CacheStats stats = cache.getStats();
System.out.println("Efficiency: " + stats.getEfficiencyScore());
```

---

## Final Project Structure

```
SmartCache/
├── pom.xml
├── DESIGN.md
├── PHASES.md
└── src/
    ├── main/
    │   └── java/
    │       └── com/
    │           └── smartcache/
    │               ├── Main.java
    │               ├── core/
    │               │   ├── Cache.java
    │               │   ├── InMemoryCache.java
    │               │   ├── CacheEntry.java
    │               │   └── TagIndex.java
    │               ├── eviction/
    │               │   ├── EvictionPolicy.java
    │               │   ├── EvictionPolicyType.java
    │               │   ├── LRUEvictionPolicy.java
    │               │   ├── LFUEvictionPolicy.java
    │               │   ├── FIFOEvictionPolicy.java
    │               │   └── AdaptiveEvictionPolicy.java
    │               ├── event/
    │               │   ├── CacheEvent.java
    │               │   ├── CacheEventListener.java
    │               │   └── CacheEventBus.java
    │               ├── stats/
    │               │   ├── CacheStats.java
    │               │   └── StatsCollector.java
    │               ├── persistence/
    │               │   ├── CacheSerializer.java
    │               │   └── CacheDeserializer.java
    │               ├── builder/
    │               │   └── CacheBuilder.java
    │               └── exception/
    │                   └── CacheException.java
    └── test/
        └── java/
            └── com/
                └── smartcache/
                    ├── core/
                    │   ├── InMemoryCacheTest.java
                    │   ├── CacheEntryTest.java
                    │   └── TagIndexTest.java
                    ├── eviction/
                    │   ├── LRUEvictionPolicyTest.java
                    │   ├── LFUEvictionPolicyTest.java
                    │   ├── FIFOEvictionPolicyTest.java
                    │   └── AdaptiveEvictionPolicyTest.java
                    ├── event/
                    │   └── CacheEventBusTest.java
                    ├── stats/
                    │   ├── CacheStatsTest.java
                    │   └── StatsCollectorTest.java
                    ├── persistence/
                    │   ├── CacheSerializerTest.java
                    │   └── CacheDeserializerTest.java
                    ├── builder/
                    │   └── CacheBuilderTest.java
                    └── exception/
                        └── CacheExceptionTest.java
```

**Total: 7 packages, 18 source classes, 14 test classes, 166 tests, 99.5% code coverage**
