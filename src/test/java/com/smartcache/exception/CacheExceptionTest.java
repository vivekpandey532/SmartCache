package com.smartcache.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CacheExceptionTest {

    @Test
    void constructorWithMessage() {
        CacheException ex = new CacheException("test error");
        assertEquals("test error", ex.getMessage());
        assertNull(ex.getCause());
    }

    @Test
    void constructorWithMessageAndCause() {
        RuntimeException cause = new RuntimeException("root cause");
        CacheException ex = new CacheException("test error", cause);
        assertEquals("test error", ex.getMessage());
        assertEquals(cause, ex.getCause());
    }

    @Test
    void isRuntimeException() {
        CacheException ex = new CacheException("test");
        assertInstanceOf(RuntimeException.class, ex);
    }
}
