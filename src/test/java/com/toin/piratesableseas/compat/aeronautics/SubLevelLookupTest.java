package com.toin.piratesableseas.compat.aeronautics;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SubLevelLookupTest {
    static final class ShipSubLevel {}

    static class Server {
        final List<ShipSubLevel> ships = new ArrayList<>();
        public List<ShipSubLevel> getAllSubLevels() { return ships; }
    }

    static class Client {
        final List<ShipSubLevel> ships = new ArrayList<>();
        public List<ShipSubLevel> getAllSubLevels() { return ships; }
    }

    @Test void integratedGameUsesEachReceiverAndNeverCachesMembership() {
        var server = new Server();
        var client = new Client();
        server.ships.add(new ShipSubLevel());
        client.ships.add(new ShipSubLevel());
        var before = SableSubLevelHandler.getAllSubLevels(server);
        assertEquals(server.ships, before);
        assertEquals(client.ships, SableSubLevelHandler.getAllSubLevels(client));
        server.ships.clear();
        assertTrue(SableSubLevelHandler.getAllSubLevels(server).isEmpty());
        assertEquals(1, before.size());
        client.ships.add(new ShipSubLevel());
        assertEquals(client.ships, SableSubLevelHandler.getAllSubLevels(client));
    }
}
