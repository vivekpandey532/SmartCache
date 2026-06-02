package com.smartcache.persistence;

import com.smartcache.core.CacheEntry;
import com.smartcache.exception.CacheException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

class CacheDeserializerTest {

    @Test
    void deserializesValidSnapshot(@TempDir Path tempDir) {
        String path = tempDir.resolve("test.json").toString();
        ConcurrentHashMap<String, CacheEntry<String>> store = new ConcurrentHashMap<>();
        store.put("key1", new CacheEntry<>("value1", -1, Set.of("tag1")));
        store.put("key2", new CacheEntry<>("value2"));
        CacheSerializer.serialize(store, 0, path);

        List<CacheDeserializer.RestoredEntry<String, String>> entries =
                CacheDeserializer.deserialize(path, 0);
        assertEquals(2, entries.size());
    }

    @Test
    void skipsExpiredEntriesDuringRestore(@TempDir Path tempDir) {
        String path = tempDir.resolve("test.json").toString();
        ConcurrentHashMap<String, CacheEntry<String>> store = new ConcurrentHashMap<>();

        CacheEntry<String> shortLived = new CacheEntry<>("gone", 500);
        store.put("short", shortLived);
        store.put("long", new CacheEntry<>("stays"));
        CacheSerializer.serialize(store, 0, path);

        // wait for short-lived to expire
        try { Thread.sleep(600); } catch (InterruptedException ignored) {}

        List<CacheDeserializer.RestoredEntry<String, String>> entries =
                CacheDeserializer.deserialize(path, 0);
        assertEquals(1, entries.size());
        assertEquals("long", entries.get(0).key());
    }

    @Test
    void preservesTagsInRestoredEntries(@TempDir Path tempDir) {
        String path = tempDir.resolve("test.json").toString();
        ConcurrentHashMap<String, CacheEntry<String>> store = new ConcurrentHashMap<>();
        store.put("key", new CacheEntry<>("val", -1, Set.of("tag1", "tag2")));
        CacheSerializer.serialize(store, 0, path);

        List<CacheDeserializer.RestoredEntry<String, String>> entries =
                CacheDeserializer.deserialize(path, 0);
        assertEquals(1, entries.size());
        assertTrue(entries.get(0).tags().containsAll(Set.of("tag1", "tag2")));
    }

    @Test
    void fileNotFoundThrows() {
        assertThrows(CacheException.class, () ->
                CacheDeserializer.deserialize("/nonexistent/file.json", 0));
    }

    @Test
    void corruptJsonThrows(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("corrupt.json");
        Files.writeString(path, "not valid json {{{");
        assertThrows(CacheException.class, () ->
                CacheDeserializer.deserialize(path.toString(), 0));
    }

    @Test
    void restoredEntryRecord() {
        CacheDeserializer.RestoredEntry<String, String> entry =
                new CacheDeserializer.RestoredEntry<>("k", "v", 1000L, 5000L, Set.of("t1"));
        assertEquals("k", entry.key());
        assertEquals("v", entry.value());
        assertEquals(1000L, entry.createdAt());
        assertEquals(5000L, entry.perKeyTtlMillis());
        assertEquals(Set.of("t1"), entry.tags());
    }
}
