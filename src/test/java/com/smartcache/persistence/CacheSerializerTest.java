package com.smartcache.persistence;

import com.smartcache.core.CacheEntry;
import com.smartcache.exception.CacheException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

class CacheSerializerTest {

    @Test
    void serializesEntriesToJsonFile(@TempDir Path tempDir) {
        String path = tempDir.resolve("test.json").toString();
        ConcurrentHashMap<String, CacheEntry<String>> store = new ConcurrentHashMap<>();
        store.put("key1", new CacheEntry<>("value1"));
        store.put("key2", new CacheEntry<>("value2", 5000, Set.of("tag1")));

        CacheSerializer.serialize(store, 0, path);
        assertTrue(new File(path).exists());
        assertTrue(new File(path).length() > 0);
    }

    @Test
    void skipsExpiredEntries(@TempDir Path tempDir) {
        String path = tempDir.resolve("test.json").toString();
        ConcurrentHashMap<String, CacheEntry<String>> store = new ConcurrentHashMap<>();

        CacheEntry<String> expired = new CacheEntry<>("gone", 1000);
        expired.setCreatedAt(System.currentTimeMillis() - 5000);
        store.put("expired", expired);
        store.put("alive", new CacheEntry<>("here"));

        CacheSerializer.serialize(store, 0, path);

        List<CacheDeserializer.RestoredEntry<String, String>> entries =
                CacheDeserializer.deserialize(path, 0);
        assertEquals(1, entries.size());
        assertEquals("alive", entries.get(0).key());
    }

    @Test
    void serializeToInvalidPathThrows() {
        ConcurrentHashMap<String, CacheEntry<String>> store = new ConcurrentHashMap<>();
        assertThrows(CacheException.class, () ->
                CacheSerializer.serialize(store, 0, "/nonexistent/dir/file.json"));
    }
}
