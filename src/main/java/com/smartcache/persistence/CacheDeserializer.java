package com.smartcache.persistence;

import com.smartcache.exception.CacheException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Deserializes cache entries from a JSON snapshot file for restore operations.
 *
 * <p>Entries that have expired since the snapshot was taken are automatically skipped
 * by recalculating the remaining TTL based on the original {@code createdAt} timestamp.</p>
 *
 * @see CacheSerializer
 */
public class CacheDeserializer {

    private static final ObjectMapper mapper = new ObjectMapper();

    /**
     * Reads a JSON snapshot file and returns a list of restorable cache entries.
     * Entries whose TTL has elapsed since the snapshot are excluded.
     *
     * @param <K>             the type of cache keys
     * @param <V>             the type of cached values
     * @param filePath        the absolute path to the snapshot JSON file
     * @param globalTtlMillis the global TTL in milliseconds (used for entries without per-key TTL)
     * @return a list of {@link RestoredEntry} objects ready to be inserted into the cache
     * @throws CacheException if the file is not found or JSON parsing fails
     */
    public static <K, V> List<RestoredEntry<K, V>> deserialize(String filePath, long globalTtlMillis) {
        File file = new File(filePath);
        if (!file.exists()) {
            throw new CacheException("Snapshot file not found: " + filePath);
        }

        List<Map<String, Object>> rawEntries;
        try {
            rawEntries = mapper.readValue(file, new TypeReference<>() {});
        } catch (IOException e) {
            throw new CacheException("Failed to restore cache from: " + filePath, e);
        }

        long now = System.currentTimeMillis();
        List<RestoredEntry<K, V>> entries = new ArrayList<>();

        for (Map<String, Object> raw : rawEntries) {
            long createdAt = ((Number) raw.get("createdAt")).longValue();
            long perKeyTtlMillis = ((Number) raw.get("perKeyTtlMillis")).longValue();

            long effectiveTtl = (perKeyTtlMillis > 0) ? perKeyTtlMillis : globalTtlMillis;
            if (effectiveTtl > 0) {
                long elapsed = now - createdAt;
                if (elapsed >= effectiveTtl) continue;
            }

            @SuppressWarnings("unchecked")
            K key = (K) raw.get("key");
            @SuppressWarnings("unchecked")
            V value = (V) raw.get("value");
            @SuppressWarnings("unchecked")
            List<String> tagList = (List<String>) raw.getOrDefault("tags", Collections.emptyList());
            Set<String> tags = new HashSet<>(tagList);

            entries.add(new RestoredEntry<>(key, value, createdAt, perKeyTtlMillis, tags));
        }

        return entries;
    }

    /**
     * Holds a deserialized cache entry with its original metadata,
     * ready to be inserted back into the cache during restore.
     *
     * @param <K>             the type of the cache key
     * @param <V>             the type of the cached value
     * @param key             the cache key
     * @param value           the cached value
     * @param createdAt       the original creation timestamp in epoch millis
     * @param perKeyTtlMillis the per-key TTL in milliseconds, or -1 for global TTL
     * @param tags            the set of tags associated with the entry
     */
    public record RestoredEntry<K, V>(K key, V value, long createdAt, long perKeyTtlMillis, Set<String> tags) {}
}
