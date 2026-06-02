package com.smartcache.eviction;

/**
 * Enumeration of available eviction policy strategies.
 * Used by {@link com.smartcache.builder.CacheBuilder} to select the eviction policy at build time.
 */
public enum EvictionPolicyType {

    /** Least Recently Used — evicts the entry that has not been accessed for the longest time. */
    LRU,

    /** Least Frequently Used — evicts the entry with the fewest accesses. */
    LFU,

    /** First In First Out — evicts the oldest inserted entry regardless of access pattern. */
    FIFO,

    /** Adaptive — auto-switches between LRU and LFU based on observed hit-rate per evaluation window. */
    ADAPTIVE
}
