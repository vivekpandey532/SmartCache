package com.smartcache.exception;

/**
 * Unchecked exception thrown by cache operations when an error occurs.
 *
 * <p>Common causes include:</p>
 * <ul>
 *   <li>Null key or value passed to cache operations</li>
 *   <li>Invalid builder configuration (e.g., maxSize &lt;= 0)</li>
 *   <li>Snapshot/restore I/O failures</li>
 *   <li>Corrupt or missing snapshot files</li>
 * </ul>
 */
public class CacheException extends RuntimeException {

    /**
     * Creates a cache exception with the specified message.
     *
     * @param message the detail message
     */
    public CacheException(String message) {
        super(message);
    }

    /**
     * Creates a cache exception with the specified message and cause.
     *
     * @param message the detail message
     * @param cause   the underlying cause
     */
    public CacheException(String message, Throwable cause) {
        super(message, cause);
    }
}
