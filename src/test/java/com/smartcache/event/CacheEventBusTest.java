package com.smartcache.event;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CacheEventBusTest {

    private CacheEventBus<String, String> eventBus;

    @BeforeEach
    void setUp() {
        eventBus = new CacheEventBus<>();
    }

    @AfterEach
    void tearDown() {
        eventBus.shutdown();
    }

    @Test
    void subscribedListenerReceivesEvent() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> receivedKey = new AtomicReference<>();

        eventBus.subscribe(CacheEvent.HIT, (key, value) -> {
            receivedKey.set(key);
            latch.countDown();
        });

        eventBus.publish(CacheEvent.HIT, "myKey", "myValue");
        assertTrue(latch.await(2, TimeUnit.SECONDS));
        assertEquals("myKey", receivedKey.get());
    }

    @Test
    void multipleListenersOnSameEvent() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(2);
        AtomicInteger count = new AtomicInteger(0);

        eventBus.subscribe(CacheEvent.PUT, (k, v) -> { count.incrementAndGet(); latch.countDown(); });
        eventBus.subscribe(CacheEvent.PUT, (k, v) -> { count.incrementAndGet(); latch.countDown(); });

        eventBus.publish(CacheEvent.PUT, "key", "val");
        assertTrue(latch.await(2, TimeUnit.SECONDS));
        assertEquals(2, count.get());
    }

    @Test
    void listenerOnDifferentEventDoesNotFire() throws InterruptedException {
        AtomicInteger count = new AtomicInteger(0);

        eventBus.subscribe(CacheEvent.HIT, (k, v) -> count.incrementAndGet());
        eventBus.publish(CacheEvent.MISS, "key", null);

        Thread.sleep(200);
        assertEquals(0, count.get());
    }

    @Test
    void listenerExceptionDoesNotBreakOtherListeners() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger count = new AtomicInteger(0);

        eventBus.subscribe(CacheEvent.PUT, (k, v) -> { throw new RuntimeException("boom"); });
        eventBus.subscribe(CacheEvent.PUT, (k, v) -> { count.incrementAndGet(); latch.countDown(); });

        eventBus.publish(CacheEvent.PUT, "key", "val");
        assertTrue(latch.await(2, TimeUnit.SECONDS));
        assertEquals(1, count.get());
    }

    @Test
    void publishWithNoListenersDoesNotThrow() {
        assertDoesNotThrow(() -> eventBus.publish(CacheEvent.EVICT, "key", "val"));
    }

    @Test
    void nullValueInEvent() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> receivedValue = new AtomicReference<>("notNull");

        eventBus.subscribe(CacheEvent.MISS, (k, v) -> {
            receivedValue.set(v);
            latch.countDown();
        });

        eventBus.publish(CacheEvent.MISS, "key", null);
        assertTrue(latch.await(2, TimeUnit.SECONDS));
        assertNull(receivedValue.get());
    }
}
