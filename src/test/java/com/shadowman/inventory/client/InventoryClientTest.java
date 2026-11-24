package com.shadowman.inventory.client;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.shadowman.inventory.model.Reservation;
import com.shadowman.inventory.proto.InventoryServiceGrpc;
import com.shadowman.inventory.proto.StockReply;
import com.shadowman.inventory.proto.StockRequest;
import com.shadowman.inventory.server.InMemoryStockRepository;
import com.shadowman.inventory.server.InventoryServiceImpl;
import io.grpc.BindableService;
import io.grpc.Context;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import io.grpc.testing.GrpcCleanupRule;
import java.util.Collections;
import org.junit.Rule;
import org.junit.Test;

public class InventoryClientTest {

    @Rule
    public final GrpcCleanupRule grpcCleanup = new GrpcCleanupRule();

    @Test
    public void roundTripsAllThreeCalls() throws Exception {
        InventoryClient client = new InventoryClient(serve(new InventoryServiceImpl(
                new InMemoryStockRepository(Collections.singletonMap("SKU-1", 5)))), 5000);

        assertEquals(5, client.checkStock("SKU-1"));

        Reservation reservation = client.reserve("order-1", "SKU-1", 2);
        assertTrue(reservation.isReserved());
        assertFalse(reservation.getReservationId().isEmpty());
        assertEquals(3, client.checkStock("SKU-1"));

        Reservation refused = client.reserve("order-1", "SKU-1", 4);
        assertFalse(refused.isReserved());
        assertFalse(refused.getReason().isEmpty());

        assertTrue(client.release(reservation.getReservationId()));
        assertFalse(client.release(reservation.getReservationId()));
        assertEquals(5, client.checkStock("SKU-1"));
    }

    @Test
    public void invalidArgumentIsNotReportedAsUnavailable() throws Exception {
        InventoryClient client = new InventoryClient(serve(new InventoryServiceImpl(
                new InMemoryStockRepository(Collections.singletonMap("SKU-1", 5)))), 5000);
        try {
            client.reserve("order-1", "SKU-1", 0);
            fail("expected StatusRuntimeException");
        } catch (io.grpc.StatusRuntimeException e) {
            assertEquals(Status.Code.INVALID_ARGUMENT, e.getStatus().getCode());
        }
    }

    @Test
    public void noServerThrowsInventoryUnavailable() {
        ManagedChannel channel = grpcCleanup.register(
                InProcessChannelBuilder.forName(InProcessServerBuilder.generateName()).directExecutor().build());
        InventoryClient client = new InventoryClient(channel, 5000);

        assertUnavailable(Status.Code.UNAVAILABLE, () -> client.checkStock("SKU-1"));
        assertUnavailable(Status.Code.UNAVAILABLE, () -> client.reserve("order-1", "SKU-1", 1));
        assertUnavailable(Status.Code.UNAVAILABLE, () -> client.release("r-1"));
    }

    @Test
    public void expiredDeadlineThrowsInventoryUnavailable() throws Exception {
        InventoryClient client = new InventoryClient(serve(new InventoryServiceGrpc.InventoryServiceImplBase() {
            @Override
            public void checkStock(StockRequest request, StreamObserver<StockReply> responseObserver) {
                try {
                    Thread.sleep(300);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                if (!Context.current().isCancelled()) {
                    responseObserver.onNext(StockReply.getDefaultInstance());
                    responseObserver.onCompleted();
                }
            }
        }), 1);

        assertUnavailable(Status.Code.DEADLINE_EXCEEDED, () -> client.checkStock("SKU-1"));
    }

    /** Starts an in-process server (on its own threads, so a slow handler cannot block the caller). */
    private ManagedChannel serve(BindableService service) throws Exception {
        String name = InProcessServerBuilder.generateName();
        grpcCleanup.register(InProcessServerBuilder.forName(name).addService(service).build().start());
        return grpcCleanup.register(InProcessChannelBuilder.forName(name).build());
    }

    private static void assertUnavailable(Status.Code expected, Runnable call) {
        try {
            call.run();
            fail("expected InventoryUnavailableException");
        } catch (InventoryUnavailableException e) {
            assertEquals(expected, Status.fromThrowable(e.getCause()).getCode());
        }
    }
}
