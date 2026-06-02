package com.smartcache.eviction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FIFOEvictionPolicyTest {

    private FIFOEvictionPolicy<String> policy;

    @BeforeEach
    void setUp() {
        policy = new FIFOEvictionPolicy<>();
    }

    @Test
    void evictReturnsNullWhenEmpty() {
        assertNull(policy.evict());
    }

    @Test
    void evictsOldestInserted() {
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.keyAccessed("c");
        assertEquals("a", policy.evict());
    }

    @Test
    void reAccessDoesNotChangePosition() {
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.keyAccessed("a"); // re-access should NOT move "a"
        assertEquals("a", policy.evict()); // still oldest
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
    void evictAllInInsertionOrder() {
        policy.keyAccessed("a");
        policy.keyAccessed("b");
        policy.keyAccessed("c");
        assertEquals("a", policy.evict());
        assertEquals("b", policy.evict());
        assertEquals("c", policy.evict());
        assertNull(policy.evict());
    }
}
