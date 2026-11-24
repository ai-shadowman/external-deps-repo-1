package com.shadowman.inventory.client;

import io.grpc.StatusRuntimeException;

/** The inventory service could not be reached or did not answer within the deadline. */
public class InventoryUnavailableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InventoryUnavailableException(String message, StatusRuntimeException cause) {
        super(message, cause);
    }
}
