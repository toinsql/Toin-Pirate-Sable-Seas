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
        // Low six bits are face flags, 6-7 the hole grade, 8-15 the two rotations, 16-17 the repair material.
        public int grade(){return (patches>>6)&3;}
        public Damage reopen(){
            int flags=(patches&0xff00) | Math.min(3,grade()+1)<<6;
            return new Damage(pos,shipId,outside,flags,blockId);
        }
        public boolean thermal(Direction face){return (patches&(face==outside?65536:131072))!=0;}
        public Damage repair(Direction face,boolean thermal){
            var d=patch(face);
            return !thermal?d:new Damage(pos,shipId,outside,d.patches|(face==outside?65536:131072),blockId);
        }
        public boolean leaks() { return BreachMath.leaks(patches, outside.get3DDataValue(), outside.getOpposite().get3DDataValue()); }
        public boolean patched(Direction face) { return BreachMath.patched(patches, face.get3DDataValue()); }
        private int shift(Direction face) { return face==outside ? 8 : 12; }
        public int rotation(Direction face) { return ((patches >> shift(face)) & 15) * 3 - 21; }
        private int rotated(Direction face) {
            int offset=shift(face), old=(patches>>offset)&15;
            int next=(old+java.util.concurrent.ThreadLocalRandom.current().nextInt(1,15))%15;
            return (patches & ~(15<<offset)) | (next<<offset);
        }
        public Damage patch(Direction face) { return new Damage(pos, shipId, outside, BreachMath.patch(rotated(face),face.get3DDataValue()), blockId); }
    }
    public final Map<Long, Damage> damage = new HashMap<>();
    final Map<Long,Long> lastImpact = new HashMap<>();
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
            Damage value = new Damage(t.getLong("pos"), t.getString("ship"), Direction.from3DDataValue(face), t.getInt("patches") & 0x3fffc, t.getString("block"));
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
