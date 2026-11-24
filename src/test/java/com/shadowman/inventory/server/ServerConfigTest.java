package com.shadowman.inventory.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class ServerConfigTest {

    @Test
    public void defaultsToPort9090InPlaintext() {
        ServerConfig config = ServerConfig.fromEnvironment(Collections.emptyMap());

        assertEquals(9090, config.getPort());
        assertFalse(config.isTls());
    }

    @Test
    public void readsPortAndTlsFiles() {
        Map<String, String> env = new HashMap<>();
        env.put("INVENTORY_PORT", "7443");
        env.put("INVENTORY_TLS_CERT", "/certs/server.pem");
        env.put("INVENTORY_TLS_KEY", "/certs/server.key");

        ServerConfig config = ServerConfig.fromEnvironment(env);

        assertEquals(7443, config.getPort());
        assertTrue(config.isTls());
        assertEquals("server.key", config.getPrivateKey().getName());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsPortOutOfRange() {
        ServerConfig.fromEnvironment(Collections.singletonMap("INVENTORY_PORT", "70000"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsCertWithoutKey() {
        ServerConfig.fromEnvironment(Collections.singletonMap("INVENTORY_TLS_CERT", "/certs/server.pem"));
    }
}
