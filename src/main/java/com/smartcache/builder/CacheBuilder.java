package com.smartcache.builder;

import com.smartcache.core.Cache;
import com.smartcache.core.InMemoryCache;
import com.smartcache.eviction.EvictionPolicy;
import com.smartcache.eviction.EvictionPolicyType;
import com.smartcache.eviction.LRUEvictionPolicy;
import com.smartcache.eviction.LFUEvictionPolicy;
import com.smartcache.eviction.FIFOEvictionPolicy;
import com.smartcache.eviction.AdaptiveEvictionPolicy;
import com.smartcache.exception.CacheException;

import java.util.concurrent.TimeUnit;

/**
 * Fluent builder for constructing {@link Cache} instances with custom configuration.
 *
 * <p>Defaults:</p>
 * <ul>
 *   <li>maxSize: 256</li>
 *   <li>TTL: 0 (no expiry)</li>
 *   <li>Eviction policy: LRU</li>
 *   <li>Adaptive window size: 1000</li>
 * </ul>
 *
 * <p>Example usage:</p>
 * <pre>
 * Cache&lt;String, String&gt; cache = new CacheBuilder&lt;String, String&gt;()
 *         .maxSize(100)
 *         .ttl(5, TimeUnit.MINUTES)
 *         .evictionPolicy(EvictionPolicyType.LRU)
 *         .build();
 * </pre>
 *
 * @param <K> the type of keys maintained by the cache
 * @param <V> the type of mapped values
 */
public class CacheBuilder<K, V> {

    private int maxSize = 256;
    private long ttlMillis = 0;
    private EvictionPolicyType evictionPolicyType = EvictionPolicyType.LRU;
    private int adaptiveWindowSize = 1000;

    /**
     * Sets the maximum number of entries the cache can hold.
     * When this limit is reached, the eviction policy determines which entry to remove.
     *
     * @param maxSize the maximum cache capacity (must be &gt; 0)
     * @return this builder for chaining
     */
    public CacheBuilder<K, V> maxSize(int maxSize) {
        this.maxSize = maxSize;
        return this;
    }

    /**
     * Sets the global time-to-live for cache entries.
     * Entries older than this duration are considered expired.
     * Can be overridden per-entry using {@link Cache#put(Object, Object, long, TimeUnit)}.
     *
     * @param duration the TTL duration (0 = no expiry)
     * @param unit     the time unit
     * @return this builder for chaining
     */
    public CacheBuilder<K, V> ttl(long duration, TimeUnit unit) {
        this.ttlMillis = unit.toMillis(duration);
        return this;
    }

    /**
     * Sets the eviction policy strategy.
     *
     * @param type the eviction policy type
     * @return this builder for chaining
     * @see EvictionPolicyType
     */
    public CacheBuilder<K, V> evictionPolicy(EvictionPolicyType type) {
        this.evictionPolicyType = type;
        return this;
    }

    /**
     * Sets the evaluation window size for the {@link EvictionPolicyType#ADAPTIVE} policy.
     * The adaptive policy compares LRU and LFU hit rates every {@code windowSize} operations.
     * Ignored if the eviction policy is not ADAPTIVE.
     *
     * @param windowSize the number of operations between evaluations (default: 1000)
     * @return this builder for chaining
     */
    public CacheBuilder<K, V> adaptiveWindowSize(int windowSize) {
        this.adaptiveWindowSize = windowSize;
        return this;
    }

    /**
     * Validates the configuration and builds a new {@link Cache} instance.
     *
     * @return a new cache instance
     * @throws CacheException if maxSize &lt;= 0 or TTL &lt; 0
     */
    public Cache<K, V> build() {
        if (maxSize <= 0) throw new CacheException("maxSize must be > 0");
        if (ttlMillis < 0) throw new CacheException("TTL must be >= 0");

        EvictionPolicy<K> policy = createEvictionPolicy();
        return new InMemoryCache<>(maxSize, ttlMillis, policy);
    }

    private EvictionPolicy<K> createEvictionPolicy() {
        return switch (evictionPolicyType) {
            case LRU -> new LRUEvictionPolicy<>();
            case LFU -> new LFUEvictionPolicy<>();
            case FIFO -> new FIFOEvictionPolicy<>();
            case ADAPTIVE -> new AdaptiveEvictionPolicy<>(adaptiveWindowSize);
        };
    }
}
