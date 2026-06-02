package com.smartcache.core;

import com.smartcache.event.CacheEvent;
import com.smartcache.event.CacheEventListener;
import com.smartcache.stats.CacheStats;

import java.util.List;
import java.util.Set;

/**
 * The primary interface for the in-memory cache library.
 * Provides key-value storage with support for TTL expiry, tagged entries,
 * event-driven listeners, statistics, and snapshot/restore persistence.
 *
 * <p>Implementations of this interface are expected to be thread-safe.</p>
 *
 * @param <K> the type of keys maintained by this cache
 * @param <V> the type of mapped values
 */
public interface Cache<K, V> {

    /**
     * Retrieves the value associated with the given key.
     * Returns {@code null} if the key is not found or has expired.
     * Fires {@link CacheEvent#GET} on every call, plus {@link CacheEvent#HIT}
     * or {@link CacheEvent#MISS} depending on the result.
     *
     * @param key the key whose associated value is to be returned
     * @return the value associated with the key, or {@code null} if not found or expired
     * @throws com.smartcache.exception.CacheException if the key is null
     */
    V get(K key);

    /**
     * Stores a key-value pair in the cache using the global TTL.
     * If the key already exists, its value is updated.
     * If the cache is full, the eviction policy determines which entry to remove.
     *
     * @param key   the key with which the value is to be associated
     * @param value the value to be associated with the key
     * @throws com.smartcache.exception.CacheException if the key or value is null
     */
    void put(K key, V value);

    /**
     * Stores a key-value pair with a per-key TTL that overrides the global TTL.
     *
     * @param key      the key with which the value is to be associated
     * @param value    the value to be associated with the key
     * @param duration the time-to-live duration for this specific entry
     * @param unit     the time unit of the duration
     * @throws com.smartcache.exception.CacheException if the key or value is null
     */
    void put(K key, V value, long duration, java.util.concurrent.TimeUnit unit);

    /**
     * Stores a key-value pair with associated tags for group invalidation.
     *
     * @param key   the key with which the value is to be associated
     * @param value the value to be associated with the key
     * @param tags  the set of tags to associate with this entry
     * @throws com.smartcache.exception.CacheException if the key or value is null
     */
    void put(K key, V value, Set<String> tags);

    /**
     * Stores a key-value pair with both a per-key TTL and associated tags.
     *
     * @param key      the key with which the value is to be associated
     * @param value    the value to be associated with the key
     * @param duration the time-to-live duration for this specific entry
     * @param unit     the time unit of the duration
     * @param tags     the set of tags to associate with this entry
     * @throws com.smartcache.exception.CacheException if the key or value is null
     */
    void put(K key, V value, long duration, java.util.concurrent.TimeUnit unit, Set<String> tags);

    /**
     * Removes the entry associated with the given key.
     *
     * @param key the key whose entry is to be removed
     * @return the value that was associated with the key, or {@code null} if not found
     * @throws com.smartcache.exception.CacheException if the key is null
     */
    V remove(K key);

    /**
     * Removes all entries associated with the given tag.
     * Entries that belong to multiple tags are also removed from their other tag groups.
     *
     * @param tag the tag whose associated entries should be removed
     * @throws com.smartcache.exception.CacheException if the tag is null
     */
    void invalidateByTag(String tag);

    /**
     * Returns all non-expired values associated with the given tag.
     *
     * @param tag the tag to look up
     * @return a list of values associated with the tag, or an empty list if none found
     */
    List<V> getByTag(String tag);

    /**
     * Removes all entries from the cache and resets statistics.
     */
    void clear();

    /**
     * Returns the number of entries currently in the cache.
     * This count may include entries that have expired but have not yet been cleaned up.
     *
     * @return the number of entries in the cache
     */
    int size();

    /**
     * Checks whether the cache contains a non-expired entry for the given key.
     * If the entry exists but has expired, it is removed and {@code false} is returned.
     *
     * @param key the key to check
     * @return {@code true} if a non-expired entry exists for the key
     * @throws com.smartcache.exception.CacheException if the key is null
     */
    boolean containsKey(K key);

    /**
     * Registers an event listener for the specified cache event type.
     * Listeners are invoked asynchronously and will not block cache operations.
     *
     * @param event    the cache event type to listen for
     * @param listener the listener to invoke when the event occurs
     */
    void on(CacheEvent event, CacheEventListener<K, V> listener);

    /**
     * Returns an immutable snapshot of the current cache statistics,
     * including hit/miss rates, eviction counts, and the computed efficiency score.
     *
     * @return the current cache statistics
     */
    CacheStats getStats();

    /**
     * Serializes the current cache state to a JSON file at the specified path.
     * Expired entries are excluded from the snapshot.
     *
     * @param filePath the absolute path to the output JSON file
     * @throws com.smartcache.exception.CacheException if serialization fails
     */
    void snapshot(String filePath);

    /**
     * Restores cache entries from a previously saved JSON snapshot file.
     * Entries that have expired since the snapshot was taken are skipped.
     * Existing entries in the cache are not overwritten.
     *
     * @param filePath the absolute path to the snapshot JSON file
     * @throws com.smartcache.exception.CacheException if the file is not found or deserialization fails
     */
    void restore(String filePath);
}
