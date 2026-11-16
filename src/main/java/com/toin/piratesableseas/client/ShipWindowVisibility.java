package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorQuery.RenderHulls.WaterView;
import com.toin.piratesableseas.hull.HullTransformMath;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Conservative CPU rejection before allocating/copying framebuffers for a window. */
final class ShipWindowVisibility {
    static final double RANGE = 20;

    private ShipWindowVisibility() {}

    static boolean visible(WaterView view, Vec3 camera, Matrix4f clip) {
        Minecraft mc = Minecraft.getInstance();
        double[] world = new double[3];
        Vector4f projected = new Vector4f();
        for (var box : MarineViewRenderer.glassBoxes(view.map(), view.sublevel())) {
            // Centre plus inset corners: a partly visible pane can have its centre hidden.
            for (int probe = 0; probe < 9; probe++) {
                double x = probe == 0 ? 0.5 : ((probe - 1) & 1) == 0 ? 0.05 : 0.95;
                double y = probe == 0 ? 0.5 : ((probe - 1) & 2) == 0 ? 0.05 : 0.95;
                double z = probe == 0 ? 0.5 : ((probe - 1) & 4) == 0 ? 0.05 : 0.95;
                double lx = box.minX() + (box.maxX() - box.minX()) * x;
                double ly = box.minY() + (box.maxY() - box.minY()) * y;
                double lz = box.minZ() + (box.maxZ() - box.minZ()) * z;
                HullTransformMath.localToWorld((lx - view.map().minX() - view.x()) * view.sx(),
                        (ly - view.map().minY() - view.y()) * view.sy(),
                        (lz - view.map().minZ() - view.z()) * view.sz(), 0, 0, 0,
                        view.qx(), view.qy(), view.qz(), view.qw(), world);
                // Conservative probe rejection; the GPU enforces 20m at the
                // nearest glass face, including partly in-range panes.
                double probeRange = RANGE + Math.sqrt(3) * Math.max(view.sx(), Math.max(view.sy(), view.sz()));
                if (world[0] * world[0] + world[1] * world[1] + world[2] * world[2] > probeRange * probeRange) continue;
                projected.set((float) world[0], (float) world[1], (float) world[2], 1).mul(clip);
                if (projected.w <= 0 || Math.abs(projected.x) > projected.w || Math.abs(projected.y) > projected.w
                        || Math.abs(projected.z) > projected.w) continue;
                Vec3 end = camera.add(world[0], world[1], world[2]);
                var hit = mc.level.clip(new ClipContext(camera, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
                if (hit.getType() == HitResult.Type.MISS) return true;
                var pos = hit.getBlockPos(); // Sable returns moving-block hit positions in plot coordinates.
                if (pos.getX() == (int) Math.floor(lx) && pos.getY() == (int) Math.floor(ly)
                        && pos.getZ() == (int) Math.floor(lz)) return true;
            }
        }
        return false;
    }
}
