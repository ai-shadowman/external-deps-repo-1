package com.shadowman.inventory.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.shadowman.inventory.proto.InventoryServiceGrpc;
import com.shadowman.inventory.proto.ReleaseRequest;
import com.shadowman.inventory.proto.ReserveReply;
import com.shadowman.inventory.proto.ReserveRequest;
import com.shadowman.inventory.proto.StockRequest;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.testing.GrpcCleanupRule;
import java.util.Collections;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class InventoryServiceImplTest {

    @Rule
    public final GrpcCleanupRule grpcCleanup = new GrpcCleanupRule();

    private InventoryServiceGrpc.InventoryServiceBlockingStub stub;

    @Before
    public void startServer() throws Exception {
        String name = InProcessServerBuilder.generateName();
        grpcCleanup.register(InProcessServerBuilder.forName(name).directExecutor()
                .addService(new InventoryServiceImpl(
                        new InMemoryStockRepository(Collections.singletonMap("SKU-1", 5))))
                .build().start());
        stub = InventoryServiceGrpc.newBlockingStub(
                grpcCleanup.register(InProcessChannelBuilder.forName(name).directExecutor().build()));
    }

    @Test
    public void unknownSkuHasNothingAvailable() {
        assertEquals(0, stub.checkStock(StockRequest.newBuilder().setSku("NO-SUCH-SKU").build()).getAvailable());
        assertEquals(5, stub.checkStock(StockRequest.newBuilder().setSku("SKU-1").build()).getAvailable());
    }

    @Test
    public void reserveThenReleaseMovesStock() {
        ReserveReply reply = stub.reserveStock(reserve("SKU-1", 2));

        assertTrue(reply.getReserved());
        assertFalse(reply.getReservationId().isEmpty());
        assertEquals(3, stub.checkStock(StockRequest.newBuilder().setSku("SKU-1").build()).getAvailable());

        assertTrue(stub.releaseStock(
                ReleaseRequest.newBuilder().setReservationId(reply.getReservationId()).build()).getReleased());
        assertEquals(5, stub.checkStock(StockRequest.newBuilder().setSku("SKU-1").build()).getAvailable());
    }

    @Test
    public void reservingMoreThanAvailableIsRefusedWithReason() {
        ReserveReply reply = stub.reserveStock(reserve("SKU-1", 6));

        assertFalse(reply.getReserved());
        assertTrue(reply.getReservationId().isEmpty());
        assertFalse(reply.getReason().isEmpty());
        assertEquals(5, stub.checkStock(StockRequest.newBuilder().setSku("SKU-1").build()).getAvailable());
    }

    @Test
    public void quantityBelowOneIsInvalidArgument() {
        assertInvalidArgument(reserve("SKU-1", 0));
        assertInvalidArgument(reserve("SKU-1", -3));
    }

    @Test
    public void blankSkuIsInvalidArgument() {
        assertInvalidArgument(reserve("", 1));
        assertInvalidArgument(reserve("   ", 1));
    }

    @Test
    public void releasingUnknownReservationReportsNotReleased() {
        assertFalse(stub.releaseStock(
                ReleaseRequest.newBuilder().setReservationId("no-such-reservation").build()).getReleased());
    }

    private void assertInvalidArgument(ReserveRequest request) {
        try {
            stub.reserveStock(request);
            fail("expected INVALID_ARGUMENT");
        } catch (StatusRuntimeException e) {
            assertEquals(Status.Code.INVALID_ARGUMENT, e.getStatus().getCode());
        }
    }

    private static ReserveRequest reserve(String sku, int quantity) {
        return ReserveRequest.newBuilder().setOrderId("order-1").setSku(sku).setQuantity(quantity).build();
    }
}
