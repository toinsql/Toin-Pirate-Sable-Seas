package com.toin.piratesableseas.flood;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-dimension flood snapshots; coordinates let snapshots survive resized plots. */
public final class FloodSavedData extends SavedData {
    private static final Factory<FloodSavedData> FACTORY = new Factory<>(FloodSavedData::new, FloodSavedData::read);
    private final Map<String, Snapshot> ships = new HashMap<>();

    public record Snapshot(int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ, byte[] levels) {}

    public static FloodSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "sableseas_flood");
    }

    public Snapshot get(String id) { return ships.get(id); }

    public void put(String id, Snapshot snapshot) {
        ships.put(id, snapshot);
        setDirty();
    }

    static FloodSavedData read(CompoundTag root, HolderLookup.Provider registries) {
        FloodSavedData result = new FloodSavedData();
        CompoundTag ships = root.getCompound("ships");
        for (String id : ships.getAllKeys()) {
            CompoundTag tag = ships.getCompound(id);
            byte[] values = tag.getByteArray("levels");
            int sx = tag.getInt("sx"), sy = tag.getInt("sy"), sz = tag.getInt("sz");
            if (sx <= 0 || sy <= 0 || sz <= 0 || (long) sx * sy * sz != values.length) continue;
            result.ships.put(id, new Snapshot(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"), sx, sy, sz, values));
        }
        return result;
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        CompoundTag list = new CompoundTag();
        for (var entry : ships.entrySet()) {
            Snapshot s = entry.getValue();
            CompoundTag tag = new CompoundTag();
            tag.putInt("x", s.minX()); tag.putInt("y", s.minY()); tag.putInt("z", s.minZ());
            tag.putInt("sx", s.sizeX()); tag.putInt("sy", s.sizeY()); tag.putInt("sz", s.sizeZ());
            tag.putByteArray("levels", s.levels());
            list.put(entry.getKey(), tag);
        }
        root.put("ships", list);
        return root;
    }
}
