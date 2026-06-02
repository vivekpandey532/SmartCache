package com.smartcache.event;

/**
 * Functional interface for handling cache events.
 * Listeners are invoked asynchronously by the {@link CacheEventBus} and should
 * not perform long-running or blocking operations.
 *
 * <p>Example usage:</p>
 * <pre>
 * cache.on(CacheEvent.HIT, (key, value) -&gt; log.info("Cache hit: {}", key));
 * </pre>
 *
 * @param <K> the type of cache keys
 * @param <V> the type of cached values
 */
@FunctionalInterface
public interface CacheEventListener<K, V> {

    /**
     * Called when a cache event occurs.
     *
     * @param key   the key involved in the event
     * @param value the value involved in the event, or {@code null} for MISS/GET events
     */
    void onEvent(K key, V value);
}
