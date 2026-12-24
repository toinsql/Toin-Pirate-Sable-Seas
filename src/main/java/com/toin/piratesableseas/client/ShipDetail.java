package com.toin.piratesableseas.client;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Spends less client time on ships that the player cannot see or is not using. Nothing here affects the server. */
public final class ShipDetail {
    /** Ropes and sails reach far beyond the hull that draws them. */
    public static final double ROPE = 48;
    private static final double NEAR = 24, FAR = 64;
    private static LongOpenHashSet resting = new LongOpenHashSet();
    private static Level owner;

    private ShipDetail() {}

    private static AABB bounds(ClientSubLevel ship, double margin) {
        var b = ship.boundingBox();
        return new AABB(b.minX() - margin, b.minY() - margin, b.minZ() - margin,
                b.maxX() + margin, b.maxY() + margin, b.maxZ() + margin);
    }

    private static boolean seen(Frustum view, AABB box) {
        // A body still being placed has no bounds yet. Draw it rather than guess.
        return view == null || !(box.getXsize() > 0) || view.isVisible(box);
    }

    public static Iterable<ClientSubLevel> visible(Iterable<ClientSubLevel> ships, double margin) {
        // The sun sees other ships than the player does.
        if (IrisCompat.isShadowPass()) return ships;
        var view = Minecraft.getInstance().levelRenderer.getFrustum();
        List<ClientSubLevel> result = new ArrayList<>();
        for (var ship : ships) if (seen(view, bounds(ship, margin))) result.add(ship);
        return result;
    }

    /** Chooses once per tick which hulls may skip machine animation. */
    static void tick(Minecraft mc, List<Object> ships) {
        var chunks = new LongOpenHashSet();
        owner = mc.level;
        if (mc.level != null && mc.player != null && mc.gameRenderer.getMainCamera().isInitialized()) {
            var view = mc.levelRenderer.getFrustum();
            var eye = mc.gameRenderer.getMainCamera().getPosition();
            var own = Sable.HELPER.getTrackingOrVehicleSubLevel(mc.player);
            long now = mc.level.getGameTime();
            for (var entry : ships) {
                if (!(entry instanceof ClientSubLevel ship) || ship == own || ship.getPlot() == null) continue;
                var box = bounds(ship, 0);
                double distance = Math.sqrt(box.distanceToSqr(eye));
                if (distance < NEAR) continue;
                int period = !seen(view, box.inflate(4)) ? 5 : distance > FAR ? 2 : 1;
                // Hulls take turns, so a large fleet never wakes on the same tick.
                if (period == 1 || Math.floorMod(now + ship.getUniqueId().hashCode(), period) == 0) continue;
                var plot = ship.getPlot().getBoundingBox();
                if (plot == null) continue;
                for (int x = plot.minX() >> 4; x <= plot.maxX() >> 4; x++)
                    for (int z = plot.minZ() >> 4; z <= plot.maxZ() >> 4; z++) chunks.add(ChunkPos.asLong(x, z));
            }
        }
        resting = chunks;
    }

    public static boolean resting(Level level, BlockPos pos) {
        return level == owner && !resting.isEmpty() && resting.contains(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
    }
}
