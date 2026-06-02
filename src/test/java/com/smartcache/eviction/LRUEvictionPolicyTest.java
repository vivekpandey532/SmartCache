package com.smartcache.eviction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LRUEvictionPolicyTest {

    private LRUEvictionPolicy<String> policy;

    @BeforeEach
    void setUp() {
        policy = new LRUEvictionPolicy<>();
    }

    @Test
    void evictReturnsNullWhenEmpty() {
        assertNull(policy.evict());
    }

    @Test
    void evictsLeastRecentlyUsed() {
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.keyAccessed("c");
        assertEquals("a", policy.evict());
    }

    @Test
    void accessMovesKeyToMostRecent() {
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.keyAccessed("c");
        policy.keyAccessed("a"); // move "a" to most recent
        assertEquals("b", policy.evict());
    }

    @Test
    void removeKeyFromTracking() {
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.keyAccessed("c");
        policy.remove("a");
        assertEquals("b", policy.evict());
    }

    @Test
    void removeNonExistentKeyDoesNothing() {
        policy.keyAccessed("a");
        policy.remove("nonexistent");
        assertEquals("a", policy.evict());
    }

    @Test
    void evictOrder() {
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.keyAccessed("c");
        assertEquals("a", policy.evict());
        assertEquals("b", policy.evict());
        assertEquals("c", policy.evict());
        assertNull(policy.evict());
    }

    @Test
    void reAccessDoesNotDuplicate() {
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.keyAccessed("a"); // re-access
        assertEquals("b", policy.evict());
        assertEquals("a", policy.evict());
        assertNull(policy.evict());
    }
}
