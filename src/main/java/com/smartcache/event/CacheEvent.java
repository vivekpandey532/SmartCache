package com.smartcache.event;

/**
 * Enumeration of cache event types that can be subscribed to via the event bus.
 *
 * @see CacheEventListener
 * @see CacheEventBus
 */
public enum CacheEvent {

    /** Fired when a new entry is stored or an existing entry is updated. */
    PUT,

    /** Fired on every get() call, regardless of whether the key was found. */
    GET,

    /** Fired when a get() call finds a non-expired entry (cache hit). */
    HIT,

    /** Fired when a get() call does not find the key or the entry has expired (cache miss). */
    MISS,

    /** Fired when an entry is removed by the eviction policy to make room for a new entry. */
    EVICT,

    /** Fired when an entry is removed because its TTL has expired. */
    EXPIRE,

    /** Fired when an entry is explicitly removed via remove(). */
    REMOVE
}
