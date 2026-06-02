package com.smartcache.core;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Wraps a cached value along with its metadata: creation time, access tracking,
 * per-key TTL, and tags. Used internally by {@link InMemoryCache}.
 *
 * @param <V> the type of the cached value
 */
public class CacheEntry<V> {

    private V value;
    private long createdAt;
    private long lastAccessedAt;
    private int accessCount;
    private long perKeyTtlMillis;
    private Set<String> tags;

    /**
     * Default no-arg constructor required for Jackson deserialization.
     */
    public CacheEntry() {
    }

    /**
     * Creates an entry with the given value, using global TTL and no tags.
     *
     * @param value the value to cache
     */
    public CacheEntry(V value) {
        this(value, -1, Collections.emptySet());
    }

    /**
     * Creates an entry with the given value and per-key TTL, with no tags.
     *
     * @param value           the value to cache
     * @param perKeyTtlMillis the per-key TTL in milliseconds, or -1 to use global TTL
     */
    public CacheEntry(V value, long perKeyTtlMillis) {
        this(value, perKeyTtlMillis, Collections.emptySet());
    }

    /**
     * Creates an entry with the given value, per-key TTL, and tags.
     *
     * @param value           the value to cache
     * @param perKeyTtlMillis the per-key TTL in milliseconds, or -1 to use global TTL
     * @param tags            the set of tags to associate with this entry
     */
    public CacheEntry(V value, long perKeyTtlMillis, Set<String> tags) {
        this.value = value;
        this.createdAt = System.currentTimeMillis();
        this.lastAccessedAt = this.createdAt;
        this.accessCount = 0;
        this.perKeyTtlMillis = perKeyTtlMillis;
        this.tags = (tags != null) ? new HashSet<>(tags) : Collections.emptySet();
    }

    /** Returns the cached value. */
    public V getValue() {
        return value;
    }

    /**
     * Updates the cached value.
     *
     * @param value the new value
     */
    public void setValue(V value) {
        this.value = value;
    }

    /** Returns the epoch millis when this entry was created. */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Overrides the creation time. Used during restore to preserve the original timestamp.
     *
     * @param createdAt the original creation time in epoch millis
     */
    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    /** Returns the epoch millis when this entry was last accessed. */
    public long getLastAccessedAt() {
        return lastAccessedAt;
    }

    /**
     * Records an access on this entry — updates {@code lastAccessedAt} and increments
     * {@code accessCount}. Called by the cache on every successful {@code get()}.
     */
    public void recordAccess() {
        this.lastAccessedAt = System.currentTimeMillis();
        this.accessCount++;
    }

    /** Returns the number of times this entry has been accessed. */
    public int getAccessCount() {
        return accessCount;
    }

    /**
     * Returns the per-key TTL in milliseconds, or -1 if this entry uses the global TTL.
     */
    public long getPerKeyTtlMillis() {
        return perKeyTtlMillis;
    }

    /**
     * Overrides the per-key TTL. Used during restore.
     *
     * @param perKeyTtlMillis the TTL in milliseconds, or -1 for global
     */
    public void setPerKeyTtlMillis(long perKeyTtlMillis) {
        this.perKeyTtlMillis = perKeyTtlMillis;
    }

    /**
     * Overrides the tags. Used during restore.
     *
     * @param tags the set of tags, or null for no tags
     */
    public void setTags(Set<String> tags) {
        this.tags = (tags != null) ? new HashSet<>(tags) : Collections.emptySet();
    }

    /**
     * Returns an unmodifiable view of the tags associated with this entry.
     *
     * @return the tags, never null
     */
    public Set<String> getTags() {
        return Collections.unmodifiableSet(tags);
    }

    /**
     * Checks whether this entry has expired based on its per-key TTL or the global TTL.
     * Per-key TTL takes precedence over global TTL. If both are &lt;= 0, the entry never expires.
     *
     * @param globalTtlMillis the global TTL in milliseconds
     * @return {@code true} if the entry has expired
     */
    public boolean isExpired(long globalTtlMillis) {
        long effectiveTtl = (perKeyTtlMillis > 0) ? perKeyTtlMillis : globalTtlMillis;
        if (effectiveTtl <= 0) return false;
        return (System.currentTimeMillis() - createdAt) > effectiveTtl;
    }
}
