package com.smartcache.eviction;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AdaptiveEvictionPolicyTest {

    @Test
    void startsWithLruActive() {
        AdaptiveEvictionPolicy<String> policy = new AdaptiveEvictionPolicy<>(10);
        assertTrue(policy.isLruActive());
        assertEquals("LRU", policy.getActivePolicy());
    }

    @Test
    void bothPoliciesTrackAccesses() {
        AdaptiveEvictionPolicy<String> policy = new AdaptiveEvictionPolicy<>(100);
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.keyAccessed("c");
        // evict should work regardless of active policy
        assertNotNull(policy.evict());
    }

    @Test
    void evictDelegatesToActivePolicy() {
        AdaptiveEvictionPolicy<String> policy = new AdaptiveEvictionPolicy<>(100);
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.keyAccessed("a"); // LRU: "b" is LRU; LFU: "b" has freq 1
        // both would evict "b" in this case
        assertEquals("b", policy.evict());
    }

    @Test
    void removeFromBothPolicies() {
        AdaptiveEvictionPolicy<String> policy = new AdaptiveEvictionPolicy<>(100);
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.remove("a");
        assertEquals("b", policy.evict());
        assertNull(policy.evict());
    }

    @Test
    void evaluateAndSwitchAfterWindowSize() {
        AdaptiveEvictionPolicy<String> policy = new AdaptiveEvictionPolicy<>(5);
        // record more LFU hits than LRU hits
        policy.recordHit(false, true);
        policy.recordHit(false, true);
        policy.recordHit(true, false);

        // trigger evaluation by reaching window size
        for (int i = 0; i < 5; i++) {
            policy.keyAccessed("key" + i);
        }
        assertFalse(policy.isLruActive()); // LFU should win
        assertEquals("LFU", policy.getActivePolicy());
    }

    @Test
    void switchesBackToLruWhenLruWins() {
        AdaptiveEvictionPolicy<String> policy = new AdaptiveEvictionPolicy<>(5);
        // first window: LFU wins
        policy.recordHit(false, true);
        policy.recordHit(false, true);
        for (int i = 0; i < 5; i++) policy.keyAccessed("k" + i);
        assertFalse(policy.isLruActive());

        // second window: LRU wins
        policy.recordHit(true, false);
        policy.recordHit(true, false);
        for (int i = 5; i < 10; i++) policy.keyAccessed("k" + i);
        assertTrue(policy.isLruActive());
    }

    @Test
    void evictReturnsNullWhenEmpty() {
        AdaptiveEvictionPolicy<String> policy = new AdaptiveEvictionPolicy<>(10);
        assertNull(policy.evict());
    }

    @Test
    void evictDelegatesToLfuWhenLfuActive() {
        AdaptiveEvictionPolicy<String> policy = new AdaptiveEvictionPolicy<>(5);
        // switch to LFU
        policy.recordHit(false, true);
        policy.recordHit(false, true);
        for (int i = 0; i < 5; i++) policy.keyAccessed("k" + i);
        assertFalse(policy.isLruActive());

        // evict all existing keys from window setup
        while (policy.evict() != null) {}

        // now add fresh keys and evict via LFU path
        policy.keyAccessed("x");
        policy.keyAccessed("y");
        policy.keyAccessed("x"); // x has higher freq
        // LFU evicts "y" (lower freq)
        assertEquals("y", policy.evict());
    }

    @Test
    void evictReturnsNullWhenLfuActiveAndEmpty() {
        AdaptiveEvictionPolicy<String> policy = new AdaptiveEvictionPolicy<>(3);
        // switch to LFU
        policy.recordHit(false, true);
        for (int i = 0; i < 3; i++) policy.keyAccessed("k" + i);
        // evict all
        while (policy.evict() != null) {}
        assertNull(policy.evict());
    }

    @Test
    void tiedHitsKeepsLru() {
        AdaptiveEvictionPolicy<String> policy = new AdaptiveEvictionPolicy<>(5);
        // equal hits — LRU should remain active (lfu > lru is false)
        policy.recordHit(true, true);
        for (int i = 0; i < 5; i++) policy.keyAccessed("k" + i);
        assertTrue(policy.isLruActive());
    }
}
