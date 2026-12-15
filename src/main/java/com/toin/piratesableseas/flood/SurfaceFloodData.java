package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.network.SurfaceFloodPayload;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;

/** Persistent simulated water on terrain or unclassified ship deck cells. Never places fluid blocks. */
public final class SurfaceFloodData extends SavedData {
    private static final Factory<SurfaceFloodData> FACTORY = new Factory<>(SurfaceFloodData::new, SurfaceFloodData::read);
    public static final Map<Long, Float> CLIENT = new HashMap<>();
    private static long clientRevision;
    public static long clientRevision() { return clientRevision; }
    public static void replaceClient(long[] positions, float[] levels) {
        CLIENT.clear();
        for (int i = 0; i < levels.length; i++) CLIENT.put(positions[i], levels[i]);
        clientRevision++;
    }
    public final SurfaceFloodGrid grid = new SurfaceFloodGrid();
    private boolean syncDirty;
    private void changed() { setDirty(); syncDirty = true; }
    public static SurfaceFloodData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, "sableseas_surface_flood"); }
    private static BlockPos pos(SurfaceFloodGrid.Cell c) { return new BlockPos(c.x(), c.y(), c.z()); }
    public static float add(ServerLevel level, BlockPos pos, float amount) {
        if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) || level.getBlockState(pos).blocksMotion()
                || level.getFluidState(pos).is(FluidTags.WATER)) return 0;
        SurfaceFloodData data = get(level);
        float added = data.grid.add(new SurfaceFloodGrid.Cell(pos.getX(), pos.getY(), pos.getZ()), amount);
        if (added > 0) data.changed(); return added;
    }
    public static boolean scoop(ServerLevel level, BlockPos center) {
        return scoopVolume(level, center) > 0;
    }
    public static float scoopVolume(ServerLevel level, BlockPos center) {
        SurfaceFloodData data = get(level);
        var candidates = new java.util.ArrayList<>(data.grid.cells().keySet());
        candidates.removeIf(c -> Math.abs(c.x() - center.getX()) > 2 || Math.abs(c.y() - center.getY()) > 1 || Math.abs(c.z() - center.getZ()) > 2);
        candidates.sort(java.util.Comparator.comparingDouble(c -> pos(c).distSqr(center)));
        float removed = 0;
        for (var c : candidates) { removed += data.grid.drain(c, 1 - removed); if (removed >= 1) break; }
        if (removed > 0) data.changed();
        return removed;
    }
    public static void tick(ServerLevel level) {
        if (level.getGameTime() % 2 != 0) return;
        SurfaceFloodData data = get(level);
        if (!data.grid.cells().isEmpty()) {
            var before = new HashMap<>(data.grid.cells());
            data.grid.step(new SurfaceFloodGrid.Terrain() {
                public boolean loaded(SurfaceFloodGrid.Cell c) { return c.y() >= level.getMinBuildHeight() && level.hasChunk(c.x() >> 4, c.z() >> 4); }
                public boolean solid(SurfaceFloodGrid.Cell c) { return level.getBlockState(pos(c)).blocksMotion(); }
                public boolean water(SurfaceFloodGrid.Cell c) { return level.getFluidState(pos(c)).is(FluidTags.WATER); }
            });
            // Loose deck water joins the existing compartment grid as soon as it reaches one.
            for (var e : new HashMap<>(data.grid.cells()).entrySet()) {
                BlockPos p = pos(e.getKey());
                if (!level.hasChunk(p.getX() >> 4, p.getZ() >> 4)) continue;
                try {
                    var ship = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, p);
                    if (ship != null) data.grid.drain(e.getKey(), ShipFloodManager.addWater(level, ship.getUniqueId().toString(), p.getX(), p.getY(), p.getZ(), e.getValue()));
                } catch (Throwable ignored) {}
            }
            if (!before.equals(data.grid.cells())) data.changed();
        }
        if (level.getGameTime() % 4 == 0 && data.syncDirty) {
            SurfaceFloodPayload payload = data.payload();
            for (ServerPlayer player : level.players()) PacketDistributor.sendToPlayer(player, payload);
            data.syncDirty = false;
        }
    }
    private SurfaceFloodPayload payload() {
        long[] positions = new long[grid.cells().size()]; float[] values = new float[positions.length]; int i = 0;
        for (var e : grid.cells().entrySet()) { positions[i] = pos(e.getKey()).asLong(); values[i++] = e.getValue(); }
        return new SurfaceFloodPayload(positions, values);
    }
    public static void sync(ServerPlayer player) { PacketDistributor.sendToPlayer(player, get(player.serverLevel()).payload()); }
    static SurfaceFloodData read(CompoundTag root, HolderLookup.Provider lookup) {
        SurfaceFloodData data = new SurfaceFloodData(); ListTag list = root.getList("cells", 10);
        for (int i = 0; i < Math.min(list.size(), SurfaceFloodGrid.LIMIT); i++) {
            CompoundTag t = list.getCompound(i); BlockPos p = BlockPos.of(t.getLong("pos")); float v = t.getFloat("value");
            if (Float.isFinite(v) && v > 0 && v <= 1) data.grid.add(new SurfaceFloodGrid.Cell(p.getX(), p.getY(), p.getZ()), v);
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        for (var e : grid.cells().entrySet()) { CompoundTag t = new CompoundTag(); t.putLong("pos", pos(e.getKey()).asLong()); t.putFloat("value", e.getValue()); list.add(t); }
        root.put("cells", list); return root;
    }
}
