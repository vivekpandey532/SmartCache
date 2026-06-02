package com.smartcache.event;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Asynchronous event dispatcher for cache operations.
 *
 * <p>Manages subscriptions of {@link CacheEventListener}s to {@link CacheEvent} types
 * and dispatches events asynchronously via a single daemon thread. Listener exceptions
 * are caught and swallowed to prevent cache operations from being disrupted.</p>
 *
 * <p>Thread-safe: uses {@link ConcurrentHashMap} for subscriptions and
 * {@link CopyOnWriteArrayList} for safe iteration during dispatch.</p>
 *
 * @param <K> the type of cache keys
 * @param <V> the type of cached values
 */
public class CacheEventBus<K, V> {

    private final ConcurrentHashMap<CacheEvent, List<CacheEventListener<K, V>>> listeners;
    private final ExecutorService executor;

    /** Creates a new event bus with a single daemon thread for async dispatch. */
    public CacheEventBus() {
        this.listeners = new ConcurrentHashMap<>();
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "cache-event-bus");
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Registers a listener for the specified event type.
     *
     * @param event    the event type to subscribe to
     * @param listener the listener to invoke when the event occurs
     */
    public void subscribe(CacheEvent event, CacheEventListener<K, V> listener) {
        listeners.computeIfAbsent(event, e -> new CopyOnWriteArrayList<>()).add(listener);
    }

    /**
     * Publishes an event to all registered listeners for the given event type.
     * Listeners are invoked asynchronously on the event bus thread.
     * If a listener throws an exception, it is caught and ignored.
     *
     * @param event the event type
     * @param key   the key involved in the event
     * @param value the value involved in the event, or {@code null}
     */
    public void publish(CacheEvent event, K key, V value) {
        List<CacheEventListener<K, V>> eventListeners = listeners.get(event);
        if (eventListeners == null || eventListeners.isEmpty()) return;

        executor.submit(() -> {
            for (CacheEventListener<K, V> listener : eventListeners) {
                try {
                    listener.onEvent(key, value);
                } catch (Exception ignored) {
                }
            }
        });
    }

    /**
     * Shuts down the event bus executor. No further events will be dispatched after this call.
     */
    public void shutdown() {
        executor.shutdown();
    }
}
