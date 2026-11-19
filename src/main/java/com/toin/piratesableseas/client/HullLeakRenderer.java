package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.toin.piratesableseas.flood.ClientFloodCache.ClientFlood;
import com.toin.piratesableseas.hull.HullInteriorManager;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** A connected, narrowing stream with animated highlights traveling down its arc. */
final class HullLeakRenderer {
    private static final int RINGS = 16;
    private static final int SIDES = 8;
    private static final double DURATION = 0.68;
    private static final double OUTSET = 0.008;
    private static final double[] COS = new double[SIDES];
    private static final double[] SIN = new double[SIDES];

    record Pool(ClientFlood flood, float[] levels) {
        double surface(ClientLevel level, ClientSubLevel ship, Vec3 point) {
            int bx = Mth.floor(point.x), by = Mth.floor(point.y), bz = Mth.floor(point.z);
            int x = bx - flood.minX(), y = by - flood.minY(), z = bz - flood.minZ();
            int sx = flood.sizeX(), sz = flood.sizeZ();
            if (x < 0 || x >= sx || y < 0 || y >= flood.sizeY() || z < 0 || z >= sz) return Double.NEGATIVE_INFINITY;
            int index = (y * sz + z) * sx + x;
            if (levels[index] <= FloodSurfaceMath.VISIBLE) return Double.NEGATIVE_INFINITY;
            if (y == 0 || levels[index - sx * sz] < 0.95f) {
                var below = new BlockPos(bx, by - 1, bz);
                var state = HullDamageRenderer.plotState(ship, below);
                if (state == null || HullInteriorManager.blockShape(state, level, below).isEmpty()) return Double.NEGATIVE_INFINITY;
            }
            float a = FloodSurfaceMath.corner(levels, sx, sz, y, x, z);
            float b = FloodSurfaceMath.corner(levels, sx, sz, y, x, z + 1);
            float c = FloodSurfaceMath.corner(levels, sx, sz, y, x + 1, z + 1);
            float d = FloodSurfaceMath.corner(levels, sx, sz, y, x + 1, z);
            return by + FloodSurfaceMath.triangleHeight(a, b, c, d, point.x - bx, point.z - bz);
        }
    }

    private record Contact(double time, double surfaceY, boolean floor) {}

    private record Billboard(Vec3 right, Vec3 up) {
        static Billboard facing(Vec3 view) {
            Vec3 normal = view.normalize();
            Vec3 right = new Vec3(normal.z, 0, -normal.x).normalize();
            if (right.lengthSqr() < 0.01) right = new Vec3(1, 0, 0);
            Vec3 up = normal.cross(right).normalize();
            if (up.lengthSqr() < 0.01) up = new Vec3(0, 1, 0);
            return new Billboard(right, up);
        }
    }

    static {
        for (int i = 0; i < SIDES; i++) {
            COS[i] = Math.cos(i * (2 * Math.PI / SIDES));
            SIN[i] = Math.sin(i * (2 * Math.PI / SIDES));
        }
    }

    private HullLeakRenderer() {}

    static void draw(MultiBufferSource buffers, PoseStack.Pose frame, ClientLevel level, ClientSubLevel ship, Pool pool,
            Vec3 source, Direction direction, double pressure, double age, double aperture, int light, BlockPos biomePos, Vec3 camera) {
        if (pressure <= 0.001) return;
        Vec3 mouth = point(source, direction, 0, 0);
        if (pool != null && pool.surface(level, ship, mouth) >= mouth.y) return;
        var type = WaveImpactRenderer.leakType();
        if (type == null) return;
        double speed = HullLeakMath.speed(pressure);
        Contact solid = solidContact(level, ship, source, direction, speed);
        double waterTime = pool == null ? Double.POSITIVE_INFINITY : HullLeakMath.waterContact(solid.time, t -> {
            Vec3 p = point(source, direction, speed, t);
            return pool.surface(level, ship, p) >= p.y;
        });
        boolean hitsWater = waterTime <= solid.time;
        double duration = hitsWater ? waterTime : solid.time;
        if (duration <= 0.008) return;
        Vec3 landing = point(source, direction, speed, duration);
        double waterSurface = hitsWater ? pool.surface(level, ship, landing) : Double.NEGATIVE_INFINITY;
        boolean splashes = hitsWater ? waterSurface - landing.y < 0.045 : solid.floor;
        double radius = aperture * (0.035 + 0.035 * HullLeakMath.smooth(pressure));
        float opacity = (float) (0.82 * HullLeakMath.smooth(pressure / 0.18));
        int tint = level.getBiome(biomePos).value().getWaterColor();
        float red = 0.45f + 0.55f * ((tint >> 16) & 255) / 255f;
        float green = 0.55f + 0.45f * ((tint >> 8) & 255) / 255f;
        float blue = 0.63f + 0.37f * (tint & 255) / 255f;
        // Limit absolute UV values without changing their phase at the texture repeat.
        double scroll = age * 0.065;
        scroll -= Math.floor(scroll);
        VertexConsumer out = buffers.getBuffer(type);
        for (int ring = 0; ring < RINGS; ring++) {
            double a = duration * ring / RINGS;
            double b = duration * (ring + 1) / RINGS;
            for (int side = 0; side < SIDES; side++) {
                vertex(out, frame, a, side, duration, speed, radius, scroll, red, green, blue, opacity, light, splashes);
                vertex(out, frame, b, side, duration, speed, radius, scroll, red, green, blue, opacity, light, splashes);
                vertex(out, frame, b, side + 1, duration, speed, radius, scroll, red, green, blue, opacity, light, splashes);
                vertex(out, frame, a, side + 1, duration, speed, radius, scroll, red, green, blue, opacity, light, splashes);
            }
        }
        double impact = splashes ? opacity * HullLeakMath.smooth(-HullLeakMath.verticalSpeed(duration) / 2.5) : 0;
        double y = (hitsWater ? waterSurface : solid.surfaceY) - source.y + 0.01;
        double z = -OUTSET - speed * duration;
        double phase = age + 0.37 * (Mth.floor(source.x) ^ Mth.floor(source.z) ^ Mth.floor(source.y));
        if (hitsWater && impact > 0.01) ripples(out, frame, y, z, phase, impact, red, green, blue, light);

        Vec3 localView = ship.renderPose().transformPositionInverse(camera).subtract(source);
        Vec3 view = new Vec3(localView.z * direction.getStepX() - localView.x * direction.getStepZ(),
                localView.y, -localView.x * direction.getStepX() - localView.z * direction.getStepZ());
        Billboard mouthView = Billboard.facing(view);
        var mist = WaveImpactRenderer.sprayType(1);
        if (mist != null) nozzleMist(buffers.getBuffer(mist), frame, mouthView, phase, radius, speed * duration, opacity, red, green, blue, light);

        var spray = WaveImpactRenderer.sprayType(0);
        if (spray != null) {
            var drops = buffers.getBuffer(spray);
            nozzleDrops(drops, frame, mouthView, level, ship, pool, source, direction, age, radius, opacity, red, green, blue, light);
            if (impact > 0.01) droplets(drops, frame, y, z, phase, impact, view.subtract(0, y, z), red, green, blue, light);
        }
    }

    private static void nozzleMist(VertexConsumer out, PoseStack.Pose frame, Billboard facing, double age,
            double radius, double clearance, float opacity, float r, float g, float b, int light) {
        for (int layer = 0; layer < 2; layer++) {
            double pulse = 0.5 + 0.5 * Math.sin(age * (layer == 0 ? 0.73 : 1.17) + layer * 2.2);
            double size = radius * (0.80 + layer * 0.45 + pulse * 0.18);
            double distance = Math.min(clearance * 0.6, radius * (0.72 + 0.85 * layer));
            float alpha = (float) (opacity * (0.37 + 0.23 * pulse) * HullLeakMath.smooth(clearance / 0.10));
            sprayCard(out, frame, facing, radius * (layer == 0 ? -0.25 : 0.48), size * 0.15, -OUTSET - distance,
                    size, layer == 0 ? 2 : 11, alpha, r, g, b, light);
        }
    }

    private static void nozzleDrops(VertexConsumer out, PoseStack.Pose frame, Billboard facing, ClientLevel level,
            ClientSubLevel ship, Pool pool, Vec3 source, Direction direction, double tick, double radius,
            float opacity, float r, float g, float b, int light) {
        long opening = BlockPos.containing(source).asLong() ^ direction.ordinal();
        double spread = 0.58 + 0.42 * opacity;
        for (int lane = 0; lane < 9; lane++) {
            var drop = HullLeakMath.nozzleDrop(opening, lane, tick);
            if (drop == null) continue;
            double age = drop.age();
            double phase = age / drop.life();
            float alpha = (float) (opacity * HullLeakMath.smooth(phase * 9) * HullLeakMath.smooth((1 - phase) * 4));
            if (alpha <= 0.01f) continue;
            double outset = OUTSET + radius * 0.4;
            double x = drop.sideways() * spread * age;
            double rise = drop.upward() * age;
            double distance = drop.inward() * spread * age;
            double y = rise + HullLeakMath.height(age);
            Vec3 start = point(source, direction, outset, 0, 0);
            Vec3 middle = point(source, direction, outset + distance * 0.5, x * 0.5, rise * 0.5 + HullLeakMath.height(age * 0.5));
            Vec3 end = point(source, direction, outset + distance, x, y);
            if (pool != null && (pool.surface(level, ship, middle) >= middle.y || pool.surface(level, ship, end) >= end.y)) continue;
            if (clipSolid(level, ship, start, middle) != null || clipSolid(level, ship, middle, end) != null) continue;
            sprayCard(out, frame, facing, x, y, -outset - distance, drop.size() * (1 - 0.2 * phase), drop.style(), alpha, r, g, b, light);
        }
    }

    private static void ripples(VertexConsumer out, PoseStack.Pose frame, double y, double z, double age,
            double strength, float r, float g, float b, int light) {
        for (int wave = 0; wave < 2; wave++) {
            double phase = fraction(age / 12 + wave * 0.5);
            double radius = 0.035 + (0.14 + strength * 0.20) * phase;
            float opacity = (float) (0.62 * strength * HullLeakMath.smooth(phase * 8) * (1 - phase));
            for (int i = 0; i < 16; i++) {
                double a = i * (Math.PI / 8);
                double end = (i + 1) * (Math.PI / 8);
                ringVertex(out, frame, a, radius * 0.76, y, z, r, g, b, 0, light);
                ringVertex(out, frame, end, radius * 0.76, y, z, r, g, b, 0, light);
                ringVertex(out, frame, end, radius, y, z, r, g, b, opacity, light);
                ringVertex(out, frame, a, radius, y, z, r, g, b, opacity, light);
                ringVertex(out, frame, a, radius, y, z, r, g, b, opacity, light);
                ringVertex(out, frame, end, radius, y, z, r, g, b, opacity, light);
                ringVertex(out, frame, end, radius + 0.035, y, z, r, g, b, 0, light);
                ringVertex(out, frame, a, radius + 0.035, y, z, r, g, b, 0, light);
            }
        }
    }

    private static void ringVertex(VertexConsumer out, PoseStack.Pose frame, double angle, double radius, double y, double z,
            float r, float g, float b, float opacity, int light) {
        out.addVertex(frame.pose(), (float) (Math.cos(angle) * radius), (float) y, (float) (z + Math.sin(angle) * radius * 1.15))
                .setColor(r, g, b, opacity).setUv(0.42f, 0.46f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(frame, 0, 1, 0);
    }

    private static void droplets(VertexConsumer out, PoseStack.Pose frame, double y, double z, double age,
            double strength, Vec3 view, float r, float g, float b, int light) {
        Billboard facing = Billboard.facing(view);
        // Stagger trajectories across the whole fan to keep impact spray continuous.
        for (int i = 0; i < 16; i++) {
            double phase = fraction(age / (7 + i % 5) + i * 0.61803398875);
            double angle = i * 2.3999632297;
            double spread = phase * (0.06 + (0.17 + 0.015 * (i % 4)) * strength);
            double lift = (0.06 + (0.10 + 0.025 * (i % 5)) * strength) * 4 * phase * (1 - phase);
            double x = Math.cos(angle) * spread;
            double forward = z + Math.sin(angle) * spread - 0.09 * strength * phase;
            double size = (0.023 + 0.018 * strength + 0.007 * (i % 4)) * (1 - 0.42 * phase);
            float alpha = (float) (strength * 0.9 * HullLeakMath.smooth(phase * 9) * HullLeakMath.smooth((1 - phase) * 3));
            sprayCard(out, frame, facing, x, y + lift, forward, size, i, alpha, r, g, b, light);
        }
    }

    private static void sprayCard(VertexConsumer out, PoseStack.Pose frame, Billboard facing, double x, double y, double z,
            double size, int style, float alpha, float r, float g, float b, int light) {
        Vec3 right = facing.right(), up = facing.up();
        for (int corner = 0; corner < 4; corner++) {
            int u = corner < 2 ? 0 : 1;
            int v = corner == 0 || corner == 3 ? 1 : 0;
            double a = (u * 2 - 1) * size, b0 = (1 - v * 2) * size * 0.85;
            out.addVertex(frame.pose(), (float) (x + right.x * a + up.x * b0),
                            (float) (y + right.y * a + up.y * b0), (float) (z + right.z * a + up.z * b0))
                    .setColor(0.58f + r * 0.42f, 0.58f + g * 0.42f, 0.58f + b * 0.42f, alpha)
                    .setUv(WaveSprayMath.atlasU(style, u), WaveSprayMath.atlasV(style, v))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(frame, 0, 1, 0);
        }
    }

    private static double fraction(double value) { return value - Math.floor(value); }

    private static void vertex(VertexConsumer out, PoseStack.Pose frame, double time, int side, double duration,
            double speed, double radius, double scroll, float r, float g, float b, float opacity, int light, boolean splashes) {
        double travel = time / duration;
        int angle = side % SIDES;
        double nx = COS[angle];
        double dy = HullLeakMath.verticalSpeed(time);
        double length = Math.hypot(speed, dy);
        double ny = SIN[angle] * speed / length;
        double nz = SIN[angle] * dy / length;
        double ripple = 1 + 0.10 * travel * Math.sin((time * 3.2 - scroll) * 2 * Math.PI + angle * Math.PI / 4);
        double width = radius * (1 - 0.57 * travel) * ripple;
        float endFade = (float) HullLeakMath.smooth((1 - travel) / 0.22);
        float alpha = opacity * (splashes ? 0.45f + 0.55f * endFade : endFade);
        out.addVertex(frame.pose(), (float) (nx * width), (float) (HullLeakMath.height(time) + ny * width),
                        (float) (-OUTSET - speed * time + nz * width))
                .setColor(r, g, b, alpha).setUv(side / (float) SIDES, (float) (time * 2.7 - scroll))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(frame, (float) nx, (float) ny, (float) nz);
    }

    private static Contact solidContact(ClientLevel level, ClientSubLevel ship, Vec3 source, Direction direction, double speed) {
        Vec3 from = point(source, direction, speed, 0);
        double before = 0;
        for (int step = 1; step <= 8; step++) {
            double at = DURATION * step / 8;
            Vec3 to = point(source, direction, speed, at);
            var hit = clipSolid(level, ship, from, to);
            if (hit != null) {
                double t = before + (at - before) * Math.clamp(from.distanceTo(hit.getLocation()) / from.distanceTo(to), 0, 1);
                return new Contact(t, hit.getLocation().y, hit.getDirection() == Direction.UP);
            }
            from = to;
            before = at;
        }
        return new Contact(DURATION, 0, false);
    }

    private static BlockHitResult clipSolid(ClientLevel level, ClientSubLevel ship, Vec3 from, Vec3 to) {
        return BlockGetter.traverseBlocks(from, to, ship, (sublevel, pos) -> {
            var state = HullDamageRenderer.plotState(sublevel, pos);
            return state == null ? null : state.getCollisionShape(level, pos).clip(from, to, pos);
        }, ignored -> null);
    }

    private static Vec3 point(Vec3 source, Direction direction, double speed, double time) {
        return point(source, direction, OUTSET + speed * time, 0, HullLeakMath.height(time));
    }

    private static Vec3 point(Vec3 source, Direction direction, double inward, double sideways, double height) {
        return source.add(direction.getStepX() * inward - direction.getStepZ() * sideways, height,
                direction.getStepZ() * inward + direction.getStepX() * sideways);
    }
}
