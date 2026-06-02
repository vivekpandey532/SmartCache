package com.smartcache.eviction;

import java.util.HashSet;
import java.util.LinkedList;
import java.util.Set;

/**
 * First In First Out (FIFO) eviction policy.
 *
 * <p>Evicts the oldest inserted entry regardless of access pattern.
 * Uses a {@link LinkedList} for insertion order and a {@link HashSet} for O(1) duplicate checks.</p>
 *
 * <p>Re-accessing an existing key does NOT change its position in the queue — this is
 * the key difference from LRU.</p>
 *
 * @param <K> the type of cache keys
 */
public class FIFOEvictionPolicy<K> implements EvictionPolicy<K> {

    private final LinkedList<K> queue;
    private final Set<K> keys;

    /** Creates a new FIFO eviction policy with empty tracking structures. */
    public FIFOEvictionPolicy() {
        this.queue = new LinkedList<>();
        this.keys = new HashSet<>();
    }

    /**
     * {@inheritDoc}
     * <p>Adds the key to the tail of the queue only if it is new.
     * Re-access of an existing key is ignored (FIFO semantics).</p>
     */
    @Override
    public void keyAccessed(K key) {
        if (!keys.contains(key)) {
            queue.addLast(key);
            keys.add(key);
        }
    }

    /**
     * {@inheritDoc}
     * <p>Removes and returns the key at the head of the queue (oldest inserted).</p>
     */
    @Override
    public K evict() {
        if (queue.isEmpty()) return null;
        K evictKey = queue.pollFirst();
        keys.remove(evictKey);
        return evictKey;
    }

    /** {@inheritDoc} */
    @Override
    public void remove(K key) {
        if (keys.remove(key)) {
            queue.remove(key);
        }
    }
}
