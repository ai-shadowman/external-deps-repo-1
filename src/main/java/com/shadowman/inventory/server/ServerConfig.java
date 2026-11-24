package com.shadowman.inventory.server;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Server settings from environment variables: {@code INVENTORY_PORT} (default 9090) and, for TLS,
 * {@code INVENTORY_TLS_CERT} plus {@code INVENTORY_TLS_KEY} (PEM files). Without both, the server
 * listens in plaintext.
 */
public final class ServerConfig {

    public static final int DEFAULT_PORT = 9090;

    private final int port;
    private final File certChain;
    private final File privateKey;

    ServerConfig(int port, File certChain, File privateKey) {
        this.port = port;
        this.certChain = certChain;
        this.privateKey = privateKey;
    }

    public static ServerConfig fromEnvironment(Map<String, String> env) {
        String cert = env.get("INVENTORY_TLS_CERT");
        String key = env.get("INVENTORY_TLS_KEY");
        if ((cert == null) != (key == null)) {
            throw new IllegalArgumentException("set both INVENTORY_TLS_CERT and INVENTORY_TLS_KEY, or neither");
        }
        return new ServerConfig(parsePort(env.get("INVENTORY_PORT")),
                cert == null ? null : new File(cert),
                key == null ? null : new File(key));
    }

    /** The SKUs a freshly started server holds. */
    public static Map<String, Integer> seedStock() {
        Map<String, Integer> stock = new LinkedHashMap<>();
        stock.put("SKU-1001", 25);
        stock.put("SKU-1002", 10);
        stock.put("SKU-2001", 3);
        stock.put("SKU-3001", 0);
        stock.put("SKU-4001", 120);
        return Collections.unmodifiableMap(stock);
    }

    public int getPort() {
        return port;
    }

    public boolean isTls() {
        return certChain != null;
    }

    public File getCertChain() {
        return certChain;
    }

    public File getPrivateKey() {
        return privateKey;
    }

    private static int parsePort(String value) {
        if (value == null || value.trim().isEmpty()) {
            return DEFAULT_PORT;
        }
        int port;
        try {
            port = Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("INVENTORY_PORT is not a number: " + value, e);
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("INVENTORY_PORT out of range: " + port);
        }
        return port;
    }
}
