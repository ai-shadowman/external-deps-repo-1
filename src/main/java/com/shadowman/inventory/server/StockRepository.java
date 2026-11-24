package com.shadowman.inventory.server;

import java.util.Optional;

/** Stock levels and the reservations held against them. */
public interface StockRepository {

    /** Units available to reserve; 0 for an unknown sku. */
    int available(String sku);

    /** Holds {@code quantity} units and returns the reservation id, or empty if there is not enough stock. */
    Optional<String> reserve(String sku, int quantity);

    /** Returns the held units to stock; false if the reservation is unknown or already released. */
    boolean release(String reservationId);
}
