package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.hull.HullInteriorManager;
import com.toin.piratesableseas.hull.HullInteriorMap;
import com.toin.piratesableseas.hull.HullTransformMath;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Server-thread flood state, isolated by dimension and persistent sublevel id. */
public final class ShipFloodManager {
    private static final Map<ServerLevel, Map<String, ShipFlood>> LEVELS = new WeakHashMap<>();

    private static final class ShipFlood {
        HullInteriorMap map;
        FloodGrid grid;
        boolean changed;
        long lastSeen;
        ShipFlood(HullInteriorMap map) { this.map = map; grid = new FloodGrid(map); }
    }

    private ShipFloodManager() {}

    public static void tick(ServerLevel level, Object subLevel, long gameTime) {
        if (!SableSeasConfig.floodingEnabled.get() || SableSubLevelHandler.isRemoved(subLevel)) return;
        try {
            Object rawId = subLevel.getClass().getMethod("getUniqueId").invoke(subLevel);
            if (rawId == null) return;
            String id = rawId.toString();
            HullInteriorMap map = HullInteriorManager.getOrComputeFloodInterior(level, subLevel, gameTime);
            if (map == null) return;
            Map<String, ShipFlood> ships = LEVELS.computeIfAbsent(level, ignored -> new HashMap<>());
            ShipFlood ship = ships.get(id);
            if (ship == null) {
                ship = new ShipFlood(map);
                restore(ship, FloodSavedData.get(level).get(id));
                ships.put(id, ship);
            } else if (ship.map != map) {
                FloodGrid next = new FloodGrid(map);
                for (int y = map.minY(); y <= map.maxY(); y++)
                    for (int z = map.minZ(); z <= map.maxZ(); z++)
                        for (int x = map.minX(); x <= map.maxX(); x++)
                            if (map.isInterior(x, y, z) && ship.map.isInterior(x, y, z))
                                next.set(x, y, z, ship.grid.get(x, y, z));
                ship.grid = next;
                ship.map = map;
                ship.changed = true;
            }
            ship.lastSeen = gameTime;
            double[] pose = new double[10];
            if (!SableSubLevelHandler.getInteriorTransform(subLevel, pose)) return;
            ShipFlood current = ship;
            if (gameTime % 2 == 0) {
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                double[] world = new double[3];
                float[] before = ship.grid.snapshot();
                ship.grid.step((x, y, z) -> !level.hasChunk(x >> 4, z >> 4)
                                || level.getBlockState(pos.set(x, y, z)).blocksMotion(),
                        (x, y, z) -> {
                            transform(pose, x + 0.5, y + 0.5, z + 0.5, world);
                            return Math.max(0, SableSubLevelHandler.floodWaterSurface(level, world[0], world[1], world[2], gameTime)
                                    - (world[1] - 0.5));
                        }, 0.1, SableSeasConfig.floodRate.get());
                current.changed |= !Arrays.equals(before, ship.grid.snapshot());
            }
            double volume = 0, cx = 0, cy = 0, cz = 0;
            for (int y = map.minY(); y <= map.maxY(); y++) for (int z = map.minZ(); z <= map.maxZ(); z++)
                for (int x = map.minX(); x <= map.maxX(); x++) {
                    float amount = ship.grid.get(x, y, z);
                    volume += amount; cx += amount * (x + 0.5); cy += amount * (y + 0.5); cz += amount * (z + 0.5);
                }
            if (volume > 0) {
                double[] world = new double[3];
                transform(pose, cx / volume, cy / volume, cz / volume, world);
                // Default 1000 gives mass * 0.5 for 100 full cells, independent of hull density.
                double waterMass = volume * SableSeasConfig.waterMassPerCell.get()
                        * SableSubLevelHandler.floodHullMass(subLevel) / 200000.0;
                SableSubLevelHandler.applyFloodWeight(level, subLevel, waterMass, world[0], world[1], world[2]);
            }
            if (gameTime % 100 == 0) {
                for (var entry : ships.entrySet()) {
                    ShipFlood s = entry.getValue();
                    if (s.changed) { FloodSavedData.get(level).put(entry.getKey(), snapshot(s)); s.changed = false; }
                }
                ships.entrySet().removeIf(e -> gameTime - e.getValue().lastSeen > 200);
            }
        } catch (Throwable ignored) {}
    }

    public static void unload(ServerLevel level) {
        Map<String, ShipFlood> ships = LEVELS.remove(level);
        if (ships != null) for (var entry : ships.entrySet())
            if (entry.getValue().changed) FloodSavedData.get(level).put(entry.getKey(), snapshot(entry.getValue()));
    }

    private static void transform(double[] p, double x, double y, double z, double[] out) {
        HullTransformMath.localToWorld(x * p[7], y * p[8], z * p[9], p[0], p[1], p[2], p[3], p[4], p[5], p[6], out);
    }

    private static FloodSavedData.Snapshot snapshot(ShipFlood ship) {
        HullInteriorMap m = ship.map;
        float[] levels = ship.grid.snapshot();
        byte[] bytes = new byte[levels.length];
        for (int i = 0; i < levels.length; i++) bytes[i] = (byte) Math.round(levels[i] * 255);
        return new FloodSavedData.Snapshot(m.minX(), m.minY(), m.minZ(), m.maxX() - m.minX() + 1,
                m.maxY() - m.minY() + 1, m.maxZ() - m.minZ() + 1, bytes);
    }

    private static void restore(ShipFlood ship, FloodSavedData.Snapshot saved) {
        if (saved == null) return;
        HullInteriorMap m = ship.map;
        for (int y = m.minY(); y <= m.maxY(); y++) for (int z = m.minZ(); z <= m.maxZ(); z++)
            for (int x = m.minX(); x <= m.maxX(); x++) {
                int a = x - saved.minX(), b = y - saved.minY(), c = z - saved.minZ();
                if (a < 0 || b < 0 || c < 0 || a >= saved.sizeX() || b >= saved.sizeY() || c >= saved.sizeZ()
                        || !m.isInterior(x, y, z)) continue;
                int i = (b * saved.sizeZ() + c) * saved.sizeX() + a;
                ship.grid.set(x, y, z, (saved.levels()[i] & 255) / 255.0f);
            }
    }
}
