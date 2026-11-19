package com.toin.piratesableseas.hull;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Damage is attached to existing blocks, preserving their original states and block entities. */
public final class HullDamageData extends SavedData {
    public static final int LIMIT = 4096;
    private static final Factory<HullDamageData> FACTORY = new Factory<>(HullDamageData::new, HullDamageData::read);
    public record Damage(long pos, String shipId, Direction outside, int patches, String blockId) {
        public boolean leaks() { return BreachMath.leaks(patches, outside.get3DDataValue(), outside.getOpposite().get3DDataValue()); }
        public boolean patched(Direction face) { return BreachMath.patched(patches, face.get3DDataValue()); }
        public Damage patch(Direction face) { return new Damage(pos, shipId, outside, BreachMath.patch(patches, face.get3DDataValue()), blockId); }
    }
    public final Map<Long, Damage> damage = new HashMap<>();
    public long revision;
    long syncedRevision = Long.MIN_VALUE;
    final java.util.Set<java.util.UUID> receivers = new java.util.HashSet<>();
    public static HullDamageData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, "sableseas_hull_damage"); }
    public void put(Damage value) { damage.put(value.pos(), value); revision++; setDirty(); }
    public void remove(long pos) { if (damage.remove(pos) != null) { revision++; setDirty(); } }
    static HullDamageData read(CompoundTag tag, HolderLookup.Provider lookup) {
        HullDamageData data = new HullDamageData();
        ListTag entries = tag.getList("damage", 10);
        for (int i = 0; i < Math.min(entries.size(), LIMIT); i++) {
            CompoundTag t = entries.getCompound(i);
            int face = t.getInt("face");
            if (face < 2 || face > 5 || t.getString("ship").isEmpty() || t.getString("block").isEmpty()) continue;
            Damage value = new Damage(t.getLong("pos"), t.getString("ship"), Direction.from3DDataValue(face), t.getInt("patches") & 60, t.getString("block"));
            data.damage.put(value.pos(), value);
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag entries = new ListTag();
        for (Damage value : damage.values()) {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", value.pos()); t.putString("ship", value.shipId()); t.putInt("face", value.outside().get3DDataValue());
            t.putInt("patches", value.patches()); t.putString("block", value.blockId()); entries.add(t);
        }
        tag.put("damage", entries); return tag;
    }
}
