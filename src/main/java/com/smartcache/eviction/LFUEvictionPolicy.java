package com.smartcache.eviction;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.TreeMap;

/**
 * Least Frequently Used (LFU) eviction policy.
 *
 * <p>Tracks access frequency per key using a {@link HashMap}, and groups keys by frequency
 * in a {@link TreeMap} of {@link LinkedHashSet}s. The TreeMap keeps frequencies sorted,
 * and LinkedHashSet maintains insertion order within the same frequency for tie-breaking.</p>
 *
 * @param <K> the type of cache keys
 */
public class LFUEvictionPolicy<K> implements EvictionPolicy<K> {

    private final Map<K, Integer> keyFrequency;
    private final TreeMap<Integer, LinkedHashSet<K>> frequencyBuckets;

    /** Creates a new LFU eviction policy with empty tracking structures. */
    public LFUEvictionPolicy() {
        this.keyFrequency = new HashMap<>();
        this.frequencyBuckets = new TreeMap<>();
    }

    /**
     * {@inheritDoc}
     * <p>Increments the key's frequency and moves it from the old frequency bucket
     * to the new one. If the key is new, it starts at frequency 1.</p>
     */
    @Override
    public void keyAccessed(K key) {
        int oldFreq = keyFrequency.getOrDefault(key, 0);
        int newFreq = oldFreq + 1;
        keyFrequency.put(key, newFreq);

        if (oldFreq > 0) {
            LinkedHashSet<K> oldBucket = frequencyBuckets.get(oldFreq);
            oldBucket.remove(key);
            if (oldBucket.isEmpty()) frequencyBuckets.remove(oldFreq);
        }

        frequencyBuckets.computeIfAbsent(newFreq, k -> new LinkedHashSet<>()).add(key);
    }

    /**
     * {@inheritDoc}
     * <p>Removes and returns the first key from the lowest frequency bucket.
     * Ties are broken by insertion order (oldest entry in the bucket is evicted first).</p>
     */
    @Override
    public K evict() {
        if (frequencyBuckets.isEmpty()) return null;

        Map.Entry<Integer, LinkedHashSet<K>> lowest = frequencyBuckets.firstEntry();
        LinkedHashSet<K> bucket = lowest.getValue();
        K evictKey = bucket.iterator().next();

        bucket.remove(evictKey);
        if (bucket.isEmpty()) frequencyBuckets.remove(lowest.getKey());
        keyFrequency.remove(evictKey);

        return evictKey;
    }

    /** {@inheritDoc} */
    @Override
    public void remove(K key) {
        Integer freq = keyFrequency.remove(key);
        if (freq != null) {
            LinkedHashSet<K> bucket = frequencyBuckets.get(freq);
            if (bucket != null) {
                bucket.remove(key);
                if (bucket.isEmpty()) frequencyBuckets.remove(freq);
            }
        }
    }
}
