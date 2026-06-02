package com.smartcache.eviction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LFUEvictionPolicyTest {

    private LFUEvictionPolicy<String> policy;

    @BeforeEach
    void setUp() {
        policy = new LFUEvictionPolicy<>();
    }

    @Test
    void evictReturnsNullWhenEmpty() {
        assertNull(policy.evict());
    }

    @Test
    void evictsLeastFrequentlyUsed() {
        policy.keyAccessed("a"); // freq 1
        policy.keyAccessed("b"); // freq 1
        policy.keyAccessed("a"); // freq 2
        policy.keyAccessed("a"); // freq 3
        assertEquals("b", policy.evict()); // "b" has lowest freq
    }

    @Test
    void tieBreaksByInsertionOrder() {
        policy.keyAccessed("a"); // freq 1
        policy.keyAccessed("b"); // freq 1
        policy.keyAccessed("c"); // freq 1
        // all same frequency, "a" was first
        assertEquals("a", policy.evict());
    }

    @Test
    void removeKeyFromTracking() {
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.remove("a");
        assertEquals("b", policy.evict());
        assertNull(policy.evict());
    }

    @Test
    void removeNonExistentKeyDoesNothing() {
        policy.keyAccessed("a");
        policy.remove("nonexistent");
        assertEquals("a", policy.evict());
    }

    @Test
    void frequencyIncrements() {
        policy.keyAccessed("a"); // freq 1
        policy.keyAccessed("b"); // freq 1
        policy.keyAccessed("b"); // freq 2
        policy.keyAccessed("b"); // freq 3
        assertEquals("a", policy.evict()); // "a" has freq 1
    }

    @Test
    void evictAllInOrder() {
        policy.keyAccessed("a"); // freq 1
        policy.keyAccessed("b"); // freq 1
        policy.keyAccessed("a"); // freq 2
        assertEquals("b", policy.evict()); // freq 1
        assertEquals("a", policy.evict()); // freq 2
        assertNull(policy.evict());
    }
}
