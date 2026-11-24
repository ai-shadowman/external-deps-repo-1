package com.shadowman.inventory.client;

import com.shadowman.inventory.model.Reservation;
import com.shadowman.inventory.proto.InventoryServiceGrpc;
import com.shadowman.inventory.proto.ReleaseRequest;
import com.shadowman.inventory.proto.ReserveReply;
import com.shadowman.inventory.proto.ReserveRequest;
import com.shadowman.inventory.proto.StockRequest;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Blocking client for the inventory gRPC service. Every call carries the configured deadline.
 * UNAVAILABLE and DEADLINE_EXCEEDED surface as {@link InventoryUnavailableException}; any other
 * failure propagates as the original {@link StatusRuntimeException}.
 */
public class InventoryClient implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(InventoryClient.class);

    private final ManagedChannel channel;
    private final InventoryServiceGrpc.InventoryServiceBlockingStub stub;
    private final long deadlineMillis;

    /** Connects over TLS. */
    public InventoryClient(String host, int port, long deadlineMillis) {
        this(host, port, deadlineMillis, false);
    }

    /** Connects over TLS unless {@code plaintext} is set explicitly. */
    public InventoryClient(String host, int port, long deadlineMillis, boolean plaintext) {
        this(openChannel(host, port, plaintext), deadlineMillis);
    }

    public InventoryClient(ManagedChannel channel, long deadlineMillis) {
        if (deadlineMillis <= 0) {
            throw new IllegalArgumentException("deadlineMillis must be positive, was " + deadlineMillis);
        }
        this.channel = channel;
        this.stub = InventoryServiceGrpc.newBlockingStub(channel);
        this.deadlineMillis = deadlineMillis;
    }

    public int checkStock(String sku) {
        return call(() -> stub().checkStock(StockRequest.newBuilder().setSku(sku).build())).getAvailable();
    }

    public Reservation reserve(String orderId, String sku, int quantity) {
        ReserveReply reply = call(() -> stub().reserveStock(ReserveRequest.newBuilder()
                .setOrderId(orderId)
                .setSku(sku)
                .setQuantity(quantity)
                .build()));
        return new Reservation(reply.getReserved(), reply.getReservationId(), reply.getReason());
    }

    public boolean release(String reservationId) {
        return call(() -> stub().releaseStock(
                ReleaseRequest.newBuilder().setReservationId(reservationId).build())).getReleased();
    }

    @Override
    public void close() {
        channel.shutdown();
        try {
            if (!channel.awaitTermination(5, TimeUnit.SECONDS)) {
                channel.shutdownNow();
            }
        } catch (InterruptedException e) {
            channel.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private InventoryServiceGrpc.InventoryServiceBlockingStub stub() {
        return stub.withDeadlineAfter(deadlineMillis, TimeUnit.MILLISECONDS);
    }

    private static <T> T call(Supplier<T> rpc) {
        try {
            return rpc.get();
        } catch (StatusRuntimeException e) {
            Status.Code code = e.getStatus().getCode();
            if (code == Status.Code.UNAVAILABLE || code == Status.Code.DEADLINE_EXCEEDED) {
                log.warn("inventory service unavailable: {}", e.getStatus());
                throw new InventoryUnavailableException("inventory service unavailable: " + code, e);
            }
            throw e;
        }
    }

    private static ManagedChannel openChannel(String host, int port, boolean plaintext) {
        ManagedChannelBuilder<?> builder = ManagedChannelBuilder.forAddress(host, port);
        if (plaintext) {
            builder.usePlaintext();
        } else {
            builder.useTransportSecurity();
        }
        return builder.build();
    }
}
