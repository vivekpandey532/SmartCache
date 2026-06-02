package com.smartcache.core;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CacheEntryTest {

    @Test
    void constructorWithValueOnly() {
        CacheEntry<String> entry = new CacheEntry<>("hello");
        assertEquals("hello", entry.getValue());
        assertEquals(-1, entry.getPerKeyTtlMillis());
        assertTrue(entry.getTags().isEmpty());
        assertEquals(0, entry.getAccessCount());
    }

    @Test
    void constructorWithPerKeyTtl() {
        CacheEntry<String> entry = new CacheEntry<>("hello", 5000);
        assertEquals(5000, entry.getPerKeyTtlMillis());
        assertTrue(entry.getTags().isEmpty());
    }

    @Test
    void constructorWithAllParams() {
        CacheEntry<String> entry = new CacheEntry<>("hello", 5000, Set.of("tag1", "tag2"));
        assertEquals("hello", entry.getValue());
        assertEquals(5000, entry.getPerKeyTtlMillis());
        assertEquals(2, entry.getTags().size());
        assertTrue(entry.getTags().containsAll(Set.of("tag1", "tag2")));
    }

    @Test
    void constructorWithNullTags() {
        CacheEntry<String> entry = new CacheEntry<>("hello", -1, null);
        assertNotNull(entry.getTags());
        assertTrue(entry.getTags().isEmpty());
    }

    @Test
    void defaultConstructor() {
        CacheEntry<String> entry = new CacheEntry<>();
        assertNull(entry.getValue());
    }

    @Test
    void setValue() {
        CacheEntry<String> entry = new CacheEntry<>("old");
        entry.setValue("new");
        assertEquals("new", entry.getValue());
    }

    @Test
    void recordAccess() {
        CacheEntry<String> entry = new CacheEntry<>("hello");
        long beforeAccess = entry.getLastAccessedAt();
        assertEquals(0, entry.getAccessCount());

        entry.recordAccess();
        assertEquals(1, entry.getAccessCount());
        assertTrue(entry.getLastAccessedAt() >= beforeAccess);

        entry.recordAccess();
        assertEquals(2, entry.getAccessCount());
    }

    @Test
    void createdAtIsSet() {
        long before = System.currentTimeMillis();
        CacheEntry<String> entry = new CacheEntry<>("hello");
        long after = System.currentTimeMillis();
        assertTrue(entry.getCreatedAt() >= before && entry.getCreatedAt() <= after);
    }

    @Test
    void setCreatedAt() {
        CacheEntry<String> entry = new CacheEntry<>("hello");
        entry.setCreatedAt(1000L);
        assertEquals(1000L, entry.getCreatedAt());
    }

    @Test
    void setPerKeyTtlMillis() {
        CacheEntry<String> entry = new CacheEntry<>("hello");
        entry.setPerKeyTtlMillis(3000);
        assertEquals(3000, entry.getPerKeyTtlMillis());
    }

    @Test
    void setTags() {
        CacheEntry<String> entry = new CacheEntry<>("hello");
        entry.setTags(Set.of("a", "b"));
        assertEquals(2, entry.getTags().size());

        entry.setTags(null);
        assertTrue(entry.getTags().isEmpty());
    }

    @Test
    void tagsAreUnmodifiable() {
        CacheEntry<String> entry = new CacheEntry<>("hello", -1, Set.of("tag1"));
        assertThrows(UnsupportedOperationException.class, () -> entry.getTags().add("tag2"));
    }

    @Test
    void isExpiredWithGlobalTtl() {
        CacheEntry<String> entry = new CacheEntry<>("hello");
        entry.setCreatedAt(System.currentTimeMillis() - 5000);
        assertTrue(entry.isExpired(3000));
        assertFalse(entry.isExpired(10000));
    }

    @Test
    void isExpiredWithPerKeyTtl() {
        CacheEntry<String> entry = new CacheEntry<>("hello", 2000);
        entry.setCreatedAt(System.currentTimeMillis() - 3000);
        assertTrue(entry.isExpired(60000)); // per-key TTL takes precedence
    }

    @Test
    void isExpiredWithNoTtl() {
        CacheEntry<String> entry = new CacheEntry<>("hello");
        entry.setCreatedAt(System.currentTimeMillis() - 999999);
        assertFalse(entry.isExpired(0));
        assertFalse(entry.isExpired(-1));
    }

    @Test
    void isExpiredPerKeyOverridesGlobal() {
        CacheEntry<String> entry = new CacheEntry<>("hello", 60000);
        entry.setCreatedAt(System.currentTimeMillis() - 5000);
        // global says expired (3s), but per-key says alive (60s)
        assertFalse(entry.isExpired(3000));
    }
}
