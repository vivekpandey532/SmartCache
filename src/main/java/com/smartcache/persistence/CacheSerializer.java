package com.smartcache.persistence;

import com.smartcache.core.CacheEntry;
import com.smartcache.exception.CacheException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Serializes cache entries to a JSON file for snapshot persistence.
 *
 * <p>Expired entries are excluded from the snapshot. The output is a pretty-printed
 * JSON array where each element contains the key, value, createdAt timestamp,
 * per-key TTL, and tags.</p>
 *
 * @see CacheDeserializer
 */
public class CacheSerializer {

    private static final ObjectMapper mapper = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    /**
     * Serializes all non-expired cache entries to a JSON file.
     *
     * @param <K>             the type of cache keys
     * @param <V>             the type of cached values
     * @param store           the cache store to serialize
     * @param globalTtlMillis the global TTL in milliseconds (used to check expiry)
     * @param filePath        the absolute path to the output JSON file
     * @throws CacheException if serialization or file writing fails
     */
    public static <K, V> void serialize(ConcurrentHashMap<K, CacheEntry<V>> store,
                                         long globalTtlMillis, String filePath) {
        List<Map<String, Object>> entries = new ArrayList<>();

        for (Map.Entry<K, CacheEntry<V>> entry : store.entrySet()) {
            CacheEntry<V> cacheEntry = entry.getValue();
            if (cacheEntry.isExpired(globalTtlMillis)) continue;

            Map<String, Object> entryMap = new HashMap<>();
            entryMap.put("key", entry.getKey());
            entryMap.put("value", cacheEntry.getValue());
            entryMap.put("createdAt", cacheEntry.getCreatedAt());
            entryMap.put("perKeyTtlMillis", cacheEntry.getPerKeyTtlMillis());
            entryMap.put("tags", cacheEntry.getTags());
            entries.add(entryMap);
        }

        try {
            mapper.writeValue(new File(filePath), entries);
        } catch (IOException e) {
            throw new CacheException("Failed to snapshot cache to: " + filePath, e);
        }
    }
}
