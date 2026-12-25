package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.network.FloodSyncPayload;
import java.util.HashMap;
import java.util.Map;

/** Client-thread cache; deltas are accepted only after a matching full snapshot. */
public final class ClientFloodCache {
    private static final Map<String, ClientFlood> SHIPS = new HashMap<>();
    private static final Map<String, Visual> VISUALS = new HashMap<>();
    private static double renderTime;
    private static final class Visual {
        float[] from, result;
        double start, sampledAt = Double.NaN;
        /** The last blend ended on the levels as they were sent, so there is nothing left to move. */
        boolean settled;
        int version;
        Visual(float[] levels) { from = levels.clone(); result = levels.clone(); start = renderTime; }
    }
    private ClientFloodCache() {}

    public record ClientFlood(int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ, float[] levels) {}

    public static ClientFlood get(String shipId) { return SHIPS.get(shipId); }
    private static final java.util.Set<String> molten=new java.util.HashSet<>();
    public static boolean lava(String id){return molten.contains(id);}
    public static void clear() { molten.clear(); SHIPS.clear(); VISUALS.clear(); renderTime = 0; }

    /** Render-only interpolation; gameplay queries continue to use the authoritative snapshot. */
    public static float[] renderLevels(String shipId, double time) {
        renderTime = time;
        ClientFlood state = SHIPS.get(shipId);
        if (state == null) return null;
        Visual visual = VISUALS.computeIfAbsent(shipId, key -> new Visual(state.levels()));
        if (visual.sampledAt == time || visual.settled) return visual.result;
        float alpha = (float) Math.max(0, Math.min(1, (time - visual.start) / 4.0));
        visual.settled = alpha == 1;
        visual.version++;
        for (int i = 0; i < visual.result.length; i++) visual.result[i] = alpha == 1 ? state.levels()[i]
                : visual.from[i] + (state.levels()[i] - visual.from[i]) * alpha;
        visual.sampledAt = time;
        return visual.result;
    }

    /** Changes whenever {@link #renderLevels} hands out other numbers than before. */
    public static int version(String shipId) {
        Visual visual = VISUALS.get(shipId);
        return visual == null ? 0 : visual.version;
    }

    public static float levelAt(String shipId, int x, int y, int z) {
        ClientFlood flood = SHIPS.get(shipId);
        if (flood == null) return 0;
        int a = x - flood.minX(), b = y - flood.minY(), c = z - flood.minZ();
        if (a < 0 || b < 0 || c < 0 || a >= flood.sizeX() || b >= flood.sizeY() || c >= flood.sizeZ()) return 0;
        return flood.levels()[(b * flood.sizeZ() + c) * flood.sizeX() + a];
    }

    public static void accept(FloodSyncPayload payload) {
        if(payload.lava()) molten.add(payload.shipId()); else molten.remove(payload.shipId());
        ClientFlood state = SHIPS.get(payload.shipId());
        if (payload.full()) {
            float[] levels = new float[payload.values().length];
            for (int i = 0; i < levels.length; i++) levels[i] = (payload.values()[i] & 255) / 255.0f;
            SHIPS.put(payload.shipId(), new ClientFlood(payload.boxMinX(), payload.boxMinY(), payload.boxMinZ(),
                    payload.sizeX(), payload.sizeY(), payload.sizeZ(), levels));
            VISUALS.put(payload.shipId(), new Visual(levels));
        } else if (state != null && state.minX() == payload.boxMinX() && state.minY() == payload.boxMinY()
                && state.minZ() == payload.boxMinZ() && state.sizeX() == payload.sizeX()
                && state.sizeY() == payload.sizeY() && state.sizeZ() == payload.sizeZ()) {
            Visual visual = VISUALS.computeIfAbsent(payload.shipId(), key -> new Visual(state.levels()));
            visual.from = renderLevels(payload.shipId(), renderTime).clone();
            visual.start = renderTime;
            visual.sampledAt = Double.NaN;
            visual.settled = false;
            for (int i = 0; i < payload.indices().length; i++)
                state.levels()[payload.indices()[i]] = (payload.values()[i] & 255) / 255.0f;
        }
    }
}
