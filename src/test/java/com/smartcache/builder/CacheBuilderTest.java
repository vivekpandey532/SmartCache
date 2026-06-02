package com.smartcache.builder;

import com.smartcache.core.Cache;
import com.smartcache.eviction.EvictionPolicyType;
import com.smartcache.exception.CacheException;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class CacheBuilderTest {

    @Test
    void buildWithDefaults() {
        Cache<String, String> cache = new CacheBuilder<String, String>().build();
        assertNotNull(cache);
        assertEquals(0, cache.size());
    }

    @Test
    void buildWithCustomMaxSize() {
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(3)
                .build();
        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");
        cache.put("d", "4"); // triggers eviction
        assertEquals(3, cache.size());
    }

    @Test
    void buildWithTtl() {
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(10)
                .ttl(1, TimeUnit.SECONDS)
                .build();
        assertNotNull(cache);
    }

    @Test
    void buildWithLRU() {
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(10)
                .evictionPolicy(EvictionPolicyType.LRU)
                .build();
        assertNotNull(cache);
    }

    @Test
    void buildWithLFU() {
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(10)
                .evictionPolicy(EvictionPolicyType.LFU)
                .build();
        assertNotNull(cache);
    }

    @Test
    void buildWithFIFO() {
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(10)
                .evictionPolicy(EvictionPolicyType.FIFO)
                .build();
        assertNotNull(cache);
    }

    @Test
    void buildWithAdaptive() {
        Cache<String, String> cache = new CacheBuilder<String, String>()
                .maxSize(10)
                .evictionPolicy(EvictionPolicyType.ADAPTIVE)
                .adaptiveWindowSize(50)
                .build();
        assertNotNull(cache);
    }

    @Test
    void buildWithZeroMaxSizeThrows() {
        assertThrows(CacheException.class, () ->
                new CacheBuilder<String, String>().maxSize(0).build());
    }

    @Test
    void buildWithNegativeMaxSizeThrows() {
        assertThrows(CacheException.class, () ->
                new CacheBuilder<String, String>().maxSize(-1).build());
    }

    @Test
    void buildWithNegativeTtlThrows() {
        assertThrows(CacheException.class, () ->
                new CacheBuilder<String, String>().ttl(-1, TimeUnit.SECONDS).build());
    }
}
