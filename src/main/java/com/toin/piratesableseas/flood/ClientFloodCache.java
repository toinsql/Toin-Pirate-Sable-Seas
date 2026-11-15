package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.network.FloodSyncPayload;
import java.util.HashMap;
import java.util.Map;

/** Client-thread cache; deltas are accepted only after a matching full snapshot. */
public final class ClientFloodCache {
    private static final Map<String, ClientFlood> SHIPS = new HashMap<>();
    private ClientFloodCache() {}

    public record ClientFlood(int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ, float[] levels) {}

    public static ClientFlood get(String shipId) { return SHIPS.get(shipId); }
    public static void clear() { SHIPS.clear(); }

    public static void accept(FloodSyncPayload payload) {
        ClientFlood state = SHIPS.get(payload.shipId());
        if (payload.full()) {
            float[] levels = new float[payload.values().length];
            for (int i = 0; i < levels.length; i++) levels[i] = (payload.values()[i] & 255) / 255.0f;
            SHIPS.put(payload.shipId(), new ClientFlood(payload.boxMinX(), payload.boxMinY(), payload.boxMinZ(),
                    payload.sizeX(), payload.sizeY(), payload.sizeZ(), levels));
        } else if (state != null && state.minX() == payload.boxMinX() && state.minY() == payload.boxMinY()
                && state.minZ() == payload.boxMinZ() && state.sizeX() == payload.sizeX()
                && state.sizeY() == payload.sizeY() && state.sizeZ() == payload.sizeZ()) {
            for (int i = 0; i < payload.indices().length; i++)
                state.levels()[payload.indices()[i]] = (payload.values()[i] & 255) / 255.0f;
        }
    }
}
