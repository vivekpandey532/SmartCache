package com.smartcache.eviction;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Adaptive eviction policy that auto-switches between LRU and LFU
 * based on observed hit-rate performance over a configurable evaluation window.
 *
 * <p>Internally maintains both an {@link LRUEvictionPolicy} and an {@link LFUEvictionPolicy}
 * as shadow policies. Both track all key accesses simultaneously. Every {@code windowSize}
 * operations, the policy compares hit counters and switches the active policy to the one
 * with the higher hit rate.</p>
 *
 * <p>Thread safety: uses {@link AtomicInteger} and {@link AtomicLong} for counters,
 * and {@code volatile} for the active policy flag.</p>
 *
 * @param <K> the type of cache keys
 */
public class AdaptiveEvictionPolicy<K> implements EvictionPolicy<K> {

    private final LRUEvictionPolicy<K> lruPolicy;
    private final LFUEvictionPolicy<K> lfuPolicy;
    private volatile boolean lruActive;
    private final int windowSize;
    private final AtomicInteger operationCount;
    private final AtomicLong lruHits;
    private final AtomicLong lfuHits;

    /**
     * Creates an adaptive eviction policy that evaluates every {@code windowSize} operations.
     *
     * @param windowSize the number of operations between each policy evaluation
     */
    public AdaptiveEvictionPolicy(int windowSize) {
        this.lruPolicy = new LRUEvictionPolicy<>();
        this.lfuPolicy = new LFUEvictionPolicy<>();
        this.lruActive = true;
        this.windowSize = windowSize;
        this.operationCount = new AtomicInteger(0);
        this.lruHits = new AtomicLong(0);
        this.lfuHits = new AtomicLong(0);
    }

    /**
     * {@inheritDoc}
     * <p>Notifies both shadow policies and increments the operation counter.
     * Triggers policy evaluation when the window size is reached.</p>
     */
    @Override
    public void keyAccessed(K key) {
        lruPolicy.keyAccessed(key);
        lfuPolicy.keyAccessed(key);

        if (operationCount.incrementAndGet() >= windowSize) {
            evaluateAndSwitch();
        }
    }

    /**
     * {@inheritDoc}
     * <p>Delegates eviction to the currently active policy (LRU or LFU).
     * The evicted key is also removed from the inactive shadow policy.</p>
     */
    @Override
    public K evict() {
        K key;
        if (lruActive) {
            key = lruPolicy.evict();
            if (key != null) lfuPolicy.remove(key);
        } else {
            key = lfuPolicy.evict();
            if (key != null) lruPolicy.remove(key);
        }
        return key;
    }

    /**
     * {@inheritDoc}
     * <p>Removes the key from both shadow policies.</p>
     */
    @Override
    public void remove(K key) {
        lruPolicy.remove(key);
        lfuPolicy.remove(key);
    }

    /**
     * Records a hit observation for the shadow policies.
     * Used externally to feed hit data into the adaptive evaluation.
     *
     * @param wouldLruHit true if LRU would have produced a hit
     * @param wouldLfuHit true if LFU would have produced a hit
     */
    public void recordHit(boolean wouldLruHit, boolean wouldLfuHit) {
        if (wouldLruHit) lruHits.incrementAndGet();
        if (wouldLfuHit) lfuHits.incrementAndGet();
    }

    /**
     * Returns whether LRU is the currently active eviction strategy.
     *
     * @return {@code true} if LRU is active, {@code false} if LFU is active
     */
    public boolean isLruActive() {
        return lruActive;
    }

    /**
     * Returns the name of the currently active eviction strategy.
     *
     * @return "LRU" or "LFU"
     */
    public String getActivePolicy() {
        return lruActive ? "LRU" : "LFU";
    }

    /**
     * Compares LRU and LFU hit counters, switches to the winner, and resets counters
     * for the next evaluation window.
     */
    private void evaluateAndSwitch() {
        long lru = lruHits.getAndSet(0);
        long lfu = lfuHits.getAndSet(0);
        operationCount.set(0);

        if (lfu > lru) {
            lruActive = false;
        } else {
            lruActive = true;
        }
    }
}
