package com.smartcache.core;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A reverse index that maps tags to sets of cache keys.
 * Enables efficient group invalidation — removing all entries that share a tag.
 *
 * <p>Thread-safe: backed by {@link ConcurrentHashMap} with concurrent key sets.</p>
 *
 * @param <K> the type of cache keys
 */
public class TagIndex<K> {

    private final ConcurrentHashMap<String, Set<K>> tagToKeys;

    /** Creates an empty tag index. */
    public TagIndex() {
        this.tagToKeys = new ConcurrentHashMap<>();
    }

    /**
     * Registers a key under each of the given tags.
     *
     * @param key  the cache key
     * @param tags the tags to associate with the key; ignored if null or empty
     */
    public void addTags(K key, Set<String> tags) {
        if (tags == null || tags.isEmpty()) return;
        for (String tag : tags) {
            tagToKeys.computeIfAbsent(tag, t -> ConcurrentHashMap.newKeySet()).add(key);
        }
    }

    /**
     * Unregisters a key from each of the given tags.
     * Cleans up empty tag sets automatically.
     *
     * @param key  the cache key to remove
     * @param tags the tags to remove the key from; ignored if null or empty
     */
    public void removeKey(K key, Set<String> tags) {
        if (tags == null || tags.isEmpty()) return;
        for (String tag : tags) {
            Set<K> keys = tagToKeys.get(tag);
            if (keys != null) {
                keys.remove(key);
                if (keys.isEmpty()) tagToKeys.remove(tag);
            }
        }
    }

    /**
     * Returns an unmodifiable set of all keys associated with the given tag.
     *
     * @param tag the tag to look up
     * @return the set of keys, or an empty set if the tag has no entries
     */
    public Set<K> getKeysByTag(String tag) {
        Set<K> keys = tagToKeys.get(tag);
        return (keys != null) ? Collections.unmodifiableSet(keys) : Collections.emptySet();
    }

    /**
     * Atomically removes a tag and returns all keys that were associated with it.
     * Used during {@code invalidateByTag()} to get the keys before removing them from the store.
     *
     * @param tag the tag to invalidate
     * @return the set of keys that were associated with the tag, or an empty set
     */
    public Set<K> invalidateTag(String tag) {
        Set<K> keys = tagToKeys.remove(tag);
        return (keys != null) ? keys : Collections.emptySet();
    }

    /**
     * Removes all tags and their key associations.
     */
    public void clear() {
        tagToKeys.clear();
    }
}
