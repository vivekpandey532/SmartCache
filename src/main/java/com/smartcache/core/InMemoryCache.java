package com.smartcache.core;

import com.smartcache.exception.CacheException;
import com.smartcache.eviction.EvictionPolicy;
import com.smartcache.event.CacheEvent;
import com.smartcache.event.CacheEventBus;
import com.smartcache.event.CacheEventListener;
import com.smartcache.persistence.CacheDeserializer;
import com.smartcache.persistence.CacheDeserializer.RestoredEntry;
import com.smartcache.persistence.CacheSerializer;
import com.smartcache.stats.CacheStats;
import com.smartcache.stats.StatsCollector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe in-memory cache implementation backed by {@link ConcurrentHashMap}.
 *
 * <p>Features:</p>
 * <ul>
 *   <li>Pluggable eviction policies (LRU, LFU, FIFO, Adaptive)</li>
 *   <li>Global and per-key TTL with background cleanup</li>
 *   <li>Tagged entries with group invalidation</li>
 *   <li>Asynchronous event bus for cache operation listeners</li>
 *   <li>Real-time statistics with efficiency score</li>
 *   <li>JSON snapshot and restore for warm restarts</li>
 * </ul>
 *
 * <p>Thread safety is achieved via {@link ReentrantReadWriteLock} for eviction policy
 * operations and {@link ConcurrentHashMap} for the underlying store.</p>
 *
 * @param <K> the type of keys maintained by this cache
 * @param <V> the type of mapped values
 * @see Cache
 * @see com.smartcache.builder.CacheBuilder
 */
public class InMemoryCache<K, V> implements Cache<K, V> {

    private final ConcurrentHashMap<K, CacheEntry<V>> store;
    private final EvictionPolicy<K> evictionPolicy;
    private final TagIndex<K> tagIndex;
    private final int maxSize;
    private final long ttlMillis;
    private final ReentrantReadWriteLock lock;
    private final ScheduledExecutorService cleanupScheduler;
    private final ScheduledFuture<?> cleanupTask;
    private final CacheEventBus<K, V> eventBus;
    private final StatsCollector statsCollector;

    /**
     * Creates a new in-memory cache with the specified configuration.
     * If TTL is greater than 0, a background daemon thread is started to periodically
     * clean up expired entries.
     *
     * @param maxSize        the maximum number of entries the cache can hold
     * @param ttlMillis      the global time-to-live in milliseconds (0 = no expiry)
     * @param evictionPolicy the eviction policy to use when the cache is full
     */
    public InMemoryCache(int maxSize, long ttlMillis, EvictionPolicy<K> evictionPolicy) {
        this.store = new ConcurrentHashMap<>();
        this.evictionPolicy = evictionPolicy;
        this.tagIndex = new TagIndex<>();
        this.maxSize = maxSize;
        this.ttlMillis = ttlMillis;
        this.lock = new ReentrantReadWriteLock();
        this.eventBus = new CacheEventBus<>();
        this.statsCollector = new StatsCollector();

        if (ttlMillis > 0) {
            this.cleanupScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "cache-cleanup");
                t.setDaemon(true);
                return t;
            });
            long interval = Math.max(ttlMillis / 2, 1000);
            this.cleanupTask = cleanupScheduler.scheduleAtFixedRate(
                    this::evictExpiredEntries, interval, interval, TimeUnit.MILLISECONDS
            );
        } else {
            this.cleanupScheduler = null;
            this.cleanupTask = null;
        }
    }

    /** {@inheritDoc} */
    @Override
    public V get(K key) {
        validateKey(key);
        long startNanos = System.nanoTime();
        CacheEntry<V> entry = store.get(key);
        eventBus.publish(CacheEvent.GET, key, null);

        if (entry == null) {
            statsCollector.recordMiss();
            statsCollector.recordGetLatency(System.nanoTime() - startNanos);
            eventBus.publish(CacheEvent.MISS, key, null);
            return null;
        }

        if (entry.isExpired(ttlMillis)) {
            V expiredValue = entry.getValue();
            removeInternal(key);
            statsCollector.recordExpire();
            statsCollector.recordMiss();
            statsCollector.recordGetLatency(System.nanoTime() - startNanos);
            eventBus.publish(CacheEvent.EXPIRE, key, expiredValue);
            eventBus.publish(CacheEvent.MISS, key, null);
            return null;
        }

        lock.writeLock().lock();
        try {
            entry.recordAccess();
            evictionPolicy.keyAccessed(key);
        } finally {
            lock.writeLock().unlock();
        }
        statsCollector.recordHit();
        statsCollector.recordGetLatency(System.nanoTime() - startNanos);
        eventBus.publish(CacheEvent.HIT, key, entry.getValue());
        return entry.getValue();
    }

    /** {@inheritDoc} */
    @Override
    public void put(K key, V value) {
        putInternal(key, value, -1, Collections.emptySet());
    }

    /** {@inheritDoc} */
    @Override
    public void put(K key, V value, long duration, TimeUnit unit) {
        putInternal(key, value, unit.toMillis(duration), Collections.emptySet());
    }

    /** {@inheritDoc} */
    @Override
    public void put(K key, V value, Set<String> tags) {
        putInternal(key, value, -1, tags);
    }

    /** {@inheritDoc} */
    @Override
    public void put(K key, V value, long duration, TimeUnit unit, Set<String> tags) {
        putInternal(key, value, unit.toMillis(duration), tags);
    }

    /**
     * Internal put logic shared by all put overloads.
     * Handles key update, eviction, store insertion, tag registration, event firing, and stats.
     */
    private void putInternal(K key, V value, long perKeyTtlMillis, Set<String> tags) {
        validateKey(key);
        validateValue(value);
        lock.writeLock().lock();
        try {
            if (store.containsKey(key)) {
                CacheEntry<V> existing = store.get(key);
                tagIndex.removeKey(key, existing.getTags());
                existing.setValue(value);
                evictionPolicy.keyAccessed(key);
                tagIndex.addTags(key, tags);
                eventBus.publish(CacheEvent.PUT, key, value);
                statsCollector.recordPut();
                return;
            }

            if (store.size() >= maxSize) {
                K evictedKey = evictionPolicy.evict();
                if (evictedKey != null) {
                    CacheEntry<V> evicted = store.remove(evictedKey);
                    if (evicted != null) {
                        tagIndex.removeKey(evictedKey, evicted.getTags());
                        statsCollector.recordEviction();
                        eventBus.publish(CacheEvent.EVICT, evictedKey, evicted.getValue());
                    }
                }
            }

            store.put(key, new CacheEntry<>(value, perKeyTtlMillis, tags));
            evictionPolicy.keyAccessed(key);
            tagIndex.addTags(key, tags);
            eventBus.publish(CacheEvent.PUT, key, value);
            statsCollector.recordPut();
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** {@inheritDoc} */
    @Override
    public V remove(K key) {
        validateKey(key);
        V value = removeInternal(key);
        if (value != null) {
            statsCollector.recordRemove();
            eventBus.publish(CacheEvent.REMOVE, key, value);
        }
        return value;
    }

    /** {@inheritDoc} */
    @Override
    public void invalidateByTag(String tag) {
        if (tag == null) throw new CacheException("Tag cannot be null");
        lock.writeLock().lock();
        try {
            Set<K> keys = tagIndex.invalidateTag(tag);
            for (K key : keys) {
                CacheEntry<V> entry = store.remove(key);
                if (entry != null) {
                    evictionPolicy.remove(key);
                    Set<String> otherTags = entry.getTags();
                    tagIndex.removeKey(key, otherTags);
                }
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** {@inheritDoc} */
    @Override
    public List<V> getByTag(String tag) {
        List<V> values = new ArrayList<>();
        Set<K> keys = tagIndex.getKeysByTag(tag);
        for (K key : keys) {
            V val = get(key);
            if (val != null) values.add(val);
        }
        return values;
    }

    /** {@inheritDoc} */
    @Override
    public void clear() {
        lock.writeLock().lock();
        try {
            for (K key : store.keySet()) {
                evictionPolicy.remove(key);
            }
            store.clear();
            tagIndex.clear();
            statsCollector.reset();
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** {@inheritDoc} */
    @Override
    public int size() {
        return store.size();
    }

    /** {@inheritDoc} */
    @Override
    public boolean containsKey(K key) {
        validateKey(key);
        CacheEntry<V> entry = store.get(key);
        if (entry == null) return false;
        if (entry.isExpired(ttlMillis)) {
            removeInternal(key);
            return false;
        }
        return true;
    }

    /**
     * Gracefully shuts down the background cleanup scheduler and the event bus executor.
     * Should be called when the cache is no longer needed to release thread resources.
     */
    public void shutdown() {
        if (cleanupTask != null) cleanupTask.cancel(false);
        if (cleanupScheduler != null) cleanupScheduler.shutdown();
        eventBus.shutdown();
    }

    /** {@inheritDoc} */
    @Override
    public void on(CacheEvent event, CacheEventListener<K, V> listener) {
        eventBus.subscribe(event, listener);
    }

    /** {@inheritDoc} */
    @Override
    public CacheStats getStats() {
        return statsCollector.snapshot(store.size());
    }

    /** {@inheritDoc} */
    @Override
    public void snapshot(String filePath) {
        lock.readLock().lock();
        try {
            CacheSerializer.serialize(store, ttlMillis, filePath);
        } finally {
            lock.readLock().unlock();
        }
    }

    /** {@inheritDoc} */
    @Override
    public void restore(String filePath) {
        List<RestoredEntry<K, V>> entries = CacheDeserializer.deserialize(filePath, ttlMillis);
        lock.writeLock().lock();
        try {
            for (RestoredEntry<K, V> entry : entries) {
                if (store.size() >= maxSize) break;
                if (store.containsKey(entry.key())) continue;

                CacheEntry<V> cacheEntry = new CacheEntry<>(entry.value(), entry.perKeyTtlMillis(), entry.tags());
                cacheEntry.setCreatedAt(entry.createdAt());
                store.put(entry.key(), cacheEntry);
                evictionPolicy.keyAccessed(entry.key());
                tagIndex.addTags(entry.key(), entry.tags());
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Internal remove that handles store, eviction policy, and tag index cleanup.
     * Does NOT fire events or record stats — callers are responsible for that.
     */
    private V removeInternal(K key) {
        lock.writeLock().lock();
        try {
            CacheEntry<V> entry = store.remove(key);
            if (entry != null) {
                evictionPolicy.remove(key);
                tagIndex.removeKey(key, entry.getTags());
                return entry.getValue();
            }
            return null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Background task that iterates the store and removes expired entries.
     * Scheduled at intervals of {@code max(ttlMillis / 2, 1000ms)}.
     */
    private void evictExpiredEntries() {
        for (K key : store.keySet()) {
            CacheEntry<V> entry = store.get(key);
            if (entry != null && entry.isExpired(ttlMillis)) {
                V value = removeInternal(key);
                if (value != null) {
                    statsCollector.recordExpire();
                    eventBus.publish(CacheEvent.EXPIRE, key, value);
                }
            }
        }
    }

    private void validateKey(K key) {
        if (key == null) throw new CacheException("Key cannot be null");
    }

    private void validateValue(V value) {
        if (value == null) throw new CacheException("Value cannot be null");
    }
}
