package com.toin.piratesableseas.client;

import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.hull.HullTransformMath;
import com.toin.piratesableseas.flood.BucketPourMath;
import com.toin.piratesableseas.network.WaterSprayPayload;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/** Cropped bucket spray materials with short-lived floor droplets. */
public final class WaterSprayRenderer {
    private static final List<Drop> DROPS = new ArrayList<>();
    private static ClientLevel lastLevel;
    private static final class Drop {
        String ship; double x, y, z, px, py, pz, vx, vy, vz; int age, life = 60, style, material; float size, angle; boolean grounded;
    }
    private WaterSprayRenderer() {}
    public static void clear() { DROPS.clear(); lastLevel = null; }
    public static void emit(WaterSprayPayload p) {
        if (p.leak()) return; // Hull pressure has its own continuous renderer.
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (lastLevel != level) { clear(); lastLevel = level; }
        var random = level.random;
        for (int i = 0; i < 28 && DROPS.size() < 384; i++) {
            Drop d = new Drop(); d.ship = p.shipId();
            d.x = d.px = p.x(); d.y = d.py = p.y(); d.z = d.pz = p.z();
            double scale = 0.65 + random.nextDouble() * 0.35;
            boolean mist = i % 3 == 0;
            d.material = mist ? 1 : 0;
            d.vx = BucketPourMath.initialVelocity(p.vx() * scale, mist) + (mist ? 0 : random.nextGaussian() * 0.006);
            d.vy = BucketPourMath.initialVelocity(p.vy() * scale, mist);
            d.vz = BucketPourMath.initialVelocity(p.vz() * scale, mist) + (mist ? 0 : random.nextGaussian() * 0.006);
            if (mist) {
                d.life = BucketPourMath.MIST_LIFETIME;
                d.x = d.px += random.nextGaussian() * 0.045;
                d.y = d.py += random.nextGaussian() * 0.045;
                d.z = d.pz += random.nextGaussian() * 0.045;
            }
            d.style = random.nextInt(16); d.angle = random.nextFloat() * 6.283185f;
            d.size = 0.1f + random.nextFloat() * 0.14f;
            DROPS.add(d);
        }
    }
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (lastLevel != level) { clear(); lastLevel = level; }
        if (level == null) return;
        for (var it = DROPS.iterator(); it.hasNext();) {
            Drop d = it.next(); if (++d.age >= d.life) { it.remove(); continue; }
            d.px = d.x; d.py = d.y; d.pz = d.z;
            if (d.grounded || d.material == 1) continue;
            d.vx = BucketPourMath.horizontal(d.vx, false);
            d.vy = BucketPourMath.vertical(d.vy, false);
            d.vz = BucketPourMath.horizontal(d.vz, false);
            Vec3 from = new Vec3(d.x, d.y, d.z), to = from.add(d.vx, d.vy, d.vz);
            BlockHitResult hit = null;
            if (d.ship.isEmpty()) {
                BlockHitResult result = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, (net.minecraft.world.entity.Entity) null));
                if (result.getType() == HitResult.Type.BLOCK) hit = result;
            } else {
                if (ship(level, d.ship) == null) { it.remove(); continue; }
                double distance = Double.POSITIVE_INFINITY;
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                for (int y = (int) Math.floor(Math.min(from.y, to.y)); y <= Math.floor(Math.max(from.y, to.y)); y++)
                    for (int z = (int) Math.floor(Math.min(from.z, to.z)); z <= Math.floor(Math.max(from.z, to.z)); z++)
                        for (int x = (int) Math.floor(Math.min(from.x, to.x)); x <= Math.floor(Math.max(from.x, to.x)); x++) {
                            if (!level.hasChunk(x >> 4, z >> 4)) continue;
                            var shape = level.getBlockState(pos.set(x, y, z)).getCollisionShape(level, pos);
                            var result = shape.clip(from, to, pos);
                            if (result != null && result.getLocation().distanceToSqr(from) < distance) { hit = result; distance = result.getLocation().distanceToSqr(from); }
                        }
            }
            if (hit == null) { d.x = to.x; d.y = to.y; d.z = to.z; continue; }
            if (hit.getDirection() != Direction.UP || level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) { it.remove(); continue; }
            if (d.ship.isEmpty()) {
                try { var ship = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, hit.getBlockPos());
                    if (ship != null) { d.ship = ship.getUniqueId().toString(); d.x = hit.getBlockPos().getX() + 0.5; d.y = hit.getBlockPos().getY() + 1.006; d.z = hit.getBlockPos().getZ() + 0.5; }
                    else { d.x = hit.getLocation().x; d.y = hit.getLocation().y + 0.006; d.z = hit.getLocation().z; }
                } catch (Throwable ignored) { it.remove(); continue; }
            } else { d.x = hit.getLocation().x; d.y = hit.getLocation().y + 0.006; d.z = hit.getLocation().z; }
            d.px = d.x; d.py = d.y; d.pz = d.z; d.grounded = true; d.life = d.age + 40;
        }
    }
    public static ClientSubLevel ship(ClientLevel level, String id) {
        for (Object raw : SableSubLevelHandler.getClientSubLevels(level)) if (raw instanceof ClientSubLevel ship && ship.getUniqueId().toString().equals(id)) return ship;
        return null;
    }
    public static double[] pose(ClientSubLevel ship) {
        var p = ship.renderPose(); var origin = p.transformPosition(Vec3.ZERO); var q = p.orientation(); var s = p.scale();
        return new double[]{origin.x, origin.y, origin.z, q.x(), q.y(), q.z(), q.w(), s.x(), s.y(), s.z()};
    }
    public static void world(double[] p, double x, double y, double z, double[] out) {
        if (p == null) { out[0] = x; out[1] = y; out[2] = z; }
        else HullTransformMath.localToWorld(x * p[7], y * p[8], z * p[9], p[0], p[1], p[2], p[3], p[4], p[5], p[6], out);
    }
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || DROPS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        var camera = event.getCamera().getPosition(); var frame = event.getPoseStack().last();
        var visibility = WaterRenderVisibility.forStage(event, mc.level);
        var buffers = mc.renderBuffers().bufferSource(); float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var poses = new java.util.HashMap<String, double[]>(); double[] centre = new double[3], vertex = new double[3];
        Vector3f right = new Vector3f(1, 0, 0).rotate(event.getCamera().rotation()), up = new Vector3f(0, 1, 0).rotate(event.getCamera().rotation());
        for (int material = 0; material < 2; material++) {
            var type = WaveImpactRenderer.sprayType(material); if (type == null) return;
            var out = buffers.getBuffer(type); boolean drawn = false;
            for (Drop d : DROPS) {
                if (d.material != material) continue;
                double[] pose = null;
                if (!d.ship.isEmpty()) {
                    if (!poses.containsKey(d.ship)) { var ship = ship(mc.level, d.ship); if (ship == null) continue; poses.put(d.ship, pose(ship)); }
                    pose = poses.get(d.ship);
                }
                double x = d.px + (d.x - d.px) * partial, y = d.py + (d.y - d.py) * partial, z = d.pz + (d.z - d.pz) * partial;
                world(pose, x, y, z, centre); if (camera.distanceToSqr(centre[0], centre[1], centre[2]) > 96 * 96) continue;
                double radius = 2 * d.size;
                if (d.grounded && pose != null) radius *= Math.max(Math.abs(pose[7]), Math.max(Math.abs(pose[8]), Math.abs(pose[9])));
                if (visibility.hidden(net.minecraft.world.phys.AABB.ofSize(
                        new net.minecraft.world.phys.Vec3(centre[0], centre[1], centre[2]), radius * 2, radius * 2, radius * 2))) continue;
                BlockPos pos = BlockPos.containing(centre[0], centre[1], centre[2]);
                int light = mc.level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) ? LevelRenderer.getLightColor(mc.level, pos) : 0xf000f0;
                int tint = mc.level.getBiome(pos).value().getWaterColor();
                float alpha = Math.min(1, (d.life - d.age - partial) / 15f) * Math.min(1, (d.age + partial) / 2f) * 0.85f;
                double cos = Math.cos(d.angle), sin = Math.sin(d.angle), size = d.size * (d.grounded ? 0.9 : 1);
                for (int i = 0; i < 4; i++) {
                    double u = i == 0 || i == 3 ? -1 : 1, v = i < 2 ? -1 : 1;
                    double a = (u * cos - v * sin) * size, b = (u * sin + v * cos) * size;
                    if (d.grounded) world(pose, x + a, y, z + b, vertex);
                    else { vertex[0] = centre[0] + right.x * a + up.x * b; vertex[1] = centre[1] + right.y * a + up.y * b; vertex[2] = centre[2] + right.z * a + up.z * b; }
                    out.addVertex(frame.pose(), (float) (vertex[0] - camera.x), (float) (vertex[1] - camera.y), (float) (vertex[2] - camera.z))
                            .setColor(0.65f + 0.35f * ((tint >> 16) & 255) / 255f, 0.65f + 0.35f * ((tint >> 8) & 255) / 255f, 0.65f + 0.35f * (tint & 255) / 255f, alpha)
                            .setUv(WaveSprayMath.atlasU(d.style, (u + 1) / 2), WaveSprayMath.atlasV(d.style, (v + 1) / 2))
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
                }
                drawn = true;
            }
            if (drawn) buffers.endBatch(type);
        }
    }
}
