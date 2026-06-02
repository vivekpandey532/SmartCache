# SmartCache Library — Implementation Phases

## Phase Overview

| Phase | What You Get | Testable? |
|-------|-------------|-----------|
| 1 | Interfaces & contracts | Compiles only |
| 2 | Working cache (LRU + TTL) | ✅ Full E2E |
| 3 | All 3 eviction policies | ✅ |
| 4 | Per-key TTL | ✅ |
| 5 | Tagged entries | ✅ |
| 6 | Event bus | ✅ |
| 7 | Stats + efficiency score | ✅ |
| 8 | Adaptive eviction | ✅ |
| 9 | Snapshot & restore | ✅ |
| 10 | Demo + polish | ✅ Final |

---

## Phase 1: Foundation (Core Skeleton)

**Goal:** Establish all contracts and interfaces. Nothing runs yet, but the skeleton is solid.

**Files to create:**
- `com.smartcache.core.Cache<K, V>` — Interface (basic methods: get, put, remove, clear, size, containsKey)
- `com.smartcache.core.CacheEntry<V>` — Value wrapper with metadata (value, createdAt, lastAccessedAt, accessCount)
- `com.smartcache.eviction.EvictionPolicy<K>` — Interface (keyAccessed, evict, remove)
- `com.smartcache.eviction.EvictionPolicyType` — Enum (LRU, LFU, FIFO)
- `com.smartcache.exception.CacheException` — Custom runtime exception

**Dependencies:** None

**How to test:** Project should compile successfully. No runtime tests yet.

---

## Phase 2: First Eviction Policy + Core Cache

**Goal:** A fully working cache with LRU eviction and global TTL.

**Files to create:**
- `com.smartcache.eviction.LRUEvictionPolicy<K>` — DoublyLinkedList + HashMap for O(1) access & reorder
- `com.smartcache.core.InMemoryCache<K, V>` — Core implementation with:
  - put/get/remove/clear/size/containsKey
  - LRU eviction when cache is full
  - Global TTL with background cleanup (ScheduledExecutorService)
  - Thread safety (ConcurrentHashMap + ReentrantReadWriteLock)
- `com.smartcache.builder.CacheBuilder<K, V>` — Fluent builder with maxSize, TTL, eviction policy

**Dependencies:** Phase 1

**How to test:**
- put/get/remove basic operations
- Eviction triggers when maxSize exceeded (LRU entry gets removed)
- TTL expiry — entry disappears after configured time
- Thread safety — concurrent put/get from multiple threads

---

## Phase 3: Remaining Eviction Policies

**Goal:** All 3 standard eviction policies work and are switchable via builder.

**Files to create:**
- `com.smartcache.eviction.LFUEvictionPolicy<K>` — HashMap + TreeMap<Integer, LinkedHashSet<K>>
- `com.smartcache.eviction.FIFOEvictionPolicy<K>` — LinkedList<K>

**Files to modify:**
- `CacheBuilder` — Wire LFU and FIFO into policy selection

**Dependencies:** Phase 2

**How to test:**
- LFU: Least frequently accessed entry gets evicted
- FIFO: Oldest inserted entry gets evicted regardless of access
- Switch between LRU/LFU/FIFO via builder and verify different eviction behavior

---

## Phase 4: Per-Key TTL *(Unique Feature #1)*

**Goal:** Each entry can have its own TTL, overriding the global TTL.

**Files to modify:**
- `CacheEntry` — Add `ttlMillis` field (per-entry, -1 means use global)
- `Cache` interface — Add overloaded `put(K key, V value, long ttl, TimeUnit unit)`
- `InMemoryCache` — Implement per-key TTL logic, update cleanup to check per-entry expiry

**Dependencies:** Phase 2

**How to test:**
- Entry with per-key TTL=5s expires in 5s while global TTL=60s
- Entry without per-key TTL uses global TTL
- Mix of per-key and global TTL entries in same cache
- Background cleanup correctly handles both types

---

## Phase 5: Tagged Entries & Group Invalidation *(Unique Feature #5)*

**Goal:** Attach tags to entries and bulk-invalidate by tag.

**Files to create:**
- `com.smartcache.core.TagIndex<K>` — Maintains `Map<String, Set<K>>` (tag → keys reverse index)

**Files to modify:**
- `Cache` interface — Add `put(K, V, Set<String> tags)`, `invalidateByTag(String)`, `getByTag(String)`
- `CacheEntry` — Add `Set<String> tags` field
- `InMemoryCache` — Integrate TagIndex, keep it in sync on remove/evict/expire

**Dependencies:** Phase 2

**How to test:**
- Tag entries and verify `getByTag()` returns correct entries
- `invalidateByTag("premium")` removes all entries with that tag
- Tags stay consistent after eviction, expiry, and manual removal
- Entry with multiple tags appears in all tag groups
- Invalidating one tag doesn't affect entries with other tags

---

## Phase 6: Event Bus *(Unique Feature #3)*

**Goal:** Full event streaming — subscribe to any cache event with custom handlers.

**Files to create:**
- `com.smartcache.event.CacheEvent` — Enum: PUT, GET, HIT, MISS, EVICT, EXPIRE, REMOVE
- `com.smartcache.event.CacheEventListener<K, V>` — Functional interface for handlers
- `com.smartcache.event.CacheEventBus<K, V>` — Manages subscriptions, dispatches events asynchronously

**Files to modify:**
- `Cache` interface — Add `on(CacheEvent, CacheEventListener)`
- `InMemoryCache` — Fire events at each operation point

**Dependencies:** Phase 2

**How to test:**
- Register listener for HIT event → verify it fires on cache hit
- Register listener for MISS event → verify it fires on cache miss
- EVICT event fires when entry is evicted due to maxSize
- EXPIRE event fires when entry expires due to TTL
- PUT and REMOVE events fire correctly
- Multiple listeners on same event all get called
- Events are dispatched asynchronously (don't block cache operations)

---

## Phase 7: Stats & Efficiency Score *(Unique Feature #6)*

**Goal:** Real-time cache statistics with computed efficiency score and memory estimation.

**Files to create:**
- `com.smartcache.stats.CacheStats` — Data holder (hitCount, missCount, evictionCount, hitRate, missRate, efficiencyScore, estimatedMemoryUsage, avgGetLatencyNanos)
- `com.smartcache.stats.StatsCollector` — Thread-safe atomic counters, efficiency score computation

**Files to modify:**
- `Cache` interface — Add `getStats()`
- `InMemoryCache` — Increment counters on every operation, track get latency

**Efficiency Score Formula:**
```
Score = (hitRate × 50) + ((1 - evictionRate) × 30) + (latencyScore × 20)
```

**Dependencies:** Phase 2

**How to test:**
- Hit count and miss count increment correctly
- Hit rate = hits / (hits + misses)
- Eviction count increments on eviction
- Efficiency score computes correctly with known inputs
- Stats reset on `clear()`
- Thread-safe under concurrent access

---

## Phase 8: Adaptive Eviction *(Unique Feature #4)*

**Goal:** Cache auto-switches between LRU ↔ LFU based on real access patterns.

**Files to create:**
- `com.smartcache.eviction.AdaptiveEvictionPolicy<K>` — Shadow LRU + shadow LFU, hit-rate comparison, auto-switch

**Files to modify:**
- `EvictionPolicyType` — Add `ADAPTIVE`
- `CacheBuilder` — Add `adaptiveWindowSize(int)` method

**How it works:**
1. Maintains both LRU and LFU as shadow policies
2. Every N operations (window size), compares hit-rates of both
3. Switches active policy to the one with higher hit-rate
4. Resets counters for next window

**Dependencies:** Phase 3 (needs both LRU and LFU)

**How to test:**
- With frequency-heavy workload → should settle on LFU
- With recency-heavy workload → should settle on LRU
- Verify policy switch actually happens after window size operations
- Performance doesn't degrade significantly vs single policy

---

## Phase 9: Snapshot & Restore *(Unique Feature #2)*

**Goal:** Serialize cache state to JSON file and restore on startup for warm restart.

**Files to create:**
- `com.smartcache.persistence.CacheSerializer` — Serializes cache entries (value, metadata, tags, TTL) to JSON
- `com.smartcache.persistence.CacheDeserializer` — Restores cache from JSON file, rebuilds tag index

**Files to modify:**
- `Cache` interface — Add `snapshot(String path)`, `restore(String path)`
- `InMemoryCache` — Implement snapshot/restore logic

**Edge cases to handle:**
- Skip expired entries during restore
- Rebuild TagIndex from restored entries
- Recalculate remaining TTL (not original TTL) on restore
- Handle file not found, corrupt JSON, type mismatch

**Dependencies:** Phase 5 (needs tags), Phase 4 (needs per-key TTL)

**How to test:**
- Snapshot → restore → verify all entries present with correct values
- Expired entries are NOT restored
- Tags are correctly rebuilt after restore
- Per-key TTL is preserved (remaining time, not original)
- Corrupt file throws CacheException
- Restore into non-empty cache (merge vs replace behavior)

---

## Phase 10: Demo & Polish

**Goal:** Comprehensive demo + final hardening.

**Files to modify:**
- `Main.java` — Full demo showcasing all features:
  - Basic CRUD
  - Eviction policies (LRU, LFU, FIFO)
  - Per-key TTL
  - Tagged entries + group invalidation
  - Event listeners
  - Stats + efficiency score
  - Adaptive eviction
  - Snapshot & restore

**Polish tasks:**
- Null key / null value validation
- Zero or negative maxSize handling
- Negative TTL handling
- Graceful shutdown of ScheduledExecutorService and event bus threads
- Final thread-safety review
- Javadoc on all public APIs

**Dependencies:** All phases (1–9)

**How to test:** Run Main.java — should demonstrate every feature end-to-end without errors.
