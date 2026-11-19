package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** A connected, narrowing stream with animated highlights traveling down its arc. */
final class HullLeakRenderer {
    private static final int RINGS = 16;
    private static final int SIDES = 8;
    private static final double DURATION = 0.68;
    private static final double OUTSET = 0.008;
    private static final double[] COS = new double[SIDES];
    private static final double[] SIN = new double[SIDES];

    static {
        for (int i = 0; i < SIDES; i++) {
            COS[i] = Math.cos(i * (2 * Math.PI / SIDES));
            SIN[i] = Math.sin(i * (2 * Math.PI / SIDES));
        }
    }

    private HullLeakRenderer() {}

    static void draw(MultiBufferSource buffers, PoseStack.Pose frame, ClientLevel level, ClientSubLevel ship,
            Vec3 source, Direction direction, double pressure, double age, double aperture, int light, BlockPos biomePos) {
        if (pressure <= 0.001) return;
        var type = WaveImpactRenderer.leakType();
        if (type == null) return;
        double speed = HullLeakMath.speed(pressure);
        double duration = contactTime(level, ship, source, direction, speed);
        if (duration <= 0.008) return;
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
                vertex(out, frame, a, side, duration, speed, radius, scroll, red, green, blue, opacity, light);
                vertex(out, frame, b, side, duration, speed, radius, scroll, red, green, blue, opacity, light);
                vertex(out, frame, b, side + 1, duration, speed, radius, scroll, red, green, blue, opacity, light);
                vertex(out, frame, a, side + 1, duration, speed, radius, scroll, red, green, blue, opacity, light);
            }
        }
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose frame, double time, int side, double duration,
            double speed, double radius, double scroll, float r, float g, float b, float opacity, int light) {
        double travel = time / duration;
        int angle = side % SIDES;
        double nx = COS[angle];
        double dy = HullLeakMath.verticalSpeed(time);
        double length = Math.hypot(speed, dy);
        double ny = SIN[angle] * speed / length;
        double nz = SIN[angle] * dy / length;
        double ripple = 1 + 0.10 * travel * Math.sin((time * 3.2 - scroll) * 2 * Math.PI + angle * Math.PI / 4);
        double width = radius * (1 - 0.57 * travel) * ripple;
        float alpha = opacity * (float) HullLeakMath.smooth((1 - travel) / 0.22);
        out.addVertex(frame.pose(), (float) (nx * width), (float) (HullLeakMath.height(time) + ny * width),
                        (float) (-OUTSET - speed * time + nz * width))
                .setColor(r, g, b, alpha).setUv(side / (float) SIDES, (float) (time * 2.7 - scroll))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(frame, (float) nx, (float) ny, (float) nz);
    }

    private static double contactTime(ClientLevel level, ClientSubLevel ship, Vec3 source, Direction direction, double speed) {
        Vec3 from = point(source, direction, speed, 0);
        double before = 0;
        for (int step = 1; step <= 8; step++) {
            double at = DURATION * step / 8;
            Vec3 to = point(source, direction, speed, at);
            Vec3 start = from;
            Vec3 hit = BlockGetter.traverseBlocks(start, to, ship, (sublevel, pos) -> {
                var state = HullDamageRenderer.plotState(sublevel, pos);
                if (state == null) return null;
                var collision = state.getCollisionShape(level, pos).clip(start, to, pos);
                return collision == null ? null : collision.getLocation();
            }, ignored -> null);
            if (hit != null) return before + (at - before) * Math.clamp(start.distanceTo(hit) / start.distanceTo(to), 0, 1);
            from = to;
            before = at;
        }
        return DURATION;
    }

    private static Vec3 point(Vec3 source, Direction direction, double speed, double time) {
        double distance = OUTSET + speed * time;
        return source.add(direction.getStepX() * distance, HullLeakMath.height(time), direction.getStepZ() * distance);
    }
}
