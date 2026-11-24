package com.shadowman.inventory.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public class InMemoryStockRepositoryTest {

    private final InMemoryStockRepository repository =
            new InMemoryStockRepository(Collections.singletonMap("SKU-1", 10));

    @Test
    public void reserveReducesAvailable() {
        assertTrue(repository.reserve("SKU-1", 4).isPresent());
        assertEquals(6, repository.available("SKU-1"));
    }

    @Test
    public void releaseRestoresAvailable() {
        String reservationId = repository.reserve("SKU-1", 4).get();

        assertTrue(repository.release(reservationId));
        assertEquals(10, repository.available("SKU-1"));
        assertFalse("a reservation can be released once", repository.release(reservationId));
        assertEquals(10, repository.available("SKU-1"));
    }

    @Test
    public void overReserveIsRefused() {
        assertEquals(Optional.empty(), repository.reserve("SKU-1", 11));
        assertEquals(Optional.empty(), repository.reserve("NO-SUCH-SKU", 1));
        assertEquals(10, repository.available("SKU-1"));
    }

    @Test
    public void concurrentReservesNeverOversell() throws Exception {
        int threads = 32;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger granted = new AtomicInteger();
        try {
            for (int i = 0; i < threads; i++) {
                pool.execute(() -> {
                    try {
                        start.await();
                        if (repository.reserve("SKU-1", 1).isPresent()) {
                            granted.incrementAndGet();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        done.countDown();
                    }
                });
            }
            start.countDown();
            assertTrue(done.await(10, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
        assertEquals(10, granted.get());
        assertEquals(0, repository.available("SKU-1"));
    }
}
