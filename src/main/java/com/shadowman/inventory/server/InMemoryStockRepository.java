package com.shadowman.inventory.server;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Thread-safe in-memory stock; every method locks the whole repository, so a reserve never oversells. */
public class InMemoryStockRepository implements StockRepository {

    private final Map<String, Integer> stock;
    private final Map<String, Held> reservations = new HashMap<>();

    public InMemoryStockRepository(Map<String, Integer> initialStock) {
        this.stock = new HashMap<>(initialStock);
    }

    @Override
    public synchronized int available(String sku) {
        return stock.getOrDefault(sku, 0);
    }

    @Override
    public synchronized Optional<String> reserve(String sku, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity must be at least 1, was " + quantity);
        }
        int available = available(sku);
        if (quantity > available) {
            return Optional.empty();
        }
        stock.put(sku, available - quantity);
        String reservationId = UUID.randomUUID().toString();
        reservations.put(reservationId, new Held(sku, quantity));
        return Optional.of(reservationId);
    }

    @Override
    public synchronized boolean release(String reservationId) {
        Held held = reservations.remove(reservationId);
        if (held == null) {
            return false;
        }
        stock.merge(held.sku, held.quantity, Integer::sum);
        return true;
    }

    private static final class Held {
        final String sku;
        final int quantity;

        Held(String sku, int quantity) {
            this.sku = sku;
            this.quantity = quantity;
        }
    }
}
