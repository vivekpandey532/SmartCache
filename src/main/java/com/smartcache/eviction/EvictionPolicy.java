package com.smartcache.eviction;

/**
 * Strategy interface for cache eviction policies.
 * Implementations determine which entry to remove when the cache reaches its maximum size.
 *
 * <p>The cache calls {@link #keyAccessed(Object)} on every get/put to allow the policy
 * to track access patterns, and {@link #evict()} when space is needed.</p>
 *
 * @param <K> the type of cache keys
 */
public interface EvictionPolicy<K> {

    /**
     * Notifies the policy that a key has been accessed (via get or put).
     * The policy should update its internal tracking structures accordingly.
     *
     * @param key the key that was accessed
     */
    void keyAccessed(K key);

    /**
     * Selects and removes the next key to evict based on the policy's strategy.
     *
     * @return the key to evict, or {@code null} if the policy has no keys to evict
     */
    K evict();

    /**
     * Notifies the policy that a key has been manually removed from the cache.
     * The policy should clean up any internal tracking state for this key.
     *
     * @param key the key that was removed
     */
    void remove(K key);
}
