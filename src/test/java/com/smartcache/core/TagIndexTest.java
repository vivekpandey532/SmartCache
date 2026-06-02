package com.smartcache.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TagIndexTest {

    private TagIndex<String> tagIndex;

    @BeforeEach
    void setUp() {
        tagIndex = new TagIndex<>();
    }

    @Test
    void addTagsRegistersKeyUnderEachTag() {
        tagIndex.addTags("key1", Set.of("tag1", "tag2"));
        assertTrue(tagIndex.getKeysByTag("tag1").contains("key1"));
        assertTrue(tagIndex.getKeysByTag("tag2").contains("key1"));
    }

    @Test
    void addTagsWithNullOrEmpty() {
        tagIndex.addTags("key1", null);
        tagIndex.addTags("key1", Set.of());
        assertTrue(tagIndex.getKeysByTag("tag1").isEmpty());
    }

    @Test
    void multipleKeysUnderSameTag() {
        tagIndex.addTags("key1", Set.of("shared"));
        tagIndex.addTags("key2", Set.of("shared"));
        assertEquals(2, tagIndex.getKeysByTag("shared").size());
    }

    @Test
    void removeKeyFromTags() {
        tagIndex.addTags("key1", Set.of("tag1", "tag2"));
        tagIndex.removeKey("key1", Set.of("tag1", "tag2"));
        assertTrue(tagIndex.getKeysByTag("tag1").isEmpty());
        assertTrue(tagIndex.getKeysByTag("tag2").isEmpty());
    }

    @Test
    void removeKeyWithNullOrEmpty() {
        tagIndex.addTags("key1", Set.of("tag1"));
        tagIndex.removeKey("key1", null);
        tagIndex.removeKey("key1", Set.of());
        assertEquals(1, tagIndex.getKeysByTag("tag1").size());
    }

    @Test
    void removeKeyDoesNotAffectOtherKeys() {
        tagIndex.addTags("key1", Set.of("shared"));
        tagIndex.addTags("key2", Set.of("shared"));
        tagIndex.removeKey("key1", Set.of("shared"));
        assertEquals(1, tagIndex.getKeysByTag("shared").size());
        assertTrue(tagIndex.getKeysByTag("shared").contains("key2"));
    }

    @Test
    void getKeysByTagReturnsUnmodifiable() {
        tagIndex.addTags("key1", Set.of("tag1"));
        assertThrows(UnsupportedOperationException.class,
                () -> tagIndex.getKeysByTag("tag1").add("key2"));
    }

    @Test
    void getKeysByTagReturnsEmptyForUnknownTag() {
        assertTrue(tagIndex.getKeysByTag("unknown").isEmpty());
    }

    @Test
    void invalidateTagReturnsAndRemovesAllKeys() {
        tagIndex.addTags("key1", Set.of("tag1"));
        tagIndex.addTags("key2", Set.of("tag1"));
        Set<String> invalidated = tagIndex.invalidateTag("tag1");
        assertEquals(2, invalidated.size());
        assertTrue(tagIndex.getKeysByTag("tag1").isEmpty());
    }

    @Test
    void invalidateTagReturnsEmptyForUnknownTag() {
        assertTrue(tagIndex.invalidateTag("unknown").isEmpty());
    }

    @Test
    void clearRemovesEverything() {
        tagIndex.addTags("key1", Set.of("tag1", "tag2"));
        tagIndex.addTags("key2", Set.of("tag1"));
        tagIndex.clear();
        assertTrue(tagIndex.getKeysByTag("tag1").isEmpty());
        assertTrue(tagIndex.getKeysByTag("tag2").isEmpty());
    }
}
