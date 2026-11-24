package com.shadowman.inventory.server;

import com.shadowman.inventory.proto.InventoryServiceGrpc;
import com.shadowman.inventory.proto.ReleaseReply;
import com.shadowman.inventory.proto.ReleaseRequest;
import com.shadowman.inventory.proto.ReserveReply;
import com.shadowman.inventory.proto.ReserveRequest;
import com.shadowman.inventory.proto.StockReply;
import com.shadowman.inventory.proto.StockRequest;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** gRPC endpoint over a {@link StockRepository}. */
public class InventoryServiceImpl extends InventoryServiceGrpc.InventoryServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(InventoryServiceImpl.class);

    private final StockRepository repository;

    public InventoryServiceImpl(StockRepository repository) {
        this.repository = repository;
    }

    @Override
    public void checkStock(StockRequest request, StreamObserver<StockReply> responseObserver) {
        responseObserver.onNext(StockReply.newBuilder()
                .setSku(request.getSku())
                .setAvailable(repository.available(request.getSku()))
                .build());
        responseObserver.onCompleted();
    }

    @Override
    public void reserveStock(ReserveRequest request, StreamObserver<ReserveReply> responseObserver) {
        String sku = request.getSku();
        int quantity = request.getQuantity();
        if (sku.trim().isEmpty()) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription("sku must not be blank").asRuntimeException());
            return;
        }
        if (quantity < 1) {
            responseObserver.onError(Status.INVALID_ARGUMENT
                    .withDescription("quantity must be at least 1, was " + quantity).asRuntimeException());
            return;
        }

        Optional<String> reservationId = repository.reserve(sku, quantity);
        ReserveReply reply;
        if (reservationId.isPresent()) {
            log.info("order {}: reserved {} x {} as {}", request.getOrderId(), quantity, sku, reservationId.get());
            reply = ReserveReply.newBuilder().setReserved(true).setReservationId(reservationId.get()).build();
        } else {
            String reason = "insufficient stock for " + sku + ": requested " + quantity
                    + ", available " + repository.available(sku);
            log.info("order {}: {}", request.getOrderId(), reason);
            reply = ReserveReply.newBuilder().setReserved(false).setReason(reason).build();
        }
        responseObserver.onNext(reply);
        responseObserver.onCompleted();
    }

    @Override
    public void releaseStock(ReleaseRequest request, StreamObserver<ReleaseReply> responseObserver) {
        boolean released = repository.release(request.getReservationId());
        log.info("release {}: {}", request.getReservationId(), released ? "released" : "unknown reservation");
        responseObserver.onNext(ReleaseReply.newBuilder().setReleased(released).build());
        responseObserver.onCompleted();
    }
}
