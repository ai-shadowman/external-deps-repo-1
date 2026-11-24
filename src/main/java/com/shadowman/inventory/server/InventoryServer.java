package com.shadowman.inventory.server;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Standalone inventory server: {@code java -cp ... com.shadowman.inventory.server.InventoryServer}. */
public final class InventoryServer {

    private static final Logger log = LoggerFactory.getLogger(InventoryServer.class);

    private final Server server;

    public InventoryServer(ServerConfig config, StockRepository repository) {
        ServerBuilder<?> builder = ServerBuilder.forPort(config.getPort());
        if (config.isTls()) {
            builder.useTransportSecurity(config.getCertChain(), config.getPrivateKey());
        } else {
            log.warn("INVENTORY_TLS_CERT/INVENTORY_TLS_KEY not set, listening in plaintext");
        }
        this.server = builder.addService(new InventoryServiceImpl(repository)).build();
    }

    public void start() throws IOException {
        server.start();
        log.info("inventory server listening on port {}", server.getPort());
    }

    public void stop() {
        server.shutdown();
        try {
            if (!server.awaitTermination(10, TimeUnit.SECONDS)) {
                server.shutdownNow();
            }
        } catch (InterruptedException e) {
            server.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public void blockUntilShutdown() throws InterruptedException {
        server.awaitTermination();
    }

    public static void main(String[] args) throws Exception {
        ServerConfig config = ServerConfig.fromEnvironment(System.getenv());
        InventoryServer server = new InventoryServer(config, new InMemoryStockRepository(ServerConfig.seedStock()));
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop, "inventory-shutdown"));
        server.blockUntilShutdown();
    }
}
